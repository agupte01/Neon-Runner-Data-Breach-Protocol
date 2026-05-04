package board;


import enums.CellType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tiles.DoorNeedingKey;


import java.util.HashSet;
import java.util.Set;


import static org.junit.jupiter.api.Assertions.*;


/**
 * Unit tests for the {@link Board} public API.
 *
 * <p>All tests use a 10×10 {@link TestBoard} so they are fast, deterministic,
 * and independent of the production level layout. Tests that need
 * {@link CellType#DATA_FRAGMENT} counting call
 * {@code TestBoard.setTestCell(...)} followed by {@code countFragments()},
 * the protected helper added for testability.
 *
 * <p>Covered surface area: {@code inBounds}, {@code isWalkable} (both
 * overloads), {@code getCell}, {@code openDoor}, {@code destroyCell},
 * {@code placeRewardAt}, fragment-tracking ({@code onFragmentCollected},
 * {@code allFragmentsCollected}, {@code getTotalFragments},
 * {@code getCollectedFragments}), {@code getTeleportDest},
 * {@code getRows}/{@code getCols}, and {@code reset()}.
 */
@DisplayName("Board")
class BoardTest {


    /** The board under test; recreated before every test by {@link #setUp()}. */
    private TestBoard board;


    /**
     * Creates a fresh 10×10 {@link TestBoard} before each test, ensuring that
     * no state leaks between tests.
     */
    @BeforeEach
    void setUp() {
        board = new TestBoard(10, 10);
    }


    /**
     * Verifies that {@link Board#getRows()} returns the row count that was
     * passed to the constructor. If this fails the board has the wrong height,
     * which would corrupt all coordinate arithmetic.
     */
    @Test
    @DisplayName("getRows() returns the row count passed to the constructor")
    void getRowsCorrect() {
        assertEquals(10, board.getRows());
    }


    /**
     * Verifies that {@link Board#inBounds(int, int)} returns {@code true} for a
     * coordinate well inside the grid. The most common case in production code.
     */
    @Test
    @DisplayName("inBounds returns true for interior cell")
    void inBoundsInterior() {
        assertTrue(board.inBounds(5, 5));
    }


    /**
     * Verifies that {@link Board#inBounds(int, int)} accepts the top-left corner
     * {@code (0, 0)}, which is the minimum valid coordinate.
     */
    @Test
    @DisplayName("inBounds returns true for top-left corner (0,0)")
    void inBoundsTopLeft() {
        assertTrue(board.inBounds(0, 0));
    }


    /**
     * Verifies that {@link Board#inBounds(int, int)} rejects a negative row.
     * Without this guard, array access would throw
     * {@link ArrayIndexOutOfBoundsException} at runtime.
     */
    @Test
    @DisplayName("inBounds returns false for negative row")
    void inBoundsNegativeRow() {
        assertFalse(board.inBounds(-1, 5));
    }


    /**
     * Verifies that {@link Board#inBounds(int, int)} rejects a row equal to
     * the grid height. The valid range is {@code 0} to {@code rows - 1}
     * inclusive, so {@code rows} itself is out of bounds.
     */
    @Test
    @DisplayName("inBounds returns false for row >= rows")
    void inBoundsRowTooLarge() {
        assertFalse(board.inBounds(10, 5));
    }


    /**
     * Verifies that {@link Board#isWalkable(int, int)} returns {@code true} for
     * an interior {@link CellType#EMPTY} cell. This is the standard movement
     * case; failure would block all enemy pathfinding on open floor.
     */
    @Test
    @DisplayName("isWalkable returns true for EMPTY cell")
    void isWalkableEmpty() {
        assertTrue(board.isWalkable(5, 5));
    }


    /**
     * Verifies that {@link Board#isWalkable(int, int)} returns {@code false} for
     * a {@link CellType#BARRIER} cell. Barriers are impassable terrain;
     * failure would let entities walk through them.
     */
    @Test
    @DisplayName("isWalkable returns false for BARRIER cell")
    void isWalkableBarrier() {
        board.setTestCell(5, 5, CellType.BARRIER);
        assertFalse(board.isWalkable(5, 5));
    }


    /**
     * Verifies that {@link Board#isWalkable(int, int, Set)} returns {@code false}
     * when the target tile is a red {@link DoorNeedingKey} and the keycard set
     * is empty. A player without any key must be blocked.
     */
    @Test
    @DisplayName("isWalkable(keycards) returns false for locked door without the key")
    void isWalkableLockedDoorNoKey() {
        board.setTestTile(5, 5, DoorNeedingKey.red());
        assertFalse(board.isWalkable(5, 5, Set.of()));
    }


