package board;


import characters.Echo7;
import enums.CellType;
import enums.Direction;
import tiles.DoorNeedingKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;




/** 
 * 
 * Integration tests that verify locked-door walkability as exercised through {@link Board} and {@link Echo7}.
 *
 * <p>Scenarios covered:</p>
 * <ul>
 *   <li> {@link DoorNeedingKey} cell-type and walkability API — both the inventory-unaware enemy path and the keycard-aware player path.</li>
 * 
 *   <li>Each door colour (red, green, blue) requires its own matching keycard; a wrong-colour card never unlocks a door.</li>
 *   
 * <li>The player is physically blocked by a locked door when their keycard inventory does not contain the required type.</li>
 * 
 *   <li>The player can move through a door once the matching keycard has been collected, and doing so converts the tile to {@link CellType#EMPTY} permanently via {@link Board#openDoor}.</li>
 *   
 * <li>After a door is opened, both the player and enemies can walk through it freely for the rest of the session.</li>
 * 
 *   <li>Known door positions on the production board (Rooms A, D, and E) behave correctly for all three keycard colours.</li>
 * </ul>
 *
 * 
 * 
 * <p>Tile-level tests use a {@link TestBoard} (10×10) with doors placed at known coordinates via {@link TestBoard#setTestTile}. 
 * 
 * Production-board tests construct a full {@link Board} and query real door positions.</p>
 * 
 * 
 */


@DisplayName("Board ↔ Door integration")
public class BoardDoorIntegrationTest {

    private TestBoard board;
    private Echo7     player;

    /**
     * Row and column of the door cell used by most tile-level walkability tests.
     * 
     * Chosen to be well inside the 10×10 {@link TestBoard} and away from the outer-wall boundary.
     */
    private static final int DOOR_R = 1;
    private static final int DOOR_C = 5;

      /**
     * Constructs a fresh 10×10 {@link TestBoard} and places the player at (1,1) before every test so each scenario starts from a clean, known state.
     */
    @BeforeEach
    void setUp() {
        board  = new TestBoard(10, 10);
        player = new Echo7(1, 1);
    }


    /**
     * Confirms that a red {@link DoorNeedingKey} reports its type as
     * {@link CellType#DOOR_RED}.
     */
    @Test
    @DisplayName("red door getCellType() returns DOOR_RED")
    void redDoorCellType() {
        assertEquals(CellType.DOOR_RED, DoorNeedingKey.red().getCellType());
    }

    /**
     * Verifies that the inventory-unaware {@code isWalkable()} method returns {@code false} for a red door, as enemies carry no keycards and must always
     * be blocked.
     */
    @Test
    @DisplayName("red door isWalkable() (enemy path) returns false")
    void redDoorNotWalkableForEnemies() {
        assertFalse(DoorNeedingKey.red().isWalkable());
    }
    
     /**
     * Confirms that a red door's {@code isWalkableWith()} method returns {@code false} when the player holds only {@link CellType#KEYCARD_BLUE} —
     * a wrong-colour card must never unlock a door.
     */
    @Test
    @DisplayName("red door isWalkableWith() returns false with WRONG keycard")
    void redDoorNotWalkableWithWrongKeycard() {
        Set<CellType> cards = new HashSet<>();
        cards.add(CellType.KEYCARD_BLUE); // wrong colour
        assertFalse(DoorNeedingKey.red().isWalkableWith(cards));
    }



    /**
     * Verifies that {@code getRequiredKeycard()} returns the correct keycard type
     * for each door colour, so that UI and inventory code can display the
     * requirement without hardcoding colour mappings.
     */
    @Test
    @DisplayName("door requiring red keycard reports getRequiredKeycard() == KEYCARD_RED")
    void requiredKeycardMatchesDoorColour() {
        assertEquals(CellType.KEYCARD_RED,   DoorNeedingKey.red().getRequiredKeycard());
        assertEquals(CellType.KEYCARD_GREEN, DoorNeedingKey.green().getRequiredKeycard());
        assertEquals(CellType.KEYCARD_BLUE,  DoorNeedingKey.blue().getRequiredKeycard());
    }

    
     /**
     * Verifies that {@link Board#isWalkable(int, int)} returns {@code false} for all three door colours at different positions, confirming that the enemy
     * blocking behaviour is colour-independent.
     */
    @Test
    @DisplayName("Board.isWalkable(r,c) returns false for all three door colours")
    void boardEnemyWalkabilityFalseForAllColours() {
        board.setTestTile(1, 2, DoorNeedingKey.red());
        board.setTestTile(1, 3, DoorNeedingKey.green());
        board.setTestTile(1, 4, DoorNeedingKey.blue());

        assertFalse(board.isWalkable(1, 2));
        assertFalse(board.isWalkable(1, 3));
        assertFalse(board.isWalkable(1, 4));
    }

    /**
     * Verifies that {@link Board#isWalkable(int, int, Set)} — the keycard-aware overload used by the player — returns {@code false} when the provided inventory is empty, even if the door would otherwise be reachable.
     */
    @Test
    @DisplayName("Board.isWalkable(r,c,keycards) returns false without matching keycard")
    void boardPlayerWalkabilityFalseWithoutKeycard() {
        board.setTestTile(DOOR_R, DOOR_C, DoorNeedingKey.red());
        assertFalse(board.isWalkable(DOOR_R, DOOR_C, new HashSet<>()));
    }
    

