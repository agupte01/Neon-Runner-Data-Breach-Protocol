package engine;

import board.Board;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.event.KeyEvent;
import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DifficultyConfig integration")
class DifficultyIntegrationTest {

    private GameEngine engine;

    private static final int LEFT  = KeyEvent.VK_LEFT;
    private static final int RIGHT = KeyEvent.VK_RIGHT;

    private static final int EXIT_ROW = Board.BOARD_ROWS - 2;
    private static final int EXIT_COL = Board.BOARD_COLS - 1;

    @BeforeEach
    void setUp() {
        engine = new GameEngine();
    }

    @Test
    @DisplayName("TRAINING has no timeout (hasTimeout() == false)")
    void trainingHasNoTimeout() {
        assertFalse(DifficultyConfig.TRAINING.hasTimeout());
        assertEquals(-1, DifficultyConfig.TRAINING.timeoutSeconds);
    }

    @Test
    @DisplayName("HARD has a 360-second timeout")
    void hardHas360SecondTimeout() {
        assertTrue(DifficultyConfig.HARD.hasTimeout());
        assertEquals(360, DifficultyConfig.HARD.timeoutSeconds);
    }

    @Test
    @DisplayName("NIGHTMARE has a 360-second timeout")
    void nightmareHas360SecondTimeout() {
        assertTrue(DifficultyConfig.NIGHTMARE.hasTimeout());
        assertEquals(360, DifficultyConfig.NIGHTMARE.timeoutSeconds);
    }

    @Test
    @DisplayName("TRAINING isBonus() is false; HARD and NIGHTMARE isBonus() is true")
    void isBonusFlags() {
        assertFalse(DifficultyConfig.TRAINING.isBonus());
        assertFalse(DifficultyConfig.STANDARD.isBonus());
        assertTrue(DifficultyConfig.HARD.isBonus());
        assertTrue(DifficultyConfig.NIGHTMARE.isBonus());
    }

    @Test
    @DisplayName("setDifficulty(TRAINING) sets player score to 150 immediately")
    void trainingSetsDifficultyScore150() {
        engine.setDifficulty(DifficultyConfig.TRAINING);
        assertEquals(150, engine.getPlayer().getScore());
    }

    @Test
    @DisplayName("restart() restores TRAINING score to 150 after player.reset() zeroed it")
    void restartRestoresTrainingScore() {
        engine.setDifficulty(DifficultyConfig.TRAINING);
        assertEquals(150, engine.getPlayer().getScore());

        engine.restart();
        assertEquals(150, engine.getPlayer().getScore(),
            "TRAINING score must be restored to 150 on restart");
    }

    // Uses reflection to alter the private startTimeMs field, simulating time elapsed without thread sleeps
    private void backdateStartTime(GameEngine ge, int secondsInPast) throws Exception {
        Field f = GameEngine.class.getDeclaredField("startTimeMs");
        f.setAccessible(true);
        f.setLong(ge, System.currentTimeMillis() - (long) secondsInPast * 1000L);
    }

    @Test
    @DisplayName("HARD difficulty: elapsed time > 360s triggers LoseCause.TIMEOUT")
    void hardTimeoutTriggersLose() throws Exception {
        engine.setDifficulty(DifficultyConfig.HARD);
        backdateStartTime(engine, DifficultyConfig.HARD.timeoutSeconds + 1);

        engine.handleInput(LEFT); // Trigger engine update
        assertEquals(GameEngine.State.LOSE, engine.getState(),
            "HARD timeout must transition to LOSE");
        assertEquals(GameEngine.LoseCause.TIMEOUT, engine.getLoseCause());
    }

    @Test
    @DisplayName("STANDARD difficulty: long elapsed time does NOT trigger timeout LOSE")
    void standardNoTimeoutEvenAfterLongTime() throws Exception {
        engine.setDifficulty(DifficultyConfig.STANDARD);
        backdateStartTime(engine, 9999);

        engine.handleInput(LEFT); // Trigger engine update
        assertNotEquals(GameEngine.LoseCause.TIMEOUT, engine.getLoseCause(),
            "STANDARD has no timeout; LoseCause must not be TIMEOUT");
    }

