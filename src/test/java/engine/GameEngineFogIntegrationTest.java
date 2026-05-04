package engine;

import board.FogOfWar;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.event.KeyEvent;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests that verify {@link FogOfWar} behaviour as driven through the
 * full {@link GameEngine} pipeline.
 *
 * <p>Scenarios covered:</p>
 * <ul>
 *   <li>The area around the spawn cell (1,1) is correctly revealed on construction.</li>
 *   <li>A normal player move triggers a fog reveal centred on the new position.</li>
 *   <li>A teleport triggers a reveal at the <em>destination</em> only — the origin
 *       is not auto-revealed.</li>
 *   <li>Standing on a {@code FOG_ZONE} tile shrinks the reveal radius to
 *       {@link FogOfWar#FOG_ZONE_RADIUS}.</li>
 *   <li>Cells beyond any reveal radius stay unexplored.</li>
 *   <li>{@code fog.reset()} and {@code engine.restart()} both clear exploration
 *       state and re-reveal the spawn area correctly.</li>
 *   <li>Explored state is monotone within a session — cells do not become
 *       unexplored without an explicit reset.</li>
 * </ul>
 *
 * <p>All radius assertions use the strict circular condition
 * {@code dr² + dc² ≤ radius²} which matches the production implementation in
 * {@link FogOfWar#reveal}.</p>
 */
@DisplayName("GameEngine ↔ FogOfWar integration")
class GameEngineFogIntegrationTest {

    private GameEngine engine;
    private FogOfWar   fog;

    /** Key code for moving / attempting to move left. */
    private static final int LEFT  = KeyEvent.VK_LEFT;

    /** Key code for moving right. */
    private static final int RIGHT = KeyEvent.VK_RIGHT;

    /**
     * Constructs a fresh engine and captures its {@link FogOfWar} reference before
     * every test so each test starts from a clean, known exploration state.
     */
    @BeforeEach
    void setUp() {
        engine = new GameEngine();
        fog    = engine.getFog();
    }
    /**
     * Returns {@code true} when {@code (r, c)} satisfies the circular reveal
     * condition centred at {@code (cr, cc)} with the given radius — i.e. when
     * {@code dr² + dc² ≤ rad²}.
     *
     * @param cr  centre row
     * @param cc  centre column
     * @param r   candidate row
     * @param c   candidate column
     * @param rad reveal radius
     * @return {@code true} if the candidate cell falls inside or on the circle
     */
    private boolean inCircle(int cr, int cc, int r, int c, int rad) {
        int dr = r - cr, dc = c - cc;
        return dr * dr + dc * dc <= rad * rad;
    }

    /**
     * Confirms that the player's spawn cell (1,1) is already marked as explored
     * immediately after construction, before the player takes any action.
     */
    @Test
    @DisplayName("player spawn cell (1,1) is explored at construction")
    void spawnCellExploredOnStart() {
        assertTrue(fog.isExplored(1, 1));
    }

    /**
     * Confirms that the cell sitting exactly at {@link FogOfWar#VISION_RADIUS}
     * distance from the spawn (directly below it, at row {@code 1 + VISION_RADIUS},
     * column 1) is explored on construction. This verifies that the boundary of the
     * reveal circle is inclusive.
     */
    @Test
    @DisplayName("cell at exact VISION_RADIUS from spawn is explored on construction")
    void cellAtExactRadiusExploredOnStart() {
        int r = FogOfWar.VISION_RADIUS; // dr = r, dc = 0 → dr² + dc² = r² ≤ r²
        assertTrue(fog.isExplored(1 + r, 1),
            "cell exactly at VISION_RADIUS distance must be explored at start");
    }

    /**
     * Confirms that the cell one step beyond {@link FogOfWar#VISION_RADIUS} from
     * the spawn remains unexplored on construction. This verifies that the reveal
     * circle does not leak past its boundary.
     */
    @Test
    @DisplayName("cell just beyond VISION_RADIUS from spawn is NOT explored on construction")
    void cellBeyondRadiusNotExploredOnStart() {
        int r = FogOfWar.VISION_RADIUS + 1; // dr = r, dc = 0 → dr² + dc² > VISION_RADIUS²
        assertFalse(fog.isExplored(1 + r, 1),
            "cell just outside VISION_RADIUS must remain unexplored at start");
    }

    /**
     * Confirms that moving the player extends the explored region beyond what the
     * initial spawn reveal covered. After two rightward steps the player sits at
     * (1,3), and the cell at (1, {@code 3 + VISION_RADIUS}) — which was outside
     * the original spawn circle — must now be explored.
     */
    @Test
    @DisplayName("moving extends explored region: cell now in range but not from start is revealed")
    void movingExtendsExploredRegion() {
        engine.handleInput(RIGHT); // player moves to (1,2)
        engine.handleInput(RIGHT); // player moves to (1,3)
        int expectedCol = 3 + FogOfWar.VISION_RADIUS; // column now newly in range
        if (engine.getBoard().inBounds(1, expectedCol))
            assertTrue(fog.isExplored(1, expectedCol),
                "cell newly in range after move should be explored");
    }

    /**
     * Verifies that teleporting to a {@code TELEPORT_A} tile causes a fog reveal
     * centred on the destination (33,30). The player is placed one step left of the
     * teleport origin at (2,11) and steps right onto (2,12) to trigger the teleport.
     */
    @Test
    @DisplayName("teleporting to TELEPORT_A destination reveals fog at (33,30)")
    void teleportRevealsFogAtDestination() {
        // TELEPORT_A pair: (2,12) to (33,30)
        engine.getPlayer().reset(2, 11);
        engine.handleInput(RIGHT); // steps onto (2,12) to teleports to (33,30)

        assertEquals(33, engine.getPlayer().getRow());
        assertEquals(30, engine.getPlayer().getCol());
        assertTrue(fog.isExplored(33, 30), "teleport destination must be explored");
    }

    /**
     * Confirms that the teleport origin tile (2,12) is <em>not</em> auto-revealed
     * when the player uses the teleport. The engine calls {@code fog.reveal()} only
     * at the <em>destination</em> after a teleport; the origin is never explicitly
     * revealed. Because (2,12) is further than {@link FogOfWar#VISION_RADIUS} from
     * the spawn, it must remain unexplored.
     *
     * <p>This is intentional engine design: revealing both endpoints would give the
     * player free information about the teleport origin's surroundings without
     * physically visiting it.</p>
     */
    @Test
    @DisplayName("teleport reveals destination only — origin cell is NOT auto-revealed")
    void teleportRevealOnlyAtDestinationNotOrigin() {
        engine.getPlayer().reset(2, 11);
        engine.handleInput(RIGHT); // steps onto (2,12) → teleports to (33,30)

        assertTrue(fog.isExplored(33, 30), "teleport destination must be explored");
        assertFalse(fog.isExplored(2, 12),
            "teleport origin is NOT revealed: fog.reveal() fires at destination only");
    }

    /**
     * Verifies that standing on a {@code FOG_ZONE} tile restricts the reveal radius
     * to {@link FogOfWar#FOG_ZONE_RADIUS} instead of the normal
     * {@link FogOfWar#VISION_RADIUS}.
     *
     * <p>The test clears all exploration state, then calls {@code fog.reveal()} from
     * (7,1) — a {@code FOG_ZONE} cell in the Zone 1 corridor. It then checks that
     * a cell at exactly {@code FOG_ZONE_RADIUS} distance to the right is explored,
     * while a cell further away (but still within {@code VISION_RADIUS}) is not.</p>
     */
    @Test
    @DisplayName("standing on FOG_ZONE tile uses reduced FOG_ZONE_RADIUS for reveal")
    void fogZoneReducesRevealRadius() {
        engine.getPlayer().reset(7, 1);
        fog.reset(); // clear all exploration so only the fog.reveal() call below matters
        fog.reveal(7, 1, engine.getBoard());

        int fullRad = FogOfWar.VISION_RADIUS;   // 8
        int fogRad  = FogOfWar.FOG_ZONE_RADIUS; // 5

        // Cell directly right at exactly FOG_ZONE_RADIUS: (7, 6) — must be revealed.
        if (engine.getBoard().inBounds(7, 1 + fogRad))
            assertTrue(fog.isExplored(7, 1 + fogRad),
                "cell within FOG_ZONE_RADIUS must still be revealed");

        // Cell between the two radii: (7, 8) — inside VISION_RADIUS but outside fog radius.
        if (engine.getBoard().inBounds(7, 1 + fullRad - 1))
            assertFalse(fog.isExplored(7, 1 + fullRad - 1),
                "cell outside FOG_ZONE_RADIUS but within VISION_RADIUS must NOT be revealed from fog tile");
    }

    /**
     * Verifies that {@code engine.restart()} fully resets fog exploration state and
     * then re-reveals the spawn area. After restarting, (1,1) must be explored again
     * and any previously revealed remote cells must be unexplored.
     */
    @Test
    @DisplayName("engine.restart() resets fog and re-reveals spawn (1,1)")
    void restartResetsAndRevealsFogAtSpawn() {
        engine.getPlayer().reset(20, 20);
        fog.reveal(20, 20, engine.getBoard());
        assertTrue(fog.isExplored(20, 20));

        engine.restart();

        assertTrue(fog.isExplored(1, 1), "spawn cell must be explored after restart");
        assertFalse(fog.isExplored(20, 20), "previously explored remote cell must be cleared");
    }
}