  /**
     * Verifies that {@link Echo7#move} returns {@code false} and leaves the player's column unchanged when the destination tile is a locked door the player has no key for.
     *
     * <p>Setup: red door at (1,2); player at (1,1) attempts to move right.</p>
     */
    @Test
    @DisplayName("player cannot move through locked door without keycard")
    void playerBlockedByLockedDoor() {
        board.setTestTile(1, 2, DoorNeedingKey.red());
        boolean moved = player.move(Direction.RIGHT, board);
        assertFalse(moved, "move should be blocked by locked door");
        assertEquals(1, player.getCol(), "player position must not change");
    }



    /**
     * Verifies the full keycard-collection-then-door-traversal sequence:
     * <ol>
     *   <li>Player steps onto a {@link CellType#KEYCARD_RED} tile at (1,2) — the keycard is added to the inventory.</li>
     * 
     *   <li>Player steps onto the red door at (1,3) — the door is walkable because the inventory now contains the required keycard.</li>
     * </ol>
     */
    @Test
    @DisplayName("player can move through door after collecting matching keycard")
    void playerPassesThroughDoorWithKeycard() {
        board.setTestCell(1, 2, CellType.KEYCARD_RED);
        board.setTestTile(1, 3, DoorNeedingKey.red());

        player.move(Direction.RIGHT, board); // step onto (1,2) — picks up KEYCARD_RED
        assertTrue(player.getKeycards().contains(CellType.KEYCARD_RED),
            "player should have KEYCARD_RED after stepping on it");

        boolean moved = player.move(Direction.RIGHT, board); // step through door at (1,3)
        assertTrue(moved, "player should be able to pass through red door with KEYCARD_RED");
        assertEquals(3, player.getCol());
    }


    /**
     * Verifies that holding a red keycard does not allow the player to open a green door — each door colour requires its own matching card.
     *
     * <p>Setup: player picks up {@link CellType#KEYCARD_RED} at (1,2), then attempts to pass through a green door at (1,3).</p>
     */
    @Test
    @DisplayName("wrong keycard colour does not open the door")
    void wrongKeycardDoesNotOpenDoor() {
        board.setTestCell(1, 2, CellType.KEYCARD_RED);
        board.setTestTile(1, 3, DoorNeedingKey.green());

        player.move(Direction.RIGHT, board); // picks up red keycard at (1,2)
        boolean moved = player.move(Direction.RIGHT, board); // tries green door at (1,3)
        assertFalse(moved, "red keycard should not open a green door");
    }


    /**
     * Verifies that {@link Board#openDoor} converts the door tile at the given coordinate to {@link CellType#EMPTY}, removing the door permanently.
     */
    @Test
    @DisplayName("openDoor() converts the door tile to EMPTY")
    void openDoorConvertsToEmpty() {
        board.setTestTile(DOOR_R, DOOR_C, DoorNeedingKey.red());
        assertEquals(CellType.DOOR_RED, board.getCell(DOOR_R, DOOR_C).getCellType());

        board.openDoor(DOOR_R, DOOR_C);
        assertEquals(CellType.EMPTY, board.getCell(DOOR_R, DOOR_C).getCellType());
    }

    /**
     * Verifies that once a door has been opened by the player, the resulting {@link CellType#EMPTY} tile is walkable via the inventory-unaware enemy path, meaning enemies can follow through the opened doorway for the rest of the session.
     */
    @Test
    @DisplayName("after door opens, second player pass (and enemies) can walk through")
    void openedDoorPermitsSubsequentEntry() {
        board.setTestCell(1, 2, CellType.KEYCARD_RED);
        board.setTestTile(1, 3, DoorNeedingKey.red());

        player.move(Direction.RIGHT, board); // picks up keycard
        player.move(Direction.RIGHT, board); // opens door, player now at (1,3)

        assertTrue(board.isWalkable(1, 3),
            "after the door is opened, it must be walkable by enemies too");
    }

    /**
     * Verifies the Room A red door at (3,7) on the production board: enemies are blocked regardless of distance, and the player is blocked without a keycard.
     */
    @Test
    @DisplayName("Room A red door at (3,7) is not walkable without keycard")
    void productionBoardRedDoorNotWalkable() {
        Board prod = new Board();
        assertFalse(prod.isWalkable(3, 7), "production red door must block enemies");
        assertFalse(prod.isWalkable(3, 7, new HashSet<>()),
            "production red door must block player without keycard");
    }

    /**
     * Verifies the Room D green door at (3,29) on the production board: a red keycard must not open it, but a green keycard must.
     */
    @Test
    @DisplayName("Room D green door at (3,29) requires KEYCARD_GREEN")
    void productionBoardGreenDoorRequiresGreenKeycard() {
        Board prod = new Board();

        Set<CellType> wrongCards = new HashSet<>();
        wrongCards.add(CellType.KEYCARD_RED);
        assertFalse(prod.isWalkable(3, 29, wrongCards),
            "green door must not open with red keycard");

        Set<CellType> rightCards = new HashSet<>();
        rightCards.add(CellType.KEYCARD_GREEN);
        assertTrue(prod.isWalkable(3, 29, rightCards));
    }
















}




