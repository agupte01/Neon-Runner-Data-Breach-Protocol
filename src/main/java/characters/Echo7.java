package characters;

import board.Board;
import enums.CellType;
import enums.Direction;
import tiles.MapSite;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.HashSet;
import java.util.Set;

/**
 * ECHO-7 — the player-controlled cybernetic field operative.
 *
 * <p>Encapsulates all player state: position, score, ammo, active effects,
 * ability cooldowns, and keycards. Movement, cell interaction, and ability
 * activation are handled here; the {@code GameEngine} reads flag fields each
 * tick to apply second-order effects (EMP hits, Sprint second step, Dash
 * teleport).
 *
 * <h2>Phase 2 additions</h2>
 * <ul>
 *   <li><b>EMP Blaster</b> – starts with {@value #START_AMMO} ammo (max
 *       {@value #MAX_AMMO}). Press SPACE to fire in the current facing
 *       direction. Each shot consumes 1 ammo and sets {@code empFiredThisTick}.</li>
 *   <li><b>Ammo pickup</b> – {@code AMMO_PACK} tiles add 5 ammo, capped at {@code MAX_AMMO}.</li>
 *   <li><b>Ability suite</b> – Sprint (Shift), Dash (D), and Ghost Protocol (G)
 *       each have point costs and cooldown timers.</li>
 * </ul>
 */
public class Echo7 {

    /** Width of the player sprite in pixels. */
    public static final int SPRITE_W    = 16;
    /** Height of the player sprite in pixels. */
    public static final int SPRITE_H    = 16;
    /** Number of discrete walk animation frames. */
    public static final int WALK_FRAMES = 4;
    /** Game ticks between each animation frame advance. */
    private static final int ANIM_TICK_RATE = 2;

    /** Ticks that the OVERRIDE_CODE freeze effect lasts. */
    private static final int FREEZE_DURATION  = 8;
    /** Ticks that the QUANTUM_PROC score-multiplier effect lasts. */
    private static final int QUANTUM_DURATION = 5;

    /** Score awarded to the player at the start of each run. */
    public static final int START_SCORE = 100;
    /** Ammo the player begins each run with. */
    public static final int START_AMMO  = 10;
    /** Maximum ammo the player can carry. */
    public static final int MAX_AMMO    = 20;

    private static final Color COL_BODY        = new Color(0,   220, 240, 230);
    private static final Color COL_SHIELD      = new Color(0,   245, 255,  55);
    private static final Color COL_SHIELD_RIM  = new Color(0,   245, 255, 140);
    private static final Color COL_FREEZE_GLOW = new Color(0,   180, 255,  60);
    private static final Color COL_QUANTUM_RING= new Color(200,   0, 255,  80);
    private static final Color COL_SHADOW      = new Color(0,     0,   0,  50);
    private static final Color COL_ARMOUR_RING = new Color(0,   160, 180, 180);
    private static final Color COL_EYES        = new Color(255, 255, 255, 220);
    private static final Color COL_FACING_DOT  = new Color(0,   245, 255, 160);
    private static final Color COL_ANTENNA     = new Color(255,   0, 170, 200);
    private static final Color COL_EMP_GLOW    = new Color(255, 220,   0,  70);
    private static final Color COL_SPRINT_RING = new Color(255, 255,   0, 100);
    private static final Color COL_DASH_RING   = new Color(  0, 180, 255, 120);
    private static final Color COL_GHOST_AURA  = new Color(255, 255, 255,  35);

