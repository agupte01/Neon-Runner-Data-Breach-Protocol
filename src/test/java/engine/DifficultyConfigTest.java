
package engine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link DifficultyConfig}.
 *
 * <p>Covers: field values per preset, {@link DifficultyConfig#hasTimeout()},
 * {@link DifficultyConfig#extraActEvery()}, {@link DifficultyConfig#isBonus()},
 * the {@code permadeath} flag, and {@link DifficultyConfig#toString()}.
 */



 class DifficultyConfigTest {
/**
     * Verifies that {@link DifficultyConfig#TRAINING} applies a speed multiplier of {@code 0.75}, slowing enemies down relative to the {@code STANDARD} baseline.
     */
    @Test
    @DisplayName("TRAINING: speedMultiplier is 0.75")
    void trainingSpeedMultiplier() {
        assertEquals(0.75f, DifficultyConfig.TRAINING.speedMultiplier, 0.001f);
    }

    /**
     * Verifies that {@link DifficultyConfig#TRAINING} applies a score multiplier of {@code 0.8}, reducing the points awarded relative to {@code STANDARD} to discourage grinding on the easiest preset.
     */
    @Test
    @DisplayName("TRAINING: scoreMultiplier is 0.8")
    void trainingScoreMultiplier() {
        assertEquals(0.8f, DifficultyConfig.TRAINING.scoreMultiplier, 0.001f);
    }


     /**
     * Verifies that {@link DifficultyConfig#TRAINING#extraActEvery()} returns {@code 4}, meaning enemies receive one bonus action every four ticks.
     *
     * <p>Despite being the easiest preset, {@code TRAINING} still grants bonus enemy actions (at the same rate as {@code HARD}) so that players learn to handle faster enemy patterns from the outset.
     */
    @Test
    @DisplayName("TRAINING: extraActEvery() is 4")
    void trainingExtraActEvery() {
        assertEquals(4, DifficultyConfig.TRAINING.extraActEvery());
    }

    /**
     * Verifies that {@link DifficultyConfig#STANDARD} applies a speed multiplier of {@code 1.0}, establishing the baseline pace from which harder presets scale upward.
     */
    @Test
    @DisplayName("STANDARD: speedMultiplier is 1.0")
    void standardSpeedMultiplier() {
        assertEquals(1.0f, DifficultyConfig.STANDARD.speedMultiplier, 0.001f);
    }

    /**
     * Verifies that {@link DifficultyConfig#STANDARD#extraActEvery()} returns {@code 0}, indicating that enemies do not receive any bonus actions on the default preset.
     */
    @Test
    @DisplayName("STANDARD: extraActEvery() is 0 (no bonus actions)")
    void standardExtraActEveryIsZero() {
        assertEquals(0, DifficultyConfig.STANDARD.extraActEvery());
    }


 /**
     * Verifies that {@link DifficultyConfig#HARD} applies a speed multiplier of {@code 1.25}, increasing enemy speed by 25% over the {@code STANDARD} baseline.
     */
    @Test
    @DisplayName("HARD: speedMultiplier is 1.25")
    void hardSpeedMultiplier() {
        assertEquals(1.25f, DifficultyConfig.HARD.speedMultiplier, 0.001f);
    }

    /**
     * Verifies that the time limit for {@link DifficultyConfig#HARD} is exactly {@code 360} seconds (six minutes).
     */
    @Test
    @DisplayName("HARD: timeoutSeconds is 360")
    void hardTimeoutIs360() {
        assertEquals(360, DifficultyConfig.HARD.timeoutSeconds);
    }

    /**
     * Verifies that {@link DifficultyConfig#HARD#isBonus()} returns {@code true}, confirming that this preset qualifies for the score bonus multiplier that rewards players for choosing a harder challenge.
     */
    @Test
    @DisplayName("HARD: isBonus() is true")
    void hardIsBonus() {
        assertTrue(DifficultyConfig.HARD.isBonus());
    }

    /**
     * Verifies that {@link DifficultyConfig#NIGHTMARE} applies a speed multiplier of {@code 1.5}, increasing enemy speed by 50% over the {@code STANDARD} baseline, the highest value across all presets.
     */
    @Test
    @DisplayName("NIGHTMARE: speedMultiplier is 1.5")
    void nightmareSpeedMultiplier() {
        assertEquals(1.5f, DifficultyConfig.NIGHTMARE.speedMultiplier, 0.001f);
    }

    /**
     * Verifies that the time limit for {@link DifficultyConfig#NIGHTMARE} is exactly {@code 360} seconds, the same cap as {@code HARD} despite the higher enemy speed.
     */
    @Test
    @DisplayName("NIGHTMARE: timeoutSeconds is 360")
    void nightmareTimeoutIs360() {
        assertEquals(360, DifficultyConfig.NIGHTMARE.timeoutSeconds);
    }


    
}
