package engine;

/**
 * Difficulty presets that control game speed, scoring, timeout, and permadeath.
 */
public enum DifficultyConfig {

    TRAINING   ("TRAINING",   0.75f,  -1,    false, 0.8f),
    STANDARD   ("STANDARD",   1.00f,  -1,    false, 1.0f),
    HARD       ("HARD",       1.25f,  360,   false, 1.25f),
    NIGHTMARE  ("NIGHTMARE",  1.50f,  360,   true,  1.50f);

    public final String  label;

    public final float   speedMultiplier;

    /** -1 means no timeout. */
    public final int     timeoutSeconds;

    public final boolean permadeath;

    public final float   scoreMultiplier;

    DifficultyConfig(String label, float speedMultiplier,
                     int timeoutSeconds, boolean permadeath, float scoreMultiplier) {
        this.label           = label;
        this.speedMultiplier = speedMultiplier;
        this.timeoutSeconds  = timeoutSeconds;
        this.permadeath      = permadeath;
        this.scoreMultiplier = scoreMultiplier;
    }

    /**
     * Returns whether this difficulty enforces a time limit.
     *
     * @return {@code true} if {@code timeoutSeconds} is positive
     */
    public boolean hasTimeout() { return timeoutSeconds > 0; }

    /**
     * Returns how often (in ticks) enemies receive an extra action.
     * 0 means no extra actions.
     *
     * @return tick interval for extra enemy actions
     */
    public int extraActEvery() {
        switch (this) {
            case TRAINING:  return 4;
            case HARD:      return 4;
            case NIGHTMARE: return 2;
            default:        return 0;
        }
    }

    /**
     * Returns whether this difficulty grants a score bonus multiplier.
     *
     * @return {@code true} for HARD and NIGHTMARE
     */
    public boolean isBonus() {
        return this == HARD || this == NIGHTMARE;
    }

    /**
     * Returns the display label for this difficulty.
     *
     * @return the label string
     */
    @Override
    public String toString() { return label; }
}