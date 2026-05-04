package engine;


import java.util.Random;


/**
 * Deterministic {@link Random} subclass used in {@link CombatSystemTest}.
 *
 * <p>Overrides {@link #nextFloat()} and {@link #nextInt(int)} so that tests
 * can predict combat outcomes without relying on seed arithmetic.
 *
 * <ul>
 *   <li>{@link #nextFloat()} always returns the value supplied at construction —
 *       callers choose either "always drop" ({@code <= 0.30f}) via
 *       {@link #alwaysDrop()} or "never drop" ({@code > 0.30f}) via
 *       {@link #neverDrop()}.</li>
 *   <li>{@link #nextInt(int)} always returns {@code 0}, making list and array
 *       look-ups deterministic (ammo-spawn interval init, drop-type selection).</li>
 * </ul>
 *
 * <p>The static factory methods make the intent explicit at every call-site so
 * readers do not need to interpret a raw float literal.
 */
public class ControlledRandom extends Random {


    /**
     * The value returned by every call to {@link #nextFloat()}.
     * Set once at construction and never changed.
     */
    private final float floatValue;


    /**
     * Private constructor. Use {@link #neverDrop()} or {@link #alwaysDrop()}
     * to obtain an instance.
     *
     * <p>A fixed seed of {@code 0} is passed to the superclass so that any
     * {@link Random} methods not overridden here remain stable across runs.
     *
     * @param floatValue the value that {@link #nextFloat()} will always return
     */
    private ControlledRandom(float floatValue) {
        super(0);
        this.floatValue = floatValue;
    }


    /**
     * Returns a {@link ControlledRandom} whose {@link #nextFloat()} always
     * returns {@code 1.0f}. Because {@code 1.0f > 0.30f}, every drop-chance
     * check in {@link CombatSystem} will fail, so no loot is ever dropped.
     *
     * @return a deterministic instance that suppresses all drops
     */
    public static ControlledRandom neverDrop() {
        return new ControlledRandom(1.0f);
    }


    /**
     * Returns a {@link ControlledRandom} whose {@link #nextFloat()} always
     * returns {@code 0.0f}. Because {@code 0.0f <= 0.30f}, every drop-chance
     * check in {@link CombatSystem} will succeed, so loot is always dropped.
     *
     * @return a deterministic instance that guarantees a drop on every kill
     */
    public static ControlledRandom alwaysDrop() {
        return new ControlledRandom(0.0f);
    }


    /**
     * Returns the fixed float value supplied at construction, overriding the
     * pseudo-random behaviour of the superclass. This allows tests to control
     * whether a drop-chance threshold is met without relying on seed arithmetic.
     *
     * @return the constant float value configured for this instance
     */
    @Override
    public float nextFloat() {
        return floatValue;
    }


    /**
     * Always returns {@code 0}, making every list and array look-up in
     * {@link CombatSystem} deterministic. Used for ammo-spawn interval
     * initialisation and drop-type selection so tests can assert the exact
     * item type that will be placed on the board.
     *
     * @param bound upper bound (exclusive), ignored by this implementation
     * @return {@code 0} unconditionally
     */
    @Override
    public int nextInt(int bound) {
        return 0;
    }
}
