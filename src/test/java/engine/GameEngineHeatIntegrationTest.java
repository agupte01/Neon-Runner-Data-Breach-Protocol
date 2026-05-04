package engine;


import characters.SentinelAI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;


import java.awt.event.KeyEvent;


import static org.junit.jupiter.api.Assertions.*;


/**
 * Integration tests that verify {@link HeatSystem} behaviour as driven through
 * the full {@link GameEngine} pipeline.
 *
 * <p>Each test creates a fresh {@link GameEngine} with a real 48×36 board. Enemies
 * are spawned in the far corner of the board by default, well away from the player's
 * starting position at (1,1), so they do not accidentally contribute adjacent-enemy
 * heat unless a test explicitly positions them.</p>
 *
 * <p>Heat state is read through {@code engine.getHeat()} and driven by calling
 * {@code engine.handleInput()}, which internally runs the full {@code tick()} chain.
 * Within a single {@code handleInput} call, heat changes are applied in this order:</p>
 * <ol>
 *   <li>EMP heat added <em>before</em> the tick (in the {@code handleInput} switch
 *       block).</li>
 *   <li>Tick: {@code heat.decay(safeHavenActive)} — passive or safe-haven decay.</li>
 *   <li>Tick: {@code heat += GAIN_ADJACENT_ENEMY} if any enemy is within Manhattan
 *       distance 1.</li>
 *   <li>Tick: {@code heat += GAIN_DRONE_DETECTION} if any drone just entered chase
 *       mode.</li>
 * </ol>
 */
@DisplayName("GameEngine ↔ HeatSystem integration")
class GameEngineHeatIntegrationTest {


    private GameEngine engine;


    /** Key code for firing an EMP shot (also advances one tick). */
    private static final int EMP   = KeyEvent.VK_SPACE;


    /** Key code for moving right (advances one tick without firing). */
    private static final int RIGHT = KeyEvent.VK_RIGHT;


    /**
     * Key code for moving left. At column 1 the outer wall blocks movement, so the
     * player stays in place while still consuming a tick — useful for triggering
     * decay without repositioning the player.
     */
    private static final int LEFT  = KeyEvent.VK_LEFT;


    /**
     * Constructs a fresh engine before every test. Enemies spawn far from (1,1)
     * so there is no ambient adjacent-enemy heat unless a test adds its own.
     */
    @BeforeEach
    void setUp() {
        engine = new GameEngine();
    }


    /**
     * Confirms that the heat meter starts at exactly zero when the engine is first
     * constructed.
     */
    @Test
    @DisplayName("heat starts at 0 on construction")
    void heatInitiallyZero() {
        assertEquals(0, engine.getHeat().getHeat());
    }


    /**
     * Verifies that firing one EMP raises heat by {@link HeatSystem#GAIN_EMP_FIRED}
     * (+8) and that the immediately following passive decay brings the net change to
     * +7 from a cold start.
     *
     * <p>Heat timeline: {@code 0 → +8 (EMP fired) → −1 (decay) = 7}.</p>
     */
    @Test
    @DisplayName("firing EMP adds +8 heat before decay (net +7)")
    void empFiredAddsHeat() {
        engine.handleInput(EMP);
        assertEquals(HeatSystem.GAIN_EMP_FIRED - 1, engine.getHeat().getHeat());
    }


    /**
     * Verifies that five EMP shots are sufficient to push heat past the
     * {@link HeatSystem#THRESHOLD_WARM} boundary of 31, confirming the threshold
     * system responds to realistic in-game firing patterns.
     *
     * <p>Expected heat after five shots: 5 × (8 − 1) = 35 ≥ 31 (WARM).</p>
     */
    @Test
    @DisplayName("five EMP shots raise heat above WARM threshold (31)")
    void fiveEmpShotsExceedWarmThreshold() {
        for (int i = 0; i < 5; i++) engine.handleInput(EMP);
        assertTrue(engine.getHeat().getHeat() >= HeatSystem.THRESHOLD_WARM);
    }


    /**
     * Confirms that passive decay subtracts exactly 1 point of heat per tick when
     * the player is not standing on a safe-haven tile.
     *
     * <p>The player moves left into the outer wall at column 0, which blocks the
     * move but still advances the tick, giving us a clean decay measurement without
     * any position change.</p>
     */
    @Test
    @DisplayName("passive decay subtracts 1 per tick when not on safe haven")
    void passiveDecayOnePerTick() {
        engine.getHeat().add(20);
        engine.handleInput(LEFT); // blocked by outer wall; tick fires, no EMP or adjacent enemy
        assertEquals(19, engine.getHeat().getHeat());
    }


