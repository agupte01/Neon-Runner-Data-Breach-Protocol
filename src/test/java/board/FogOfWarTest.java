package board;

import enums.CellType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link FogOfWar}.
 *
 * <p>Uses a small {@link TestBoard} (10×10) so tests are fast and deterministic.
 * Covers: initial state, reveal radius, fog-zone reduced radius, edge/boundary clamping, reset, and persistence of revealed cells.
 */

@DisplayName("FogOfWar")
class FogOfWarTest {
    

    private static final int ROWS = 10;
    private static final int COLS = 10;

    private FogOfWar fog;
    private TestBoard board;

    /**
     * Creates a fresh {@link FogOfWar} and {@link TestBoard} before each test so that no exploration state leaks between test methods.
     */
    @BeforeEach
    void setUp() {
        fog   = new FogOfWar(ROWS, COLS);
        board = new TestBoard(ROWS, COLS);
    }



    /**
     * Verifies that every cell in a newly created {@link FogOfWar} reports {@code false} from {@link FogOfWar#isExplored(int, int)}, confirming that the entire board starts hidden before any reveal call is made.
     */
    @Test
    @DisplayName("all cells are unexplored before any reveal")
    void allUnexploredAtStart() {
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                assertFalse(fog.isExplored(r, c),
                    "Expected unexplored at (" + r + "," + c + ")");
    }



    /**
     * Verifies that {@link FogOfWar#reveal(int, int, Board)} marks the cell at the exact center coordinate as explored, confirming that the player's own position is always visible after a reveal.
     */
    @Test
    @DisplayName("reveal() marks the center cell as explored")
    void revealMarksCenterExplored() {
        fog.reveal(5, 5, board);
        assertTrue(fog.isExplored(5, 5));
    }



    /**
     * Verifies that {@link FogOfWar#reveal(int, int, Board)} marks a cell located exactly {@link FogOfWar#VISION_RADIUS} steps away as explored, onfirming that the circular boundary is inclusive ({@code dr²+dc² ≤ r²}).
     *
     * <p>A 20×20 board is used here because on the default 10×10 board most cells at radius {@code 8} fall outside the grid boundary.
     */
    @Test
    @DisplayName("reveal() marks a cell exactly on the radius edge as explored (circular)")
    void revealMarksRadiusEdge() {
        FogOfWar largeFog   = new FogOfWar(20, 20);
        TestBoard largeBoard = new TestBoard(20, 20);
        largeFog.reveal(10, 10, largeBoard);

        assertTrue(largeFog.isExplored(10, 18), "Cell at exact radius should be explored");
    }


    
    /**
     * Verifies that standing on a {@link CellType#FOG_ZONE} tile causes {@link FogOfWar#reveal(int, int, Board)} to use the reduced radius {@link FogOfWar#FOG_ZONE_RADIUS} ({@code 5}) rather than the normal {@link FogOfWar#VISION_RADIUS} ({@code 8}).
     *
     * <p>A cell at distance {@code 5} must be explored (boundary inclusive), while a cell at distance {@code 6} must not be explored.
     */
    @Test
    @DisplayName("reveal() uses reduced radius (5) when standing on FOG_ZONE tile")
    void fogZoneReducesRadius() {
        FogOfWar largeFog   = new FogOfWar(20, 20);
        TestBoard largeBoard = new TestBoard(20, 20);
        largeBoard.setTestCell(10, 10, CellType.FOG_ZONE);

        largeFog.reveal(10, 10, largeBoard);

        assertTrue(largeFog.isExplored(10, 15), "Cell at fog radius edge should be explored");
        assertFalse(largeFog.isExplored(10, 16), "Cell beyond fog radius should not be explored");
    }

    /**
     * Verifies that calling {@link FogOfWar#reveal(int, int, Board)} with the player positioned at the top-left corner ({@code 0,0}) does not throw any exception, confirming that the bounds-clamping logic handles the case where part of the reveal radius falls outside the grid.
     */
    @Test
    @DisplayName("reveal() near board edge does not throw on out-of-bounds")
    void revealAtCornerNoException() {
        assertDoesNotThrow(() -> fog.reveal(0, 0, board));
    }

    /**
     * Verifies that cells explored in a previous {@link FogOfWar#reveal(int, int, Board)} call remain explored after a subsequent reveal at a different position, confirming that exploration is additive and never erases prior state.
     */
    @Test
    @DisplayName("explored cells stay explored after a second reveal elsewhere")
    void explorationPersistsAcrossRevealCalls() {
        fog.reveal(5, 5, board);
        assertTrue(fog.isExplored(5, 5));

        fog.reveal(1, 1, board);

        assertTrue(fog.isExplored(5, 5), "Previously explored cell should remain explored");
    }

    /**
     * Verifies that {@link FogOfWar#reset()} marks every cell as unexplored, so that {@link FogOfWar#isExplored(int, int)} returns {@code false} for all positions after the reset, regardless of what was explored before.
     */
    @Test
    @DisplayName("reset() clears all explored cells")
    void resetClearsAllExplored() {
        fog.reveal(5, 5, board);
        fog.reset();

        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                assertFalse(fog.isExplored(r, c),
                    "Cell (" + r + "," + c + ") should be unexplored after reset");
    }

    /**
     * Verifies that {@link FogOfWar#VISION_RADIUS} equals {@code 8}, the normal circular reveal radius used on all non-fog tiles. Changing this constant without updating this test is a deliberate signal that the vision range has been rebalanced.
     */
    @Test
    @DisplayName("VISION_RADIUS constant is 8")
    void visionRadiusConstant() {
        assertEquals(8, FogOfWar.VISION_RADIUS);
    }

    /**
     * Verifies that {@link FogOfWar#FOG_ZONE_RADIUS} equals {@code 5}, the reduced circular reveal radius applied when standing on a {@link CellType#FOG_ZONE} tile. Changing this constant without updating this test is a deliberate signal that the fog-zone visibility penalty has been rebalanced.
     */
    @Test
    @DisplayName("FOG_ZONE_RADIUS constant is 5")
    void fogZoneRadiusConstant() {
        assertEquals(5, FogOfWar.FOG_ZONE_RADIUS);
    }



}
