package engine;

import board.Board;
import board.FogOfWar;
import characters.Echo7;
import characters.MovingEnemy;
import enums.CellType;
import enums.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Manages all EMP-blaster combat resolution for ECHO-7.
 *
 * <p>Responsibilities per game tick: tracing the EMP shot ray and resolving
 * hits against enemies and destructible tiles ({@link #resolveShot}), tracking
 * kill combos and awarding score multipliers, detecting stealth kills (target
 * in fog and shot from behind), triggering random drop rewards at enemy death
 * positions, and periodically spawning {@code AMMO_PACK} tiles on the board
 * ({@link #tick}).
 *
 * <p>{@code GameEngine} calls {@link #tick} once per update and
 * {@link #resolveShot} immediately after {@code Echo7.hasEmpFired()} returns
 * {@code true}.
 */
public class CombatSystem {

    /** Maximum number of cells the EMP shot ray can travel before dissipating. */
    private static final int MAX_RANGE = 8;

    /** Number of ticks allowed between consecutive kills before the combo streak resets. */
    private static final int COMBO_WINDOW = 10;

    /** Probability (0–1) that a killed enemy drops a reward item at its cell. */
    private static final float DROP_CHANCE = 0.30f;

    /**
     * Bonus points added to the kill reward when the kill qualifies as a stealth
     * kill (target in fog and shot from behind).
     */
    private static final int STEALTH_BONUS = 25;

    /** Minimum ticks between automatic {@code AMMO_PACK} spawns on the board. */
    private static final int AMMO_SPAWN_MIN = 20;
    /**
     * Maximum ticks between automatic {@code AMMO_PACK} spawns. The actual interval
     * is chosen uniformly at random in [{@value #AMMO_SPAWN_MIN}, {@value #AMMO_SPAWN_MAX}].
     */
    private static final int AMMO_SPAWN_MAX = 25;

    /**
     * Number of kills recorded within the current combo window.
     * Drives the score multiplier returned by {@link #comboMultiplier()}.
     */
    private int comboCount;
    /** Ticks elapsed since the last kill. Resets {@code comboCount} at {@value #COMBO_WINDOW}. */
    private int ticksSinceLastKill;

    /** Total enemies killed since the last {@link #reset()}. */
    private int totalKills;
    /** Total stealth kills recorded since the last {@link #reset()}. */
    private int stealthKills;
    /** Highest combo count reached since the last {@link #reset()}. */
    private int peakCombo;

    /** Ticks elapsed since the last ammo pack was spawned. */
    private int ammoSpawnTick;
    /**
     * Tick threshold at which the next ammo pack will be spawned.
     * Re-randomised after each spawn.
     */
    private int nextAmmoSpawn;

    /**
     * Ticks remaining for the shot-flash effect (0 = no active flash).
     * Set to 3 on each shot; decremented by {@link #tick}.
     */
    private int shotFlashTicks;
    /** Board row where the most recent shot originated. */
    private int shotFlashRow;
    /** Board column where the most recent shot originated. */
    private int shotFlashCol;
    /** Row delta of the shot direction (−1, 0, or 1). */
    private int shotFlashDR;
    /** Column delta of the shot direction (−1, 0, or 1). */
    private int shotFlashDC;
    /** Number of cells the most recent shot travelled before stopping. */
    private int shotFlashLen;

    /** Shared random-number generator used for drops and ammo spawn timing. */
    private final Random rng;


    /**
     * Creates a new {@code CombatSystem} with all counters at their default values
     * and the ammo-spawn timer randomised.
     *
     * @param rng shared {@link Random} instance injected by {@code GameEngine}
     */
    public CombatSystem(Random rng) {
        this.rng                = rng;
        this.comboCount         = 0;
        this.ticksSinceLastKill = COMBO_WINDOW;
        this.totalKills         = 0;
        this.stealthKills       = 0;
        this.peakCombo          = 0;
        this.ammoSpawnTick      = 0;
        this.nextAmmoSpawn      = AMMO_SPAWN_MIN + rng.nextInt(AMMO_SPAWN_MAX - AMMO_SPAWN_MIN + 1);
        this.shotFlashTicks     = 0;
    }


    /**
     * Traces the EMP shot ray from the player's position in their facing direction
     * and resolves all hits.
     *
     * <p>The ray steps one cell at a time up to {@value #MAX_RANGE} cells, stopping
     * on the first of: a board boundary, a {@code DESTRUCTIBLE} tile (which is
     * destroyed), any non-walkable wall tile, or the first enemy hit.
     *
     * <p>For each enemy hit, the method checks for a stealth kill via
     * {@link #isStealthKill}, applies {@link MovingEnemy#applyEmpHit()} (stealth
     * kills are always lethal), calculates the score reward using
     * {@link #comboMultiplier()} plus any stealth bonus, records the kill, and
     * attempts a random drop. Also initialises shot-flash state and clears the
     * player's {@code empFiredThisTick} flag at the end.
     *
     * @param player  the firing player
     * @param enemies all active enemies on the board
     * @param board   the current game board
     * @param fog     the fog-of-war state used for stealth kill detection
     * @return a list of enemies killed by this shot (may be empty)
     */
    public List<MovingEnemy> resolveShot(Echo7 player,
                                         List<? extends MovingEnemy> enemies,
                                         Board board, FogOfWar fog) {
        List<MovingEnemy> killed = new ArrayList<>();
        Direction dir = player.getFacingDirection();
        int dr = dir.dRow();
        int dc = dir.dCol();
        int r  = player.getRow();
        int c  = player.getCol();

        shotFlashRow   = r;
        shotFlashCol   = c;
        shotFlashDR    = dr;
        shotFlashDC    = dc;
        shotFlashLen   = 0;
        shotFlashTicks = 3;

        for (int step = 1; step <= MAX_RANGE; step++) {
            r += dr;
            c += dc;
            if (!board.inBounds(r, c)) break;

            if (board.getCell(r, c).getCellType() == CellType.DESTRUCTIBLE) {
                board.destroyCell(r, c);
                shotFlashLen = step;
                break;
            }

            if (!board.isWalkable(r, c)) break; // solid wall — shot stops

            shotFlashLen = step;

            MovingEnemy target = findEnemyAt(enemies, r, c);
            if (target == null) continue;

            boolean stealth = isStealthKill(target, player, fog);

            boolean dead;
            if (stealth) {
                // Stealth kills are always lethal regardless of enemy HP
                dead = true;
                target.applyEmpHit();
                while (target.isAlive()) target.applyEmpHit();
            } else {
                dead = target.applyEmpHit();
            }

            if (dead) {
                int base   = target.getPointValue();
                float mult = comboMultiplier();
                int reward = stealth
                    ? (int)(base * mult) + STEALTH_BONUS
                    : (int)(base * mult);
                player.addScore(reward);

                recordKill(stealth);
                placeDropReward(board, target.getRow(), target.getCol());
                killed.add(target);
            }

            break; // shot always stops at first enemy hit
        }

        player.clearEmpFired();
        return killed;
    }

    /**
     * Advances all time-based combat state by one game tick: increments
     * {@code ticksSinceLastKill} and resets the combo when the window expires,
     * decrements the shot-flash timer, and triggers an ammo pack spawn when
     * the spawn threshold is reached.
     * Should be called once per tick by {@code GameEngine}.
     *
     * @param board the current game board, passed to {@link #spawnAmmoPack}
     */
    public void tick(Board board) {
        if (ticksSinceLastKill < COMBO_WINDOW) {
            ticksSinceLastKill++;
            if (ticksSinceLastKill >= COMBO_WINDOW) {
                comboCount = 0;
            }
        }

        if (shotFlashTicks > 0) shotFlashTicks--;

        if (++ammoSpawnTick >= nextAmmoSpawn) {
            ammoSpawnTick = 0;
            nextAmmoSpawn = AMMO_SPAWN_MIN + rng.nextInt(AMMO_SPAWN_MAX - AMMO_SPAWN_MIN + 1);
            spawnAmmoPack(board);
        }
    }

    /**
     * Records a kill: increments combo and total-kill counters, resets the
     * combo-window timer, and updates {@code peakCombo} if necessary.
     *
     * @param stealth {@code true} if the kill was a stealth kill
     */
    private void recordKill(boolean stealth) {
        comboCount++;
        ticksSinceLastKill = 0;
        totalKills++;
        if (stealth) stealthKills++;
        if (comboCount > peakCombo) peakCombo = comboCount;
    }


    /**
     * Returns the score multiplier for the next kill reward based on the current
     * combo streak: 1× at 1 kill, 1.5× at 2, 2× at 3, and 3× at 4 or more.
     *
     * @return the floating-point multiplier for the current combo count
     */
    private float comboMultiplier() {
        if (comboCount >= 4) return 3.0f;
        if (comboCount == 3) return 2.0f;
        if (comboCount == 2) return 1.5f;
        return 1.0f;
    }

    /**
     * Returns {@code true} if the hit qualifies as a stealth kill.
     * Both conditions must hold: the target's cell is unexplored (inside the fog),
     * and the player is firing in the same direction the enemy is facing (from behind).
     *
     * @param target the enemy being hit
     * @param player the firing player
     * @param fog    the current fog-of-war state
     * @return {@code true} if the hit qualifies as a stealth kill
     */
    private boolean isStealthKill(MovingEnemy target, Echo7 player, FogOfWar fog) {
        boolean inFog      = !fog.isExplored(target.getRow(), target.getCol());
        boolean fromBehind = player.getFacingDirection().equals(target.getFacingDirection());
        return inFog && fromBehind;
    }

    /**
     * Attempts to place a random drop reward at the given cell when an enemy dies
     * there. The drop occurs with probability {@value #DROP_CHANCE}. Possible drop
     * types are {@code DATA_FRAGMENT}, {@code ENCRYPTION_KEY}, {@code MEDKIT}, and
     * {@code AMMO_PACK}, chosen with equal probability.
     *
     * @param board the game board on which to place the reward
     * @param r     board row of the drop location
     * @param c     board column of the drop location
     */
    private void placeDropReward(Board board, int r, int c) {
        if (rng.nextFloat() > DROP_CHANCE) return;
        CellType[] options = {
            CellType.DATA_FRAGMENT,
            CellType.ENCRYPTION_KEY,
            CellType.MEDKIT,
            CellType.AMMO_PACK
        };
        CellType drop = options[rng.nextInt(options.length)];
        board.placeRewardAt(r, c, drop);
    }

    /**
     * Delegates to {@link Board#spawnAmmoPack} to place a new {@code AMMO_PACK}
     * tile at a random walkable location on the board.
     *
     * @param board the game board on which to spawn the ammo pack
     */
    private void spawnAmmoPack(Board board) {
        board.spawnAmmoPack(rng);
    }

    /**
     * Scans {@code enemies} for the first alive enemy occupying cell ({@code r}, {@code c}).
     *
     * @param enemies list of all active enemies
     * @param r       board row to check
     * @param c       board column to check
     * @return the matching {@link MovingEnemy}, or {@code null} if none found
     */
    private MovingEnemy findEnemyAt(List<? extends MovingEnemy> enemies, int r, int c) {
        for (MovingEnemy e : enemies)
            if (e.isAlive() && e.getRow() == r && e.getCol() == c)
                return e;
        return null;
    }


    /**
     * Returns whether the shot-flash effect should be rendered this tick.
     *
     * @return {@code true} while {@code shotFlashTicks > 0}
     */
    public boolean hasShotFlash() { return shotFlashTicks > 0; }

    /**
     * Returns the board row where the most recent shot originated.
     *
     * @return shot origin row
     */
    public int getShotFlashRow() { return shotFlashRow; }

    /**
     * Returns the board column where the most recent shot originated.
     *
     * @return shot origin column
     */
    public int getShotFlashCol() { return shotFlashCol; }

    /**
     * Returns the row delta of the most recent shot's direction.
     *
     * @return −1, 0, or 1
     */
    public int getShotFlashDR() { return shotFlashDR; }

    /**
     * Returns the column delta of the most recent shot's direction.
     *
     * @return −1, 0, or 1
     */
    public int getShotFlashDC() { return shotFlashDC; }

    /**
     * Returns the number of cells the most recent shot travelled before stopping.
     * Used by the renderer to draw the correct flash length.
     *
     * @return shot length in cells
     */

    /**
     * Returns the current combo kill count.
     * Resets to zero after {@value #COMBO_WINDOW} ticks without a kill.
     *
     * @return active combo count
     */
    public int getComboCount() { return comboCount; }

    /**
     * Returns the total number of enemies killed since the last {@link #reset()}.
     *
     * @return total kill count
     */
    public int getTotalKills() { return totalKills; }

    /**
     * Returns the total number of stealth kills since the last {@link #reset()}.
     *
     * @return stealth kill count
     */
    public int getStealthKills() { return stealthKills; }

    /**
     * Returns the highest combo count reached during this run.
     *
     * @return peak combo count
     */
    public int getPeakCombo() { return peakCombo; }
    
    /** 
    * Returns the number of cells the most recent shot travelled before stopping.
    *
    * @return shot flash length
    */
    public int getShotFlashLen() {return shotFlashLen;}

    /**
     * Resets all combat state to initial values, re-randomising the next
     * ammo-spawn interval. Should be called by {@code GameEngine} at the start
     * of each new run.
     */
    public void reset() {
        comboCount         = 0;
        ticksSinceLastKill = COMBO_WINDOW;
        ammoSpawnTick      = 0;
        nextAmmoSpawn      = AMMO_SPAWN_MIN + rng.nextInt(AMMO_SPAWN_MAX - AMMO_SPAWN_MIN + 1);
        shotFlashTicks     = 0;
        totalKills         = 0;
        stealthKills       = 0;
        peakCombo          = 0;
    }
}