    /** Current board row of ECHO-7. */
    private int row;
    /** Current board column of ECHO-7. */
    private int col;
    /** Running score; reaching 0 ends the run. */
    private int score;
    /** Whether ECHO-7 is still in play. Set to {@code false} on lethal events. */
    private boolean alive;
    /** The cardinal direction ECHO-7 last moved in; also the EMP fire direction. */
    private Direction facingDirection;
    /** Current walk animation frame index (0 – {@value #WALK_FRAMES} − 1). */
    private int animationFrame;
    /** Tick counter used to throttle animation frame advances. */
    private int animationTickCounter;
    /** Whether the energy shield is currently toggled on. */
    private boolean shieldActive;
    /** Keycards collected this run; used to unlock colour-coded doors. */
    private final Set<CellType> keycards = new HashSet<>();
    /** Ticks remaining on the OVERRIDE_CODE freeze effect (0 = inactive). */
    private int freezeTimer;
    /** Ticks remaining on the QUANTUM_PROC score-multiplier effect (0 = inactive). */
    private int quantumTimer;

    /** Current ammo count for the EMP blaster. */
    private int ammo;
    /**
     * Set to {@code true} when the player fires the EMP blaster in a given tick.
     * Read and cleared by {@code GameEngine} during the same tick to resolve hits.
     */
    private boolean empFiredThisTick;

    /**
     * Whether the global firewall system is active this tick.
     * Set by {@code GameEngine} before movement resolution.
     */
    private boolean firewallActive = true;
    /**
     * Number of SEC_TOKEN tiles collected. Each token absorbs one
     * {@code FIREWALL_TRAP} hit before the trap deducts score.
     */
    private int secTokens = 0;

    /**
     * Score cost for activating Sprint.
     * Sprint moves ECHO-7 an additional step in the same direction this tick.
     * Triggered by the Shift key.
     */
    public static final int SPRINT_COST     =  5;
    /** Ticks that must elapse before Sprint can be activated again. */
    public static final int SPRINT_COOLDOWN =  3;

    /**
     * Score cost for activating Dash.
     * Dash teleports ECHO-7 up to {@value #DASH_CELLS} walkable cells forward.
     * Triggered by the D key.
     */
    public static final int DASH_COST       = 25;
    /** Maximum number of cells covered by a single Dash. */
    public static final int DASH_CELLS      =  3;
    /** Ticks that must elapse before Dash can be activated again. */
    public static final int DASH_COOLDOWN   =  8;

    /**
     * Duration in ticks of the Ghost Protocol invulnerability window.
     * While active, {@code GameEngine} skips the enemy-contact death check.
     * Triggered by the G key; free to use but limited by {@code GHOST_COOLDOWN}.
     */
    public static final int GHOST_DURATION  = 15;
    /** Ticks that must elapse before Ghost Protocol can be activated again. */
    public static final int GHOST_COOLDOWN  = 30;

    /**
     * Maximum number of ticks allowed between consecutive {@code DATA_FRAGMENT}
     * pickups for them to count as part of the same combo chain.
     */
    private static final int FRAG_COMBO_WINDOW = 8;
    /**
     * Bonus points awarded when {@value #FRAG_COMBO_THRESH} or more fragments
     * are collected within a single {@value #FRAG_COMBO_WINDOW}-tick window.
     */
    private static final int FRAG_COMBO_BONUS  = 15;
    /**
     * Minimum number of fragments that must be collected within the combo
     * window to trigger the {@value #FRAG_COMBO_BONUS}-point bonus.
     */
    private static final int FRAG_COMBO_THRESH = 3;

    /**
     * Elapsed ticks since the last {@code DATA_FRAGMENT} was collected.
     * Reset to 0 on each pickup; incremented each tick via {@link #tickEffects()}.
     */
    private int fragComboTick;
    /** Number of {@code DATA_FRAGMENT} tiles collected within the current combo window. */
    private int fragComboCount;

    /**
     * Latched to {@code true} the first time score drops to or below 0.
     * Read by {@code GameEngine} at WIN to determine whether the run was perfect.
     */
    private boolean scoreWentNegative;

