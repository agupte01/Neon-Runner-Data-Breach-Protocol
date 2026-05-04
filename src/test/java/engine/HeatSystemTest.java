package engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link HeatSystem}.
 *
 * <p>Covers: initial state, {@link HeatSystem#add(int)} including upper-bound
 * clamping, {@link HeatSystem#decay(boolean)} for both passive and safe-haven
 * rates including lower-bound clamping, {@link HeatSystem#getThreshold()}
 * bucket boundaries, {@link HeatSystem#isRageMode()}, {@link HeatSystem#reset()}
 * and the three public {@code GAIN_*} constants.
 */
@DisplayName("HeatSystem")
class HeatSystemTest {

    private HeatSystem heat;

    /**
     * Creates a fresh {@link HeatSystem} before each test so that no state
     * leaks between test methods.
     */
    @BeforeEach
    void setUp() {
        heat = new HeatSystem();
    }

    /**
     * Verifies that a newly constructed {@link HeatSystem} reports a heat
     * level of {@code 0}, the lowest point on the clamped scale.
     */
    @Test
    @DisplayName("starts at zero")
    void initialHeatIsZero() {
        assertEquals(0, heat.getHeat());
    }
    /**
     * Verifies that {@link HeatSystem#add(int)} increases the heat level by
     * the supplied amount when the result stays within the {@code 0–100} range,
     * using {@link HeatSystem#GAIN_EMP_FIRED} ({@code +8}) as a representative value.
     */
    @Test
    @DisplayName("add() increases heat by the given amount")
    void addIncreasesHeat() {
        heat.add(HeatSystem.GAIN_EMP_FIRED);
        assertEquals(8, heat.getHeat());
    }

    /**
     * Verifies that {@link HeatSystem#add(int)} clamps the heat level at
     * {@code 100} when the sum would exceed the maximum, preventing the heat
     * from exceeding the defined scale.
     *
     * <p>Starting at {@code 95} and adding {@link HeatSystem#GAIN_DRONE_DETECTION}
     * ({@code +15}) would yield {@code 110} without clamping.
     */
    @Test
    @DisplayName("add() does not exceed 100")
    void addClampsAtMaximum() {
        heat.add(95);
        heat.add(HeatSystem.GAIN_DRONE_DETECTION);
        assertEquals(100, heat.getHeat());
    }

    /**
     * Verifies that {@link HeatSystem#decay(boolean) decay(false)} reduces
     * the heat level by {@code 1} per call, matching the
     * {@code DECAY_PASSIVE} rate used outside safe-haven tiles.
     */
    @Test
    @DisplayName("passive decay reduces heat by 1 per tick")
    void passiveDecayReducesByOne() {
        heat.add(10);
        heat.decay(false);
        assertEquals(9, heat.getHeat());
    }


    /**
     * Verifies that {@link HeatSystem#decay(boolean) decay(true)} reduces
     * the heat level by {@code 5} per call, matching the
     * {@code DECAY_SAFE_HAVEN} rate applied when the player stands on a
     * {@code SAFE_HAVEN} tile.
     */
    @Test
    @DisplayName("safe-haven decay reduces heat by 5 per tick")
    void safeHavenDecayReducesByFive() {
        heat.add(20);
        heat.decay(true);
        assertEquals(15, heat.getHeat());
    }

    /**
     * Verifies that {@link HeatSystem#decay(boolean) decay(true)} clamps the
     * heat level at {@code 0} when the safe-haven drop would otherwise produce
     * a negative result (e.g., heat {@code 3} minus {@code 5} would be {@code -2}).
     */
    @Test
    @DisplayName("decay() does not go below 0 (safe-haven)")
    void safeHavenDecayClampsAtZero() {
        heat.add(3);
        heat.decay(true);
        assertEquals(0, heat.getHeat());
    }

    /**
     * Verifies that {@link HeatSystem#getThreshold()} returns the correct
     * bucket index at all eight boundary values of the four heat ranges:
     * <ul>
     *   <li>Bucket {@code 0} (COLD): heat {@code 0–30}</li>
     *   <li>Bucket {@code 1} (WARM): heat {@code 31–60}</li>
     *   <li>Bucket {@code 2} (HOT):  heat {@code 61–90}</li>
     *   <li>Bucket {@code 3} (RAGE): heat {@code 91–100}</li>
     * </ul>
     *
     * @param heatValue        the heat level to set before querying the threshold
     * @param expectedThreshold the expected bucket index returned by {@code getThreshold()}
     */
    @ParameterizedTest(name = "heat={0} → threshold={1}")
    @CsvSource({
        "0,  0",
        "30, 0",
        "31, 1",
        "60, 1",
        "61, 2",
        "90, 2",
        "91, 3",
        "100,3"
    })
    @DisplayName("getThreshold() returns correct bucket at boundary values")
    void thresholdBoundaries(int heatValue, int expectedThreshold) {
        heat.add(heatValue);
        assertEquals(expectedThreshold, heat.getThreshold());
    }

    /**
     * Verifies that {@link HeatSystem#isRageMode()} returns {@code true} at
     * a heat level of {@code 91}, which is exactly the RAGE threshold value
     * ({@link HeatSystem#THRESHOLD_RAGE}).
     */
    @Test
    @DisplayName("isRageMode() is true at heat 91")
    void rageModeAt91() {
        heat.add(91);
        assertTrue(heat.isRageMode());
    }

    /**
     * Verifies that {@link HeatSystem#reset()} sets the heat level back to
     * {@code 0} regardless of how high it was before the call.
     */
    @Test
    @DisplayName("reset() returns heat to 0")
    void resetClearsHeat() {
        heat.add(75);
        heat.reset();
        assertEquals(0, heat.getHeat());
    }

    /**
     * Verifies that {@link HeatSystem#GAIN_EMP_FIRED} equals {@code 8},
     * the heat penalty applied each time the player fires the EMP blaster.
     * Changing this constant without updating this test is a deliberate signal
     * that game-balance values have shifted.
     */
    @Test
    @DisplayName("GAIN_EMP_FIRED constant is 8")
    void gainEmpFiredConstant() {
        assertEquals(8, HeatSystem.GAIN_EMP_FIRED);
    }

    /**
     * Verifies that {@link HeatSystem#GAIN_DRONE_DETECTION} equals {@code 15},
     * the heat penalty applied when a PhantomDrone transitions into detection
     * mode. Changing this constant without updating this test is a deliberate
     * signal that game-balance values have shifted.
     */
    @Test
    @DisplayName("GAIN_DRONE_DETECTION constant is 15")
    void gainDroneDetectionConstant() {
        assertEquals(15, HeatSystem.GAIN_DRONE_DETECTION);
    }
}