    /**
     * Verifies that {@link Board#isWalkable(int, int, Set)} returns {@code true}
     * when the player holds the matching keycard colour. A red door must be
     * passable when {@link CellType#KEYCARD_RED} is in the inventory.
     */
    @Test
    @DisplayName("isWalkable(keycards) returns true for locked door with correct key")
    void isWalkableLockedDoorCorrectKey() {
        board.setTestTile(5, 5, DoorNeedingKey.red());
        Set<CellType> keys = new HashSet<>();
        keys.add(CellType.KEYCARD_RED);
        assertTrue(board.isWalkable(5, 5, keys));
    }


    /**
     * Verifies that {@link Board#getCell(int, int)} returns the tile that was
     * explicitly placed at a coordinate. The returned type must match exactly;
     * failure indicates the grid is storing or retrieving the wrong tile.
     */
    @Test
    @DisplayName("getCell returns the tile placed at that coordinate")
    void getCellReturnsCorrectTile() {
        board.setTestCell(5, 5, CellType.DATA_FRAGMENT);
        assertEquals(CellType.DATA_FRAGMENT, board.getCell(5, 5).getCellType());
    }


    /**
     * Verifies that {@link Board#openDoor(int, int)} replaces a door tile with
     * {@link CellType#EMPTY}. If the type is wrong the door-opening animation
     * and subsequent walkability checks will behave incorrectly.
     */
    @Test
    @DisplayName("openDoor converts DOOR_RED to EMPTY")
    void openDoorConvertsToEmpty() {
        board.setTestCell(5, 5, CellType.DOOR_RED);
        board.openDoor(5, 5);
        assertEquals(CellType.EMPTY, board.getCell(5, 5).getCellType());
    }


    /**
     * Verifies that {@link Board#destroyCell(int, int)} replaces a
     * {@link CellType#DESTRUCTIBLE} tile with {@link CellType#EMPTY}. This is
     * the expected result of an EMP shot hitting a destructible wall.
     */
    @Test
    @DisplayName("destroyCell converts DESTRUCTIBLE to EMPTY")
    void destroyCellConvertsToEmpty() {
        board.setTestCell(5, 5, CellType.DESTRUCTIBLE);
        board.destroyCell(5, 5);
        assertEquals(CellType.EMPTY, board.getCell(5, 5).getCellType());
    }


    /**
     * Verifies that {@link Board#destroyCell(int, int)} leaves non-destructible
     * tiles unchanged. A regular {@link CellType#WALL} must not be erased by an
     * EMP; only {@link CellType#DESTRUCTIBLE} tiles are affected.
     */
    @Test
    @DisplayName("destroyCell on non-DESTRUCTIBLE tile does nothing")
    void destroyCellIgnoresNonDestructible() {
        board.setTestCell(5, 5, CellType.WALL);
        board.destroyCell(5, 5);
        assertEquals(CellType.WALL, board.getCell(5, 5).getCellType());
    }


    /**
     * Verifies that {@link Board#destroyCell(int, int)} does not throw when
     * called with an out-of-bounds coordinate. The method must silently ignore
     * invalid positions rather than crashing.
     */
    @Test
    @DisplayName("destroyCell on out-of-bounds does not throw")
    void destroyCellOutOfBoundsNoThrow() {
        assertDoesNotThrow(() -> board.destroyCell(-1, 5));
    }


    /**
     * Verifies that {@link Board#placeRewardAt(int, int, CellType)} places the
     * specified tile on a currently {@link CellType#EMPTY} cell. This is the
     * normal enemy-kill loot-drop path.
     */
    @Test
    @DisplayName("placeRewardAt places the reward on an EMPTY cell")
    void placeRewardAtEmpty() {
        board.placeRewardAt(5, 5, CellType.MEDKIT);
        assertEquals(CellType.MEDKIT, board.getCell(5, 5).getCellType());
    }


    /**
     * Verifies that {@link Board#placeRewardAt(int, int, CellType)} does not
     * overwrite a cell that already contains a non-empty tile. An
     * {@link CellType#ENCRYPTION_KEY} placed before the reward call must
     * survive unchanged.
     */
    @Test
    @DisplayName("placeRewardAt does not overwrite a non-EMPTY cell")
    void placeRewardAtNonEmpty() {
        board.setTestCell(5, 5, CellType.ENCRYPTION_KEY);
        board.placeRewardAt(5, 5, CellType.MEDKIT);
        assertEquals(CellType.ENCRYPTION_KEY, board.getCell(5, 5).getCellType());
    }


    /**
     * Verifies that {@link Board#placeRewardAt(int, int, CellType)} assigns the
     * correct default point value ({@code 20}) when the reward type is
     * {@link CellType#DATA_FRAGMENT}. If the value is wrong the player will
     * gain the wrong score on collection.
     */
    @Test
    @DisplayName("placeRewardAt assigns correct default value to DATA_FRAGMENT")
    void placeRewardDataFragmentValue() {
        board.placeRewardAt(5, 5, CellType.DATA_FRAGMENT);
        assertEquals(20, board.getCell(5, 5).getValue());
    }