    /** Ticks remaining before Sprint may be activated again (0 = ready). */
    private int sprintCooldown;
    /** Ticks remaining before Dash may be activated again (0 = ready). */
    private int dashCooldown;
    /** Ticks remaining on the Ghost Protocol invulnerability window (0 = inactive). */
    private int ghostTimer;
    /** Ticks remaining before Ghost Protocol may be activated again (0 = ready). */
    private int ghostCooldown;
    /**
     * Set to {@code true} on the tick Sprint is activated.
     * Read by {@code GameEngine} to apply the second movement step.
     */
    private boolean sprintFiredThisTick;
    /**
     * Set to {@code true} on the tick Dash is activated.
     * Read by {@code GameEngine} to trigger {@link #applyDash(Board)}.
     */
    private boolean dashFiredThisTick;

    /**
     * Creates ECHO-7 at the given starting cell with default stats.
     *
     * @param startRow initial board row
     * @param startCol initial board column
     */
    public Echo7(int startRow, int startCol) {
        this.row             = startRow;
        this.col             = startCol;
        this.score           = START_SCORE;
        this.alive           = true;
        this.facingDirection = Direction.DOWN;
        this.animationFrame  = 0;
        this.freezeTimer     = 0;
        this.quantumTimer    = 0;
        this.shieldActive    = false;
        this.ammo            = START_AMMO;
        this.empFiredThisTick = false;
        this.sprintCooldown  = 0;
        this.dashCooldown    = 0;
        this.ghostTimer      = 0;
        this.ghostCooldown   = 0;
        this.sprintFiredThisTick = false;
        this.dashFiredThisTick   = false;
        this.fragComboTick       = FRAG_COMBO_WINDOW;
        this.fragComboCount      = 0;
        this.scoreWentNegative   = false;
    }

    /**
     * Attempts to move ECHO-7 one cell in {@code dir}.
     *
     * <p>The move is blocked if the current cell is a {@code ONE_WAY} tile that
     * forbids the requested exit direction, or if the target cell is not walkable
     * given the player's current keycard set. On a successful move the facing
     * direction is updated, the walk animation advances, and {@link #handleCell}
     * is called for the destination cell.
     *
     * @param dir   the cardinal direction to move
     * @param board the current game board
     * @return {@code true} if the move succeeded; {@code false} if blocked
     */
    public boolean move(Direction dir, Board board) {
        int nr = row + dir.dRow();
        int nc = col + dir.dCol();
        facingDirection = dir;

        // ONE_WAY tiles: the current cell restricts which direction the player
        // can EXIT. If the attempted direction is not the allowed one, block.
        if (isBlockedByOneWay(board, dir)) {
            animationFrame = 0;
            return false;
        }

        if (!board.isWalkable(nr, nc, keycards)) {
            animationFrame = 0;
            return false;
        }

        row = nr;
        col = nc;
        advanceAnimation();
        handleCell(board.getCell(nr, nc), board, nr, nc);
        return true;
    }

    /**
     * Returns {@code true} if the current cell is a {@code ONE_WAY} tile and
     * {@code dir} is not the tile's permitted exit direction.
     * ONE_WAY tiles only restrict exiting — the player can always enter them
     * from any adjacent cell.
     *
     * @param board the current game board
     * @param dir   the direction the player is attempting to move
     * @return {@code true} if movement is blocked by a one-way constraint
     */
    private boolean isBlockedByOneWay(Board board, Direction dir) {
        enums.CellType cur = board.getCell(row, col).getCellType();
        switch (cur) {
            case ONE_WAY_RIGHT: return dir != Direction.RIGHT;
            case ONE_WAY_LEFT:  return dir != Direction.LEFT;
            case ONE_WAY_DOWN:  return dir != Direction.DOWN;
            case ONE_WAY_UP:    return dir != Direction.UP;
            default:            return false;
        }
    }

    /**
     * Attempts to fire the EMP blaster in the current facing direction.
     * Consumes 1 ammo and sets {@code empFiredThisTick} so that
     * {@code GameEngine} can resolve which enemy (if any) is hit this tick.
     * Does nothing if {@code ammo == 0}.
     *
     * @return {@code true} if a shot was fired; {@code false} if out of ammo
     */
    public boolean fireEmp() {
        if (ammo <= 0) return false;
        ammo--;
        empFiredThisTick = true;
        return true;
    }

