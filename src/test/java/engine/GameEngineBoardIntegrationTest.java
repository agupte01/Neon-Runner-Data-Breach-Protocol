package engine;

import board.Board;
import enums.CellType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.event.KeyEvent;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("GameEngine ↔ Board integration")
class GameEngineBoardIntegrationTest {

    private GameEngine engine;
    private Board      board;

    private static final int FRAG_ROW = 2;
    private static final int FRAG_COL = 6;

    private static final int EXIT_ROW = Board.BOARD_ROWS - 2;
    private static final int EXIT_COL = Board.BOARD_COLS - 1;

    private static final int RIGHT = KeyEvent.VK_RIGHT;
    private static final int LEFT  = KeyEvent.VK_LEFT;
    private static final int DOWN  = KeyEvent.VK_DOWN;
    private static final int UP    = KeyEvent.VK_UP;

    @BeforeEach
    void setUp() {
        engine = new GameEngine();
        board  = engine.getBoard();
    }

    @Test
    @DisplayName("stepping onto DATA_FRAGMENT increments collectedFragments")
    void fragmentCollectionIncrements() {
        int before = board.getCollectedFragments();
        engine.getPlayer().reset(FRAG_ROW, FRAG_COL - 1);
        engine.handleInput(RIGHT);
        assertEquals(before + 1, board.getCollectedFragments());
    }

    @Test
    @DisplayName("reaching EXIT without all fragments keeps state RUNNING")
    void exitWithoutFragsNotWin() {
        engine.getPlayer().reset(EXIT_ROW, EXIT_COL - 1);
        engine.handleInput(RIGHT);
        assertEquals(GameEngine.State.RUNNING, engine.getState());
    }

    @Test
    @DisplayName("reaching EXIT after all fragments collected triggers WIN")
    void exitWithAllFragsTriggersWin() {
        // Collect all required fragments before testing the exit
        int total = board.getTotalFragments();
        for (int i = 0; i < total; i++) board.onFragmentCollected();

        engine.getPlayer().reset(EXIT_ROW, EXIT_COL - 1);
        engine.handleInput(RIGHT);
        assertEquals(GameEngine.State.WIN, engine.getState());
    }

    @Test
    @DisplayName("stepping onto CORRUPTED_NODE deducts 25 score")
    void corruptedNodeDeductsScore() {
        engine.getPlayer().reset(8, 5);
        int scoreBefore = engine.getPlayer().getScore();
        engine.handleInput(RIGHT);
        assertEquals(scoreBefore - 25, engine.getPlayer().getScore());
    }

    @Test
    @DisplayName("score reaching exactly 0 via CORRUPTED_NODE does not kill player")
    void corruptedNodeAtZeroDoesNotKill() {
        engine.getPlayer().reset(8, 5);
        engine.getPlayer().setScore(25); // Will reach exactly 0 after 25 deduction
        engine.handleInput(RIGHT);
        assertEquals(0, engine.getPlayer().getScore());
        assertTrue(engine.getPlayer().isAlive(),
            "score of exactly 0 should not kill the player");
    }

    @Test
    @DisplayName("FIREWALL_TRAP deducts 15 score when firewall is lit")
    void firewallTrapDeductsScoreWhenLit() {
        engine.getPlayer().reset(14, 3);
        assertTrue(engine.isFirewallLit(), "firewall should be lit at start");
        int scoreBefore = engine.getPlayer().getScore();
        engine.handleInput(RIGHT);
        assertEquals(scoreBefore - 15, engine.getPlayer().getScore());
    }

    @Test
    @DisplayName("score going negative kills player and causes SCORE_DEPLETED LOSE")
    void scoreBelowZeroTriggersLose() {
        engine.getPlayer().reset(8, 5);
        engine.getPlayer().setScore(10); // Not enough to survive 25 deduction
        engine.handleInput(RIGHT);
        assertEquals(GameEngine.State.LOSE, engine.getState());
        assertEquals(GameEngine.LoseCause.SCORE_DEPLETED, engine.getLoseCause());
    }

    @Test
    @DisplayName("landing on ACCEL_RIGHT pad slides player one extra cell to the right")
    void accelRightSlidesOneCell() {
        engine.getPlayer().reset(11, 24);
        engine.handleInput(RIGHT);
        // Player should be shifted twice due to accel pad
        assertEquals(26, engine.getPlayer().getCol());
        assertEquals(11, engine.getPlayer().getRow());
    }

    @Test
    @DisplayName("stepping onto TELEPORT_A moves player to linked destination")
    void teleportAMovesPlayerToDestination() {
        engine.getPlayer().reset(2, 11);
        engine.handleInput(RIGHT); // Steps onto teleporter
        assertEquals(33, engine.getPlayer().getRow());
        assertEquals(30, engine.getPlayer().getCol());
    }

    @Test
    @DisplayName("restart resets state to RUNNING and rebuilds board")
    void restartResetsStateAndBoard() {
        // Force a loss
        engine.getPlayer().setAlive(false);
        engine.handleInput(LEFT);
        assertEquals(GameEngine.State.LOSE, engine.getState());

        engine.restart();
        assertEquals(GameEngine.State.RUNNING, engine.getState());
        assertEquals(0, board.getCollectedFragments()); // Verify board was rebuilt/reset
    }
}