    /**
     * Verifies that {@code countFragments()} correctly tallies
     * {@link CellType#DATA_FRAGMENT} tiles placed via
     * {@link TestBoard#setTestCell(int, int, CellType)}. After placing two
     * fragments and calling {@code countFragments()}, {@link Board#getTotalFragments()}
     * must return {@code 2}.
     */
    @Test
    @DisplayName("countFragments() correctly counts placed DATA_FRAGMENT tiles")
    void countFragmentsCountsCorrectly() {
        board.setTestCell(3, 3, CellType.DATA_FRAGMENT);
        board.setTestCell(4, 4, CellType.DATA_FRAGMENT);
        board.countFragments();
        assertEquals(2, board.getTotalFragments());
    }


    /**
     * Verifies that {@link Board#allFragmentsCollected()} returns {@code true}
     * when {@code totalFragments} is {@code 0}. The condition
     * {@code collectedFragments >= totalFragments} evaluates to {@code 0 >= 0},
     * so a level with no fragments is considered complete from the start.
     */
    @Test
    @DisplayName("allFragmentsCollected returns true when no fragments on map")
    void allFragmentsCollectedTrueWhenNone() {
        assertTrue(board.allFragmentsCollected());
    }


    /**
     * Verifies that {@link Board#allFragmentsCollected()} returns {@code true}
     * once every fragment on the map has been collected. With
     * {@code totalFragments = 1} and one call to {@link Board#onFragmentCollected()},
     * the win condition must be satisfied.
     */
    @Test
    @DisplayName("allFragmentsCollected returns true once all fragments collected")
    void allFragmentsCollectedTrueWhenAll() {
        board.setTestCell(3, 3, CellType.DATA_FRAGMENT);
        board.countFragments();
        board.onFragmentCollected();
        assertTrue(board.allFragmentsCollected());
    }


    /**
     * Verifies that {@link Board#getTeleportDest(int, int)} returns the correct
     * destination row and column for a linked endpoint. After calling
     * {@link Board#linkTeleport(int, int, int, int)} with endpoints
     * {@code (2, 2)} and {@code (7, 7)}, querying {@code (2, 2)} must return
     * {@code {7, 7}}.
     */
    @Test
    @DisplayName("getTeleportDest returns the correct destination for a linked cell")
    void teleportDestReturnsLinkedDestination() {
        board.setTestCell(2, 2, CellType.TELEPORT_A);
        board.setTestCell(7, 7, CellType.TELEPORT_A);
        board.linkTeleport(2, 2, 7, 7);


        int[] dest = board.getTeleportDest(2, 2);
        assertNotNull(dest);
        assertEquals(7, dest[0]);
        assertEquals(7, dest[1]);
    }


    /**
     * Verifies that {@link Board#linkTeleport(int, int, int, int)} registers
     * both directions of the link. After linking {@code (2, 2)} to {@code (7, 7)},
     * querying {@code (7, 7)} must also return {@code {2, 2}}. A one-directional
     * link would trap the player at the destination.
     */
    @Test
    @DisplayName("teleport link is bidirectional — destination also maps back to source")
    void teleportLinkIsBidirectional() {
        board.linkTeleport(2, 2, 7, 7);


        int[] backLink = board.getTeleportDest(7, 7);
        assertNotNull(backLink);
        assertEquals(2, backLink[0]);
        assertEquals(2, backLink[1]);
    }


    /**
     * Verifies that {@link Board#reset()} triggers a full rebuild of the grid
     * so that cells modified during a run return to their initial state.
     * After setting {@code (5, 5)} to {@link CellType#WALL} and then resetting,
     * {@link TestBoard}'s {@code buildMap()} reruns and restores the cell to
     * {@link CellType#EMPTY}.
     */
    @Test
    @DisplayName("reset() rebuilds the grid so modified cells return to initial state")
    void resetRebuildsGrid() {
        board.setTestCell(5, 5, CellType.WALL);
        board.reset();
        assertEquals(CellType.EMPTY, board.getCell(5, 5).getCellType());
    }


    /**
     * Verifies that {@link Board#reset()} sets {@code collectedFragments} back
     * to {@code 0}. Any fragments collected during a run must not carry over
     * into the next run; failure would cause {@link Board#allFragmentsCollected()}
     * to report the win condition as already met at the start of a new run.
     */
    @Test
    @DisplayName("reset() resets collectedFragments to 0")
    void resetClearsCollectedFragments() {
        board.onFragmentCollected();
        board.reset();
        assertEquals(0, board.getCollectedFragments());
    }
}