    /**
     * Clears the EMP-fired flag.
     * Called by {@code GameEngine} after resolving hits so the flag does not
     * persist into the next tick.
     */
    public void clearEmpFired() { empFiredThisTick = false; }

    /**
     * Returns whether the EMP blaster was fired this tick.
     * Read by {@code GameEngine} during combat resolution.
     *
     * @return {@code true} if an EMP shot is pending resolution
     */
    public boolean hasEmpFired() { return empFiredThisTick; }

    /**
     * Returns the direction ECHO-7 is currently facing, which is also the
     * direction in which the EMP shot travels.
     *
     * @return the current facing direction
     */
    public Direction getFacingDirection() { return facingDirection; }

    /**
     * Activates Sprint (Shift key): deducts {@value #SPRINT_COST} points and
     * sets {@code sprintFiredThisTick} so {@code GameEngine} applies a second
     * movement step in the same direction this tick.
     * Blocked if Sprint is on cooldown or the point cost would reduce score below zero.
     *
     * @return {@code true} if Sprint was successfully activated
     */
    public boolean activateSprint() {
        if (sprintCooldown > 0) return false;
        if (score - SPRINT_COST < 0) return false;
        score -= SPRINT_COST;
        sprintCooldown = SPRINT_COOLDOWN;
        sprintFiredThisTick = true;
        return true;
    }

    /**
     * Activates Dash (D key): deducts {@value #DASH_COST} points and sets
     * {@code dashFiredThisTick} so {@code GameEngine} calls {@link #applyDash}
     * to compute and apply the forward teleport this tick.
     * Blocked if Dash is on cooldown or the point cost would reduce score below zero.
     *
     * @return {@code true} if Dash was successfully activated
     */
    public boolean activateDash() {
        if (dashCooldown > 0) return false;
        if (score - DASH_COST < 0) return false;
        score -= DASH_COST;
        dashCooldown = DASH_COOLDOWN;
        dashFiredThisTick = true;
        return true;
    }
    /**
     * Applies the Dash teleport: advances ECHO-7 up to {@value #DASH_CELLS}
     * cells forward in the current facing direction, landing on the last
     * walkable cell before any wall or impassable tile.
     * If no walkable cell is found ahead, ECHO-7 remains in place.
     * Cell interaction ({@link #handleCell}) is triggered at the landing cell.
     * Clears {@code dashFiredThisTick} after execution.
     *
     * @param board the live game board used for walkability checks
     */
    public void applyDash(Board board) {
        int dr = facingDirection.dRow();
        int dc = facingDirection.dCol();
        int landR = row;
        int landC = col;
        for (int i = 1; i <= DASH_CELLS; i++) {
            int nr = row + dr * i;
            int nc = col + dc * i;
            if (!board.isWalkable(nr, nc, keycards)) break;
            landR = nr;
            landC = nc;
        }
        if (landR != row || landC != col) {
            row = landR;
            col = landC;
            handleCell(board.getCell(row, col), board, row, col);
        }
        dashFiredThisTick = false;
    }

    /**
     * Activates Ghost Protocol (G key): grants {@value #GHOST_DURATION} ticks
     * of invulnerability. While {@code ghostTimer > 0}, {@code GameEngine}
     * skips the alive-check on enemy contact.
     * Blocked if Ghost Protocol is on cooldown. Costs no score.
     *
     * @return {@code true} if Ghost Protocol was successfully activated
     */
    public boolean activateGhost() {
        if (ghostCooldown > 0) return false;
        ghostTimer    = GHOST_DURATION;
        ghostCooldown = GHOST_COOLDOWN;
        return true;
    }

    /**
     * Clears the Sprint-fired flag.
     * Called by {@code GameEngine} after applying the second movement step.
     */
    public void clearSprintFired() { sprintFiredThisTick = false; }

