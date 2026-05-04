package engine;

/**
 * Tracks ECHO-7's detection level on a clamped {@code 0..100} scale.
 *
 * <p>Heat rises when ECHO-7 does something loud or gets spotted:</p>
 * <ul>
 *   <li>{@link #GAIN_ADJACENT_ENEMY}  (+3)  — moving adjacent to any enemy</li>
 *   <li>{@link #GAIN_EMP_FIRED}       (+8)  — firing the EMP blaster</li>
 *   <li>{@link #GAIN_DRONE_DETECTION} (+15) — detected inside a PhantomDrone vision cone</li>
 * </ul>
 *
 * <p>Heat decays passively every tick and faster when the player is on
 * a {@code SAFE_HAVEN} tile.</p>
 *
 * <p>Four thresholds gate increasingly aggressive enemy behaviour:</p>
 * <pre>
 *   0–30   COLD    — normal
 *   31–60  WARM    — Sentinels move every tick (ignore safe-haven slow)
 *   61–90  HOT     — Drones widen cone to 60°; all enemies recalc path each tick
 *   91–100 RAGE    — enemies move 2 cells every 3 ticks (+20% effective speed)
 * </pre>
 */
public class HeatSystem {

    // ── Heat gain constants ───────────────────────────────────────────
    /** Heat added per tick when ECHO-7 is adjacent (Manhattan distance 1) to any enemy. */
    public static final int GAIN_ADJACENT_ENEMY  =  3;
    /** Heat added when ECHO-7 fires the EMP blaster. */
    public static final int GAIN_EMP_FIRED       =  8;
    /** Heat added when a PhantomDrone transitions into chase/detection mode. */
    public static final int GAIN_DRONE_DETECTION = 15;

    // ── Heat decay constants ──────────────────────────────────────────
    /** Passive decay applied every tick when not on a safe haven. */
    private static final int DECAY_PASSIVE    = 1;
    /** Faster decay applied when the player stands on a {@code SAFE_HAVEN} tile. */
    private static final int DECAY_SAFE_HAVEN = 5;

    // ── Threshold boundaries ──────────────────────────────────────────
    /** Heat level at which enemies enter WARM mode (Sentinels ignore safe-haven slow). */
    public static final int THRESHOLD_WARM = 31;
    /** Heat level at which enemies enter HOT mode (Drones widen detection cone). */
    public static final int THRESHOLD_HOT  = 61;
    /** Heat level at which enemies enter RAGE mode (bonus move every 3 ticks). */
    public static final int THRESHOLD_RAGE = 91;

    // ── State ─────────────────────────────────────────────────────────
    /** Current heat level; always clamped to [0, 100]. */
    private int heat;

    // ── Constructor ───────────────────────────────────────────────────

    /** Initialises heat to zero. */
    public HeatSystem() {
        heat = 0;
    }

    // ── Public API ────────────────────────────────────────────────────

    /**
     * Adds {@code amount} heat points, clamped to the maximum of 100.
     * Use the {@code GAIN_*} constants for consistent values across callers.
     *
     * @param amount positive integer heat to add
     */
    public void add(int amount) {
        heat = Math.min(100, heat + amount);
    }

    /**
     * Applies passive heat decay once per game tick.
     * Decay is {@link #DECAY_SAFE_HAVEN} when the player is on a safe-haven tile,
     * otherwise {@link #DECAY_PASSIVE}.
     *
     * @param onSafeHaven {@code true} when the player occupies a {@code SAFE_HAVEN} cell
     */
    public void decay(boolean onSafeHaven) {
        int drop = onSafeHaven ? DECAY_SAFE_HAVEN : DECAY_PASSIVE;
        heat = Math.max(0, heat - drop);
    }

    /**
     * Returns the current heat level in the range {@code [0, 100]}.
     *
     * @return raw heat value
     */
    public int getHeat() {
        return heat;
    }

    /**
     * Returns the current detection threshold stage (0–3).
     * <pre>
     *   0 = COLD  (0–30)
     *   1 = WARM  (31–60)
     *   2 = HOT   (61–90)
     *   3 = RAGE  (91–100)
     * </pre>
     *
     * @return threshold bucket for the current heat value
     */
    public int getThreshold() {
        if (heat >= THRESHOLD_RAGE) return 3;
        if (heat >= THRESHOLD_HOT)  return 2;
        if (heat >= THRESHOLD_WARM) return 1;
        return 0;
    }

    /**
     * Convenience check for whether heat has reached RAGE mode (threshold 3).
     *
     * @return {@code true} when heat is at or above {@link #THRESHOLD_RAGE}
     */
    public boolean isRageMode() {
        return heat >= THRESHOLD_RAGE;
    }

    /**
     * Resets heat back to zero.
     * Called by {@link GameEngine#restart()} at the start of each new run.
     */
    public void reset() {
        heat = 0;
    }
}