    @Test
    @DisplayName("HARD timeout does not fire before 360s have elapsed")
    void hardTimeoutDoesNotFireBeforeDeadline() throws Exception {
        engine.setDifficulty(DifficultyConfig.HARD);
        backdateStartTime(engine, 300);

        engine.handleInput(LEFT); // Trigger engine update
        assertNotEquals(GameEngine.LoseCause.TIMEOUT, engine.getLoseCause(),
            "HARD timeout must not fire before 360s have elapsed");
    }

    @Test
    @DisplayName("STANDARD WIN: score × 1.0 — score is unchanged by multiplier")
    void standardMultiplierOnWin() {
        engine.setDifficulty(DifficultyConfig.STANDARD);
        int preWinScore = engine.getPlayer().getScore();

        // Simulate collecting all fragments to satisfy the win condition
        int total = engine.getBoard().getTotalFragments();
        for (int i = 0; i < total; i++) engine.getBoard().onFragmentCollected();
        
        engine.getPlayer().reset(EXIT_ROW, EXIT_COL - 1);
        engine.handleInput(RIGHT); // Move into exit

        assertEquals(GameEngine.State.WIN, engine.getState());
        assertEquals((int)((preWinScore + 200) * 1.0f), engine.getPlayer().getScore());
    }

    @Test
    @DisplayName("TRAINING WIN: score × 0.8 — score is reduced by multiplier")
    void trainingMultiplierOnWin() {
        engine.setDifficulty(DifficultyConfig.TRAINING);

        // Simulate collecting all fragments to satisfy the win condition
        int total = engine.getBoard().getTotalFragments();
        for (int i = 0; i < total; i++) engine.getBoard().onFragmentCollected();
        
        engine.getPlayer().reset(EXIT_ROW, EXIT_COL - 1);

        int preWinScore = engine.getPlayer().getScore();
        engine.handleInput(RIGHT); // Move into exit

        assertEquals(GameEngine.State.WIN, engine.getState());
        assertEquals((int)((preWinScore + 200) * 0.8f), engine.getPlayer().getScore());
    }

    @Test
    @DisplayName("NIGHTMARE WIN: score × 1.50")
    void nightmareMultiplierOnWin() {
        engine.setDifficulty(DifficultyConfig.NIGHTMARE);

        // Simulate collecting all fragments to satisfy the win condition
        int total = engine.getBoard().getTotalFragments();
        for (int i = 0; i < total; i++) engine.getBoard().onFragmentCollected();
        
        engine.getPlayer().reset(EXIT_ROW, EXIT_COL - 1);

        int preWinScore = engine.getPlayer().getScore();
        engine.handleInput(RIGHT); // Move into exit

        assertEquals(GameEngine.State.WIN, engine.getState());
        assertEquals((int)((preWinScore + 200) * 1.50f), engine.getPlayer().getScore());
    }

    @Test
    @DisplayName("WIN state prevents further game progression (handleInput is a no-op)")
    void winStateBlocksInput() {
        engine.setDifficulty(DifficultyConfig.STANDARD);
        
        // Setup win state
        int total = engine.getBoard().getTotalFragments();
        for (int i = 0; i < total; i++) engine.getBoard().onFragmentCollected();
        engine.getPlayer().reset(EXIT_ROW, EXIT_COL - 1);
        engine.handleInput(RIGHT);

        assertEquals(GameEngine.State.WIN, engine.getState());
        
        // Verify subsequent inputs are ignored
        int score = engine.getPlayer().getScore();
        engine.handleInput(RIGHT);
        assertEquals(score, engine.getPlayer().getScore(),
            "score must not change after WIN state is reached");
    }
}