    /**
     * Returns whether a Sprint second step is pending this tick.
     *
     * @return {@code true} if Sprint was activated this tick
     */
    public boolean hasSprintFired() { return sprintFiredThisTick; }

    /**
     * Returns whether a Dash teleport is pending this tick.
     *
     * @return {@code true} if Dash was activated this tick
     */
    public boolean hasDashFired() { return dashFiredThisTick; }

    /**
     * Resolves the effect of landing on {@code cell}.
     * Handles score changes, item collection, keycard acquisition, door opening,
     * fragment combo tracking, and lethal tile checks.
     * Called automatically by {@link #move} and {@link #applyDash}.
     *
     * @param cell  the {@link MapSite} at the destination cell
     * @param board the current game board (used for door/fragment callbacks)
     * @param r     board row of the destination cell
     * @param c     board column of the destination cell
     */
    private void handleCell(MapSite cell, Board board, int r, int c) {
        switch (cell.getCellType()) {

            case DATA_FRAGMENT:
                int pts = cell.getValue();
                if (quantumTimer > 0) pts = (int)(pts * 2.5);
                score += pts;
                cell.collect();
                board.onFragmentCollected();
                // Fragment combo bonus: 3+ frags within FRAG_COMBO_WINDOW ticks
                if (fragComboTick < FRAG_COMBO_WINDOW) {
                    fragComboCount++;
                } else {
                    fragComboCount = 1; // first frag of a new window
                }
                fragComboTick = 0;     // reset window timer
                if (fragComboCount >= FRAG_COMBO_THRESH) {
                    score += FRAG_COMBO_BONUS;
                    fragComboCount = 0; // prevent repeated bonuses without a gap
                }
                break;

            case ENCRYPTION_KEY:
                score += cell.getValue();
                cell.collect();
                break;

            case MEDKIT:
                score += cell.getValue();
                cell.collect();
                break;

            case AMMO_PACK:
                ammo = Math.min(ammo + 5, MAX_AMMO);
                cell.collect();
                break;

            case CORRUPTED_NODE:
                score += cell.getValue();   // -25, consumed on contact
                cell.collect();
                if (score < 0) { scoreWentNegative = true; alive = false; }
                break;

            case FIREWALL_TRAP:
                // NOT consumed — persists on map.
                // SEC_TOKEN grants one free crossing per token held.
                if (firewallActive) {
                    if (secTokens > 0) {
                        secTokens--;   // absorb the damage
                    } else {
                        score += cell.getValue();   // -15
                        if (score < 0) { scoreWentNegative = true; alive = false; }
                    }
                }
                break;

            case KEYCARD_RED:
                keycards.add(CellType.KEYCARD_RED);
                cell.collect();
                break;

            case KEYCARD_GREEN:
                keycards.add(CellType.KEYCARD_GREEN);
                cell.collect();
                break;

            case KEYCARD_BLUE:
                keycards.add(CellType.KEYCARD_BLUE);
                cell.collect();
                break;

            case DOOR_RED:
            case DOOR_GREEN:
            case DOOR_BLUE:
                board.openDoor(r, c);
                break;

            case QUANTUM_PROC:
                quantumTimer = QUANTUM_DURATION;
                cell.collect();
                break;

            case OVERRIDE_CODE:
                freezeTimer = FREEZE_DURATION;
                cell.collect();
                break;

            case SEC_TOKEN:
                secTokens++;
                cell.collect();
                break;

            case SAFE_HAVEN:
                score += 5;
                break;

            default:
                break;
        }
    }
    /**
     * Decrements all active effect and cooldown timers by one tick.
     * Manages: {@code freezeTimer}, {@code quantumTimer}, {@code sprintCooldown},
     * {@code dashCooldown}, {@code ghostTimer}, {@code ghostCooldown}, and the
     * fragment-combo window counter. The combo streak resets when the window expires.
     * Should be called once per game tick by {@code GameEngine}.
     */
    public void tickEffects() {
        if (freezeTimer    > 0) freezeTimer--;
        if (quantumTimer   > 0) quantumTimer--;
        if (sprintCooldown > 0) sprintCooldown--;
        if (dashCooldown   > 0) dashCooldown--;
        if (ghostTimer     > 0) ghostTimer--;
        if (ghostCooldown  > 0) ghostCooldown--;
        // Fragment combo window countdown
        if (fragComboTick < FRAG_COMBO_WINDOW) fragComboTick++;
        else fragComboCount = 0; // window expired — reset streak
    }

    /**
     * Advances the walk animation frame counter by one step.
     * Frames change every {@value #ANIM_TICK_RATE} calls, cycling through
     * {@value #WALK_FRAMES} frames.
     */
    private void advanceAnimation() {
        if (++animationTickCounter >= ANIM_TICK_RATE) {
            animationTickCounter = 0;
            animationFrame = (animationFrame + 1) % WALK_FRAMES;
        }
    }

    /**
     * Draws ECHO-7's sprite and all active visual effects at the correct pixel
     * position for the given {@code cellSize}. Rendering layers back to front:
     * Ghost Protocol aura, Sprint-ready ring, Dash-ready ring, EMP low-ammo glow,
     * freeze glow, shield bubble, drop shadow, body, armour ring, facing dot,
     * eyes, antenna, quantum ring.
     *
     * @param g2d      the {@link Graphics2D} context to render into
     * @param cellSize pixel size of one board cell
     */
    public void draw(Graphics2D g2d, int cellSize) {
        int px = col * cellSize + (cellSize - SPRITE_W) / 2;
        int py = row * cellSize + (cellSize - SPRITE_H) / 2;

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                             RenderingHints.VALUE_ANTIALIAS_ON);

        // Ghost Protocol — white aura pulse
        if (ghostTimer > 0) {
            float alpha = 35 + (float)(Math.sin(System.currentTimeMillis() / 120.0) * 20);
            g2d.setColor(new Color(255, 255, 255, (int) Math.min(255, Math.max(0, alpha))));
            g2d.fillOval(px - 6, py - 6, SPRITE_W + 12, SPRITE_H + 12);
            g2d.setColor(COL_GHOST_AURA);
            g2d.setStroke(new BasicStroke(1.5f));
            g2d.drawOval(px - 6, py - 6, SPRITE_W + 12, SPRITE_H + 12);
            g2d.setStroke(new BasicStroke(1f));
        }

        // Sprint ready indicator — faint yellow outer ring
        if (sprintCooldown == 0) {
            g2d.setColor(COL_SPRINT_RING);
            g2d.setStroke(new BasicStroke(0.8f));
            g2d.drawOval(px - 7, py - 7, SPRITE_W + 14, SPRITE_H + 14);
            g2d.setStroke(new BasicStroke(1f));
        }

        // Dash ready indicator — faint blue outer ring (inside sprint ring)
        if (dashCooldown == 0) {
            g2d.setColor(COL_DASH_RING);
            g2d.setStroke(new BasicStroke(0.8f));
            g2d.drawOval(px - 9, py - 9, SPRITE_W + 18, SPRITE_H + 18);
            g2d.setStroke(new BasicStroke(1f));
        }

        // EMP glow when ammo low
        if (ammo <= 3 && ammo > 0) {
            g2d.setColor(COL_EMP_GLOW);
            g2d.fillOval(px - 4, py - 4, SPRITE_W + 8, SPRITE_H + 8);
        }

        if (freezeTimer > 0) {
            g2d.setColor(COL_FREEZE_GLOW);
            g2d.fillOval(px - 5, py - 5, SPRITE_W + 10, SPRITE_H + 10);
        }

