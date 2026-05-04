package engine;

import board.Board;
import board.FogOfWar;
import characters.Echo7;
import characters.MovingEnemy;
import characters.PhantomDrone;
import characters.SentinelAI;
import characters.TrackerSwarm;
import enums.CellType;
import enums.Direction;
import tiles.MapSite;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Central game loop and state machine for Neon Runner: Data Breach Protocol.
 *
 * <p>This class owns the player, board state, enemy collections, tick updates,
 * win/lose checks, and combat/heat progression.</p>
 *
 * <p><b>Phase 2 additions:</b></p>
 * <ul>
 *   <li>PhantomDrones  — 4 patrol units with vision cones, managed separately</li>
 *   <li>TrackerSwarms  — 2 parent units that split on approach, managed separately</li>
 *   <li>CombatSystem   — EMP shots, combos, stealth kills, drops</li>
 *   <li>Firewall toggle — {@code firewallLit} flips every {@link #FIREWALL_PERIOD} ticks,
 *       passed to Echo7 so {@code FIREWALL_TRAP} only damages when lit</li>
 *   <li>Split spawning — {@code TrackerSwarm.isSplitReady()} causes GameEngine to create
 *       2 child swarms at runtime</li>
 * </ul>
 *
 * <p><b>Batch 3 additions (HeatSystem):</b></p>
 * <ul>
 *   <li>0–100 detection level with 4 thresholds; rage mode at 91+</li>
 *   <li>Heat gains: +3 adjacent enemy, +8 EMP fired, +15 drone detection</li>
 *   <li>Heat decay: −1/tick passive, −5/tick on SAFE_HAVEN</li>
 *   <li>Threshold 1 (31–60): Sentinels always move (ignore safe-haven slow)</li>
 *   <li>Threshold 2 (61–90): Drones widen cone; all enemies recalc path every tick</li>
 *   <li>Threshold 3 (91–100): RAGE — enemies get 2 moves every 3 ticks</li>
 * </ul>
 */
public class GameEngine {

    /** Current high-level game state. */
    public enum State { RUNNING, WIN, LOSE }

    /** Specific reason for entering the {@link State#LOSE} state. */
    public enum LoseCause { ENEMY_CONTACT, SCORE_DEPLETED, TIMEOUT }

    // ── Core components ───────────────────────────────────────────────
    private final Board              board;
    private final Echo7              player;
    private final FogOfWar           fog;
    private final List<SentinelAI>   sentinels;
    private final List<PhantomDrone> drones;
    /** Parents and runtime-spawned children are mixed in the same list. */
    private final List<TrackerSwarm> swarms;
    private final CombatSystem       combat;
    private final HeatSystem         heat;
    private final Random             rng = new Random();

    // ── Rage-mode tick counter ────────────────────────────────────────
    /** Counts 0→1→2→0 to give enemies 2 move opportunities every 3 ticks. */
    private int rageTick;

    // ── Survival bonus ────────────────────────────────────────────────
    /**
     * Timestamp of the last survival bonus award.
     * Compared against real time (ms) rather than tick count so the
     * bonus is always approximately every {@link #SURVIVAL_BONUS_INTERVAL_MS}.
     */
    private long lastSurvivalBonusMs;
    /** Milliseconds between consecutive survival score bonuses. */
    private static final long SURVIVAL_BONUS_INTERVAL_MS = 5_000L;
    /** Score awarded to the player at each survival bonus interval. */
    private static final int  SURVIVAL_BONUS_PTS         = 2;

    /** Cause of death — set when state transitions to {@link State#LOSE}. */
    private LoseCause loseCause;

    // ── Difficulty ────────────────────────────────────────────────────
    private DifficultyConfig difficulty = DifficultyConfig.STANDARD;

    /**
     * Sets difficulty for the current run.
     * Must be called before the first game tick.  {@code Main} calls this
     * immediately after the menu panel confirms the player's selection.
     *
     * @param d the difficulty preset selected from the menu
     */
    public void setDifficulty(DifficultyConfig d) {
        this.difficulty = d;
        // TRAINING mode starts with 150 score instead of the default 100
        if (d == DifficultyConfig.TRAINING) player.setScore(150);
    }

    /** Counts ticks to decide when to grant enemies a bonus or skip move. */
    private int difficultyTick = 0;

    // ── Firewall toggle ───────────────────────────────────────────────
    /** How many ticks between firewall phase flips (lit → dark → lit …). */
    private static final int FIREWALL_PERIOD = 6;
    private int     firewallTick;
    /** {@code true} = damaging phase; passed to Echo7 each flip. */
    private boolean firewallLit;
    /** {@code true} = player is standing on a SAFE_HAVEN tile; enemies slow. */
    private boolean safeHavenActive;

    // ── State ─────────────────────────────────────────────────────────
    private State state;
    private long  startTimeMs;
    private long  elapsedMs;
    private int   keySpawnTick;
    private static final int KEY_SPAWN_INTERVAL = 25;

    // ── Enemy spawn configuration ─────────────────────────────────────
    //
    //   Board is 48 cols × 36 rows.  Player starts at (1,1) top-left.
    //   EXIT is at (34,47) bottom-right.
    //
    //   Sentinels: 3 units, all placed in the far half of the map.
    //     S1 — bottom-left,  guards the Zone 4/5 approach to EXIT
    //     S2 — bottom-right, guards the EXIT corridor
    //     S3 — mid-right,    guards Zone 2/5 transition
    //
    //   PhantomDrones: 2 units, patrolling Zones 3 and 5 only.
    //     D1 — mid-board horizontal sweep (row 22), away from start
    //     D2 — bottom corridor sweep (row 33), near EXIT
    //
    //   TrackerSwarms: 1 parent unit in Zone 5 (will not encounter player early).
    //     T1 — Executive Vault area
    //

    /** SentinelAI spawn cells {row, col}. */
    private static final int[][] SENTINEL_SPAWNS = {
        {32,  2},   // S1 — bottom-left,  Zone 4 corridor
        {32, 45},   // S2 — bottom-right, near EXIT
        {20, 40},   // S3 — mid-right,    Zone 2/5 junction
    };

    /** PhantomDrone patrol routes — each entry is an ordered list of {row, col} waypoints. */
    private static final int[][][] DRONE_ROUTES = {
        // Drone 1 — Zone 3, mid-board corridor (row 22), far from start
        { {22,10}, {22,25}, {22,40}, {22,25} },
        // Drone 2 — Zone 4/5, bottom corridor near EXIT
        { {33,20}, {33,32}, {33,44}, {33,32} }
    };

    /** TrackerSwarm starting positions (parent units only; children are spawned at runtime). */
    private static final int[][] SWARM_SPAWNS = {
        {28, 40}    // T1 — Zone 5, Executive Vault area (deep in far corner)
    };

    // ── Constructor ───────────────────────────────────────────────────

    /**
     * Creates a new game session with default difficulty ({@link DifficultyConfig#STANDARD}),
     * freshly spawned enemies, and fog of war initialised around the starting position.
     */
    public GameEngine() {
        board     = new Board();
        player    = new Echo7(1, 1);
        fog       = new FogOfWar(Board.BOARD_ROWS, Board.BOARD_COLS);
        sentinels = new ArrayList<>();
        drones    = new ArrayList<>();
        swarms    = new ArrayList<>();
        combat    = new CombatSystem(rng);
        heat      = new HeatSystem();

        spawnAllEnemies();

        state        = State.RUNNING;
        startTimeMs  = System.currentTimeMillis();
        elapsedMs    = 0;
        keySpawnTick = 0;
        firewallTick    = 0;
        firewallLit     = true;
        safeHavenActive = false;
        rageTick        = 0;
        lastSurvivalBonusMs = 0;
        loseCause           = null;
        difficultyTick      = 0;

        player.setFirewallActive(firewallLit);
        fog.reveal(1, 1, board);
    }

    // ── Enemy spawning ────────────────────────────────────────────────

    /**
     * Clears and re-populates all enemy lists from the static spawn tables.
     * Called during construction and on {@link #restart()}.
     */
    private void spawnAllEnemies() {
        sentinels.clear();
        for (int i = 0; i < SENTINEL_SPAWNS.length; i++)
            sentinels.add(new SentinelAI(i + 1,
                SENTINEL_SPAWNS[i][0], SENTINEL_SPAWNS[i][1]));

        drones.clear();
        for (int i = 0; i < DRONE_ROUTES.length; i++)
            drones.add(new PhantomDrone(i + 1, DRONE_ROUTES[i]));

        swarms.clear();
        for (int i = 0; i < SWARM_SPAWNS.length; i++)
            swarms.add(new TrackerSwarm(i + 1,
                SWARM_SPAWNS[i][0], SWARM_SPAWNS[i][1]));
    }

    // ── Input handling ────────────────────────────────────────────────

    /**
     * Translates a raw key code into a player action, then advances one game tick.
     * Does nothing when the game is not in {@link State#RUNNING}.
     *
     * @param keyCode key code from {@link java.awt.event.KeyEvent}
     */
    public void handleInput(int keyCode) {
        if (state != State.RUNNING) return;

        Direction dir = null;
        switch (keyCode) {
            case KeyEvent.VK_UP:    case KeyEvent.VK_W: dir = Direction.UP;    break;
            case KeyEvent.VK_DOWN:  case KeyEvent.VK_S: dir = Direction.DOWN;  break;
            case KeyEvent.VK_LEFT:  case KeyEvent.VK_A: dir = Direction.LEFT;  break;
            case KeyEvent.VK_RIGHT: case KeyEvent.VK_D: dir = Direction.RIGHT; break;
            case KeyEvent.VK_SPACE: player.fireEmp(); heat.add(HeatSystem.GAIN_EMP_FIRED); break;
            case KeyEvent.VK_SHIFT: player.activateSprint(); break;
            case KeyEvent.VK_E:     player.activateDash();   break;
            case KeyEvent.VK_Q:     player.activateGhost();  break;
            case KeyEvent.VK_Z:     player.toggleShield();   break;
        }

        if (dir != null) {
            boolean moved = player.move(dir, board);
            if (moved) {
                // Sprint fires a second step in the same direction
                if (player.hasSprintFired()) {
                    player.clearSprintFired();
                    player.move(dir, board);
                }

                // Teleport check after movement
                int[] dest = board.getTeleportDest(player.getRow(), player.getCol());
                if (dest != null) {
                    teleportPlayer(dest[0], dest[1]);
                } else {
                    // ACCEL pad: slide one extra cell in the pad's direction
                    Direction accelDir = accelDirectionAt(player.getRow(), player.getCol());
                    if (accelDir != null) {
                        player.move(accelDir, board);
                        int[] dest2 = board.getTeleportDest(player.getRow(), player.getCol());
                        if (dest2 != null) teleportPlayer(dest2[0], dest2[1]);
                    }
                }
            }
        }

        // Dash is direction-independent — resolves after any key press
        if (player.hasDashFired()) {
            player.applyDash(board);
            fog.reveal(player.getRow(), player.getCol(), board);
            int[] dest = board.getTeleportDest(player.getRow(), player.getCol());
            if (dest != null) teleportPlayer(dest[0], dest[1]);
        }

        tick();
    }

    // ── Game tick ─────────────────────────────────────────────────────

    /**
     * Advances all game subsystems by one logical tick.
     * Order: effects → firewall → safe-haven → heat → drone detection →
     * EMP resolution → fog → difficulty skip/bonus → enemy moves →
     * swarm splits → timers → win/lose checks.
     */
    private void tick() {
        if (state != State.RUNNING) return;

        // 1. Decrement active effect timers on the player
        player.tickEffects();

        // 2. Firewall phase toggle
        if (++firewallTick >= FIREWALL_PERIOD) {
            firewallTick = 0;
            firewallLit  = !firewallLit;
            player.setFirewallActive(firewallLit);
        }

        // 2b. SAFE_HAVEN tile check
        safeHavenActive = board.getCell(player.getRow(), player.getCol())
                               .getCellType() == CellType.SAFE_HAVEN;

        // 2c. Heat decay: passive every tick, accelerated on SAFE_HAVEN
        heat.decay(safeHavenActive);

        // 2d. Heat gain: player adjacent (distance 1) to any enemy
        int pr = player.getRow(), pc = player.getCol();
        for (MovingEnemy e : getAllEnemies()) {
            int dist = Math.abs(e.getRow() - pr) + Math.abs(e.getCol() - pc);
            if (dist == 1) {
                heat.add(HeatSystem.GAIN_ADJACENT_ENEMY);
                break; // only add once per tick regardless of how many are adjacent
            }
        }

        // 2e. Heat gain: PhantomDrone vision-cone detection
        for (PhantomDrone d : drones) {
            if (d.isChasing()) {   // drone just entered chase = player was spotted
                heat.add(HeatSystem.GAIN_DRONE_DETECTION);
            }
        }

        // 2f. Evaluate heat threshold flags for this tick
        int heatThreshold = heat.getThreshold();
        boolean rageMode  = (heatThreshold == 3);

        // Notify drones to widen detection cone at HOT or RAGE (threshold >= 2)
        for (PhantomDrone d : drones) {
            d.setWideConeModeActive(heatThreshold >= 2);
        }

        // Rage counter: allow enemies 2 moves in 2 out of every 3 ticks.
        // rageTick cycles 0 → 1 → 2 → 0. Bonus move is granted on ticks 0 and 1.
        boolean rageExtraMove = false;
        if (rageMode) {
            rageExtraMove = (rageTick < 2);
            rageTick = (rageTick + 1) % 3;
        } else {
            rageTick = 0;
        }

        // Base move flag: enemies may be slowed when player is on SAFE_HAVEN
        // (odd/even firewall tick used as a natural throttle for drones/swarms).
        boolean baseMoveThisTick = !safeHavenActive || (firewallTick % 2 == 0);

        // 3. EMP shot resolution — remove killed enemies immediately
        if (player.hasEmpFired()) {
            List<MovingEnemy> allEnemies = new ArrayList<>();
            allEnemies.addAll(sentinels);
            allEnemies.addAll(drones);
            allEnemies.addAll(swarms);

            combat.resolveShot(player, allEnemies, board, fog);

            sentinels.removeIf(e -> !e.isAlive());
            drones.removeIf(e -> !e.isAlive());
            swarms.removeIf(e -> !e.isAlive());
        }

        // 4. Advance combat system (combo timer, ammo spawn countdown)
        combat.tick(board);

        // 5. Reveal fog around the player's current position
        fog.reveal(player.getRow(), player.getCol(), board);

        // ── Difficulty speed adjustment ────────────────────────────────
        // TRAINING : skip enemy move every 4th tick  → 0.75× effective speed
        // STANDARD : always move                     → 1.0×
        // HARD     : bonus extra move every 4th tick → 1.25×
        // NIGHTMARE: bonus extra move every 2nd tick → 1.5×
        difficultyTick++;
        boolean diffSkipThisTick  = (difficulty == DifficultyConfig.TRAINING)
                                    && (difficultyTick % 4 == 0);
        boolean diffBonusThisTick = difficulty.isBonus()
                                    && (difficultyTick % difficulty.extraActEvery() == 0);

        // Override Code freeze: all enemies are immobilised while active
        boolean enemiesFrozen = player.isFreezeActive();

        // 6. Move sentinels
        // Threshold 1+ (WARM/HOT/RAGE): Sentinels always move, ignoring safe-haven slow.
        boolean sentinelMoveThisTick = (heatThreshold >= 1) ? true : baseMoveThisTick;
        for (SentinelAI s : sentinels) {
            s.tickStun();
            if (sentinelMoveThisTick && !diffSkipThisTick && !enemiesFrozen) s.tick(board, player);
            if ((rageExtraMove || diffBonusThisTick) && !enemiesFrozen)      s.tick(board, player);
            if (!player.isGhostActive() &&
                s.getRow() == player.getRow() && s.getCol() == player.getCol())
                player.setAlive(false);
        }

        // 7. Move drones
        for (PhantomDrone d : drones) {
            d.tickStun();
            if (baseMoveThisTick && !diffSkipThisTick && !enemiesFrozen) d.tick(board, player);
            if ((rageExtraMove || diffBonusThisTick) && !enemiesFrozen)  d.tick(board, player);
            if (!player.isGhostActive() &&
                d.getRow() == player.getRow() && d.getCol() == player.getCol())
                player.setAlive(false);
        }

        // 8. Move swarms and handle split spawning
        List<TrackerSwarm> toAdd = new ArrayList<>();
        for (TrackerSwarm sw : swarms) {
            sw.tickStun();
            if (baseMoveThisTick && !diffSkipThisTick && !enemiesFrozen) sw.tick(board, player);
            if ((rageExtraMove || diffBonusThisTick) && !enemiesFrozen)  sw.tick(board, player);
            if (!player.isGhostActive() &&
                sw.getRow() == player.getRow() && sw.getCol() == player.getCol())
                player.setAlive(false);

            // Split check: spawn two child swarms at offset positions
            if (sw.isSplitReady()) {
                int nextId = swarms.size() + toAdd.size() + 10;
                TrackerSwarm childA = new TrackerSwarm(nextId,
                    sw.getRow(), sw.getCol(), true);
                TrackerSwarm childB = new TrackerSwarm(nextId + 1,
                    clamp(sw.getRow() + 1, 0, Board.BOARD_ROWS - 1),
                    sw.getCol(), true);
                toAdd.add(childA);
                toAdd.add(childB);
                sw.markSplit();
            }
        }
        swarms.removeIf(sw -> !sw.isAlive());
        swarms.addAll(toAdd);

        // 9. Elapsed time + survival score bonus (awarded every SURVIVAL_BONUS_INTERVAL_MS)
        elapsedMs = System.currentTimeMillis() - startTimeMs;
        if (elapsedMs - lastSurvivalBonusMs >= SURVIVAL_BONUS_INTERVAL_MS) {
            lastSurvivalBonusMs += SURVIVAL_BONUS_INTERVAL_MS;
            player.addScore(SURVIVAL_BONUS_PTS);
        }

        // 10. Bonus encryption key spawn on a fixed tick interval
        if (++keySpawnTick >= KEY_SPAWN_INTERVAL) {
            keySpawnTick = 0;
            board.spawnEncryptionKey(rng);
        }

        // 11. Win / Lose evaluation
        // 11a. Hard/Nightmare timeout check
        if (difficulty.hasTimeout() && elapsedMs / 1000 >= difficulty.timeoutSeconds
                && player.isAlive()) {
            loseCause = LoseCause.TIMEOUT;
            state     = State.LOSE;
            return;
        }
        // 11b. Normal lose conditions (enemy contact or score depleted)
        if (!player.isAlive()) {
            loseCause = player.hasScoreWentNegative() ? LoseCause.SCORE_DEPLETED
                                                      : LoseCause.ENEMY_CONTACT;
            state = State.LOSE;
        } else {
            MapSite cur = board.getCell(player.getRow(), player.getCol());
            if (cur.getCellType() == CellType.EXIT && board.allFragmentsCollected()) {
                // Perfect run bonus: score never went negative during the run
                if (!player.hasScoreWentNegative()) {
                    player.addScore(200);
                }
                // Apply difficulty score multiplier before freezing the final score
                int finalScore = (int)(player.getScore() * difficulty.scoreMultiplier);
                player.setScore(finalScore);
                state = State.WIN;
            }
        }
    }

    // ── ACCEL pad helper ──────────────────────────────────────────────

    /**
     * Returns the slide {@link Direction} if {@code (r, c)} is an ACCEL pad cell,
     * or {@code null} for all other cell types.
     * Used by {@link #handleInput} to apply the one-cell bonus slide.
     *
     * @param r cell row
     * @param c cell column
     * @return direction to slide, or {@code null}
     */
    private Direction accelDirectionAt(int r, int c) {
        switch (board.getCell(r, c).getCellType()) {
            case ACCEL_RIGHT: return Direction.RIGHT;
            case ACCEL_LEFT:  return Direction.LEFT;
            case ACCEL_DOWN:  return Direction.DOWN;
            case ACCEL_UP:    return Direction.UP;
            default:          return null;
        }
    }

    // ── Teleport ──────────────────────────────────────────────────────

    /**
     * Moves the player to the given destination cell, preserving firewall state
     * and revealing fog at the new position.
     *
     * @param destRow destination row
     * @param destCol destination column
     */
    private void teleportPlayer(int destRow, int destCol) {
        player.reset(destRow, destCol);
        player.setFirewallActive(firewallLit);
        fog.reveal(destRow, destCol, board);
    }

    // ── Restart ───────────────────────────────────────────────────────

    /**
     * Resets the board, player, enemies, timers, and combat state for a new run.
     * The selected difficulty is preserved across restarts.
     */
    public void restart() {
        board.reset();
        player.reset(1, 1);
        fog.reset();
        fog.reveal(1, 1, board);
        spawnAllEnemies();
        combat.reset();

        state        = State.RUNNING;
        startTimeMs  = System.currentTimeMillis();
        elapsedMs    = 0;
        keySpawnTick = 0;
        firewallTick    = 0;
        firewallLit     = true;
        safeHavenActive = false;
        rageTick        = 0;
        heat.reset();
        lastSurvivalBonusMs = 0;
        loseCause           = null;
        difficultyTick      = 0;
        player.setFirewallActive(true);
        // Reapply TRAINING start score after player.reset() resets it to 100
        if (difficulty == DifficultyConfig.TRAINING) player.setScore(150);
    }

    // ── Helpers ───────────────────────────────────────────────────────

    /**
     * Clamps {@code v} to the inclusive range {@code [lo, hi]}.
     *
     * @param v  value to clamp
     * @param lo minimum bound
     * @param hi maximum bound
     * @return clamped value
     */
    private int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(v, hi));
    }

    // ── Accessors ─────────────────────────────────────────────────────

    /** @return the current board model */
    public Board              getBoard()      { return board; }
    /** @return the player entity */
    public Echo7              getPlayer()     { return player; }
    /** @return the fog-of-war system */
    public FogOfWar           getFog()        { return fog; }
    /** @return the active sentinel list */
    public List<SentinelAI>   getSentinels()  { return sentinels; }
    /** @return the active drone list */
    public List<PhantomDrone> getDrones()     { return drones; }
    /** @return the active swarm list (parents and children mixed) */
    public List<TrackerSwarm> getSwarms()     { return swarms; }
    /** @return current game state (RUNNING, WIN, or LOSE) */
    public State              getState()      { return state; }
    /** @return elapsed run time in milliseconds */
    public long               getElapsedMs()  { return elapsedMs; }
    /** @return the combat subsystem */
    public CombatSystem       getCombat()     { return combat; }
    /** @return {@code true} when firewall traps are in the damaging phase */
    public boolean            isFirewallLit()     { return firewallLit; }
    /** @return {@code true} when the player is on a SAFE_HAVEN tile */
    public boolean            isSafeHavenActive() { return safeHavenActive; }
    /** @return the heat-system used for detection escalation */
    public HeatSystem         getHeat()           { return heat; }
    /** @return the cause of the last loss, or {@code null} if not in LOSE state */
    public LoseCause          getLoseCause()       { return loseCause; }

    /**
     * Returns a combined snapshot list of all currently living enemies
     * (sentinels, drones, and swarms).
     *
     * @return new list containing all active enemies
     */
    public List<MovingEnemy> getAllEnemies() {
        List<MovingEnemy> all = new ArrayList<>();
        all.addAll(sentinels);
        all.addAll(drones);
        all.addAll(swarms);
        return all;
    }
}