    /**
     * Verifies that standing on a safe-haven tile causes heat to decay by 5 per tick
     * instead of the normal 1.
     *
     * <p>Setup: player teleported to (6,5), which is a {@code SAFE_HAVEN} tile inside
     * Room A. Moving left is blocked by Room A's left wall at (6,4), so the player
     * stays on the safe-haven tile while the tick fires.</p>
     *
     * <p>Heat timeline: {@code 20 − 5 (safe-haven decay) = 15}.</p>
     */
    @Test
    @DisplayName("safe-haven tile decays heat by 5 per tick")
    void safeHavenDecayFivePerTick() {
        engine.getPlayer().reset(6, 5);
        engine.getHeat().add(20);
        engine.handleInput(LEFT); // blocked by wall at (6,4); player remains on safe-haven tile
        assertEquals(15, engine.getHeat().getHeat());
    }


    /**
     * Verifies that an enemy at Manhattan distance 1 from the player causes
     * {@link HeatSystem#GAIN_ADJACENT_ENEMY} (+3) to be added each tick.
     *
     * <p>Setup: player at (5,5) inside Room A; sentinel at (6,5), exactly one row
     * below. Moving left is blocked by Room A's left wall, so the player stays at
     * (5,5) and the proximity check fires cleanly.</p>
     */
    @Test
    @DisplayName("enemy at Manhattan distance 1 adds +3 heat per tick")
    void adjacentEnemyAddsThreeHeat() {
        engine.getSentinels().clear();
        engine.getSentinels().add(new SentinelAI(99, 6, 5));
        engine.getPlayer().reset(5, 5);


        engine.handleInput(LEFT); // decay: max(0, 0−1) = 0; adjacent: 0 + 3 = 3
        assertEquals(HeatSystem.GAIN_ADJACENT_ENEMY, engine.getHeat().getHeat());
    }


    /**
     * Confirms that an enemy more than 1 cell away from the player does not trigger
     * the adjacent-enemy heat gain, leaving heat unchanged (clamped at 0 after
     * decay).
     */
    @Test
    @DisplayName("distant enemy (distance > 1) does not trigger heat gain")
    void distantEnemyDoesNotAddHeat() {
        engine.getSentinels().clear();
        engine.getSentinels().add(new SentinelAI(99, 4, 1)); // 3 rows below player at (1,1)


        engine.handleInput(LEFT); // decay: 0 − 1 → clamped to 0; no proximity gain
        assertEquals(0, engine.getHeat().getHeat());
    }


    /**
     * Verifies the lower boundary of the {@code WARM} threshold: heat of 30 stays
     * at threshold 0 (COLD), while 31 crosses into threshold 1 (WARM).
     */
    @Test
    @DisplayName("threshold 1 (WARM) starts at heat 31")
    void warmThresholdBoundary() {
        engine.getHeat().add(30);
        assertEquals(0, engine.getHeat().getThreshold()); // one below WARM
        engine.getHeat().add(1);
        assertEquals(1, engine.getHeat().getThreshold()); // exactly at WARM
    }


    /**
     * Verifies the lower boundary of the {@code RAGE} threshold: heat of 90 stays
     * at threshold 2 (HOT), while 91 crosses into threshold 3 (RAGE).
     */
    @Test
    @DisplayName("threshold 3 (RAGE) starts at heat 91")
    void rageThresholdBoundary() {
        engine.getHeat().add(90);
        assertEquals(2, engine.getHeat().getThreshold()); // one below RAGE
        engine.getHeat().add(1);
        assertEquals(3, engine.getHeat().getThreshold()); // exactly at RAGE
    }


    /**
     * Confirms that {@link HeatSystem#isRageMode()} returns {@code true} once heat
     * reaches or exceeds 91.
     */
    @Test
    @DisplayName("isRageMode() returns true at 91+")
    void rageModeTrueAt91() {
        engine.getHeat().add(91);
        assertTrue(engine.getHeat().isRageMode());
    }


    /**
     * Verifies that calling {@link GameEngine#restart()} resets the heat meter back
     * to zero, regardless of how high it was before the restart.
     */
    @Test
    @DisplayName("heat resets to 0 on engine.restart()")
    void heatResetOnRestart() {
        engine.getHeat().add(75);
        engine.restart();
        assertEquals(0, engine.getHeat().getHeat());
    }
}