        if (shieldActive) {
            g2d.setColor(COL_SHIELD);
            g2d.fillOval(px - 4, py - 4, SPRITE_W + 8, SPRITE_H + 8);
            g2d.setColor(COL_SHIELD_RIM);
            g2d.drawOval(px - 4, py - 4, SPRITE_W + 8, SPRITE_H + 8);
        }

        g2d.setColor(COL_SHADOW);
        g2d.fillOval(px + 2, py + SPRITE_H - 3, SPRITE_W - 4, 5);

        g2d.setColor(COL_BODY);
        g2d.fillOval(px + 1, py + 1, SPRITE_W - 2, SPRITE_H - 2);

        g2d.setColor(COL_ARMOUR_RING);
        g2d.drawOval(px + 3, py + 3, SPRITE_W - 6, SPRITE_H - 6);

        g2d.setColor(COL_FACING_DOT);
        int cx  = px + SPRITE_W / 2;
        int cy  = py + SPRITE_H / 2;
        int len = 5;
        g2d.fillOval(cx + facingDirection.dCol() * len - 2,
                     cy + facingDirection.dRow() * len - 2, 4, 4);

        g2d.setColor(COL_EYES);
        g2d.fillOval(px + 4, py + 6, 3, 3);
        g2d.fillOval(px + 9, py + 6, 3, 3);

        g2d.setColor(COL_ANTENNA);
        g2d.fillOval(px + SPRITE_W / 2 - 1, py, 3, 3);

        if (quantumTimer > 0) {
            g2d.setColor(COL_QUANTUM_RING);
            g2d.setStroke(new BasicStroke(1.2f));
            g2d.drawOval(px - 3, py - 3, SPRITE_W + 6, SPRITE_H + 6);
            g2d.setStroke(new BasicStroke(1f));
        }
    }

    /**
     * Adds {@code delta} to the player's score.
     * Called by {@code GameEngine} for kill rewards and other externally triggered
     * score changes.
     *
     * @param delta points to add (may be negative)
     */
    public void addScore(int delta) { score += delta; }

    /**
     * Directly sets the player's score to {@code value}.
     *
     * @param value the new score value
     */
    public void setScore(int value) { score = value; }

    /** Toggles the energy shield on or off. */
    public void toggleShield() { shieldActive = !shieldActive; }

    /**
     * Sets whether the global firewall system is active this tick.
     *
     * @param b {@code true} to enable, {@code false} to disable
     */
    public void setFirewallActive(boolean b) { firewallActive = b; }

    /**
     * Returns whether the global firewall is currently active.
     *
     * @return {@code true} if the firewall is active
     */
    public boolean isFirewallActive() { return firewallActive; }

    /**
     * Sets the alive state of ECHO-7 directly.
     *
     * @param b {@code false} to kill the player immediately
     */
    public void setAlive(boolean b) { alive = b; }

    /**
     * Adds {@code n} ammo to the EMP blaster, capped at {@value #MAX_AMMO}.
     *
     * @param n number of ammo units to add
     */
    public void addAmmo(int n) { ammo = Math.min(ammo + n, MAX_AMMO); }

    /**
     * Returns whether ECHO-7 is still alive.
     *
     * @return {@code true} if ECHO-7 is still in play
     */
    public boolean isAlive() { return alive; }

    /**
     * Returns the current score.
     *
     * @return the player's current score
     */
    public int getScore() { return score; }

    /**
     * Returns the current board row.
     *
     * @return row index of ECHO-7's position
     */
    public int getRow() { return row; }

    /**
     * Returns the current board column.
     *
     * @return column index of ECHO-7's position
     */
    public int getCol() { return col; }

    /**
     * Returns whether the energy shield is toggled on.
     *
     * @return {@code true} if the shield is active
     */
    public boolean isShieldActive() { return shieldActive; }

    /**
     * Returns whether the OVERRIDE_CODE freeze effect is currently active.
     *
     * @return {@code true} if ECHO-7 is frozen
     */
    public boolean isFreezeActive() { return freezeTimer > 0; }

    /**
     * Returns the ticks remaining on the freeze effect.
     *
     * @return ticks remaining, or 0 if inactive
     */
    public int getFreezeTimer() { return freezeTimer; }

    /**
     * Returns the ticks remaining on the QUANTUM_PROC score multiplier.
     *
     * @return ticks remaining, or 0 if inactive
     */
    public int getQuantumTimer() { return quantumTimer; }

    /**
     * Returns the set of keycards collected this run.
     *
     * @return the set of {@link CellType} keycard values held by the player
     */
    public Set<CellType> getKeycards() { return keycards; }

    /**
     * Returns the current EMP ammo count.
     *
     * @return number of shots remaining
     */
    public int getAmmo() { return ammo; }

    /**
     * Returns the number of SEC_TOKEN tiles currently held.
     *
     * @return count of held security tokens
     */
    public int getSecTokens() { return secTokens; }

    /**
     * Returns the ticks remaining before Sprint can be used again.
     *
     * @return cooldown ticks remaining, or 0 if ready
     */
    public int getSprintCooldown() { return sprintCooldown; }

    /**
     * Returns the ticks remaining before Dash can be used again.
     *
     * @return cooldown ticks remaining, or 0 if ready
     */
    public int getDashCooldown() { return dashCooldown; }

    /**
     * Returns the ticks remaining on the Ghost Protocol invulnerability window.
     *
     * @return ticks remaining, or 0 if inactive
     */
    public int getGhostTimer() { return ghostTimer; }

    /**
     * Returns the ticks remaining before Ghost Protocol can be activated again.
     *
     * @return cooldown ticks remaining, or 0 if ready
     */
    public int getGhostCooldown() { return ghostCooldown; }

    /**
     * Returns whether Ghost Protocol invulnerability is currently active.
     *
     * @return {@code true} if ECHO-7 is currently invulnerable
     */
    public boolean isGhostActive() { return ghostTimer > 0; }

    /**
     * Returns the number of fragments collected in the current combo window.
     *
     * @return current fragment combo count
     */
    public int getFragComboCount() { return fragComboCount; }

    /**
     * Returns whether the player's score has ever dropped below zero this run.
     * Used by {@code GameEngine} to determine whether the run qualifies as perfect.
     *
     * @return {@code true} if score went negative at any point
     */
    public boolean hasScoreWentNegative() { return scoreWentNegative; }

    /**
     * Resets ECHO-7 to its initial state at the given board position.
     * Clears all effects, cooldowns, keycards, ammo, and score flags.
     * Should be called by {@code GameEngine} at the start of each new run.
     *
     * @param r new starting board row
     * @param c new starting board column
     */
    public void reset(int r, int c) {
        row              = r;
        col              = c;
        score            = START_SCORE;
        alive            = true;
        facingDirection  = Direction.DOWN;
        animationFrame   = 0;
        animationTickCounter = 0;
        shieldActive     = false;
        keycards.clear();
        freezeTimer      = 0;
        quantumTimer     = 0;
        ammo             = START_AMMO;
        secTokens        = 0;
        empFiredThisTick = false;
        sprintCooldown   = 0;
        dashCooldown     = 0;
        ghostTimer       = 0;
        ghostCooldown    = 0;
        sprintFiredThisTick = false;
        dashFiredThisTick   = false;
        fragComboTick       = FRAG_COMBO_WINDOW;
        fragComboCount      = 0;
        scoreWentNegative   = false;
    }

    /**
     * Returns a concise debug string containing position, score, alive status,
     * ammo, shield, freeze timer, and quantum timer.
     *
     * @return formatted debug string
     */
    @Override
    public String toString() {
        return String.format(
            "[ECHO-7] pos=(%d,%d) score=%d alive=%b ammo=%d shield=%b freeze=%d quantum=%d",
            row, col, score, alive, ammo, shieldActive, freezeTimer, quantumTimer);
    }
}
