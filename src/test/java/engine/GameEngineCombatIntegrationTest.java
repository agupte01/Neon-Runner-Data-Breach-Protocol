package engine;


import characters.PhantomDrone;
import characters.SentinelAI;
import characters.TrackerSwarm;
import enums.CellType;
import enums.Direction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;


import java.awt.event.KeyEvent;


import static org.junit.jupiter.api.Assertions.*;


@DisplayName("GameEngine ↔ CombatSystem integration")
class GameEngineCombatIntegrationTest {


    private GameEngine engine;


    /** Key code for firing an EMP shot. */
    private static final int EMP   = KeyEvent.VK_SPACE;


    /** Key code for moving / facing right. */
    private static final int RIGHT = KeyEvent.VK_RIGHT;


    /** Key code for moving / facing down (default facing direction after reset). */
    private static final int DOWN  = KeyEvent.VK_DOWN;


    /** Key code for moving / facing left. */
    private static final int LEFT  = KeyEvent.VK_LEFT;


    @BeforeEach
    void setUp() {
        engine = new GameEngine();
        engine.getSentinels().clear();
        engine.getDrones().clear();
        engine.getSwarms().clear();
    }


    //player resets and faces down
    private void placePlayerAt(int r, int c) {
        engine.getPlayer().reset(r, c);
    }

    //player can face right
    private void placePlayerFacingRight(int r, int c) {
    engine.getPlayer().reset(r, c - 1);
    engine.getPlayer().move(Direction.RIGHT, engine.getBoard());
    }

    //emp can shoot and kill sentinel after 3 hits

    @Test
    @DisplayName("EMP shot kills a SentinelAI (3 HP) after 3 hits and removes it from list")
    void empShotKillsAndRemovesSentinel() {
        placePlayerAt(1, 1);
        SentinelAI s = new SentinelAI(99, 2, 1);
        engine.getSentinels().add(s);


        engine.handleInput(EMP); // hit 1
        engine.handleInput(EMP); // hit 2
        engine.handleInput(EMP); // hit 3 → lethal
        assertTrue(engine.getSentinels().isEmpty(), "dead sentinel must be removed");
    }

    //emp kills trackerswarm in 1 hit

    @Test
    @DisplayName("EMP kills TrackerSwarm child (1 HP) in one hit")
    void empKillsSwarmInOneHit() {
        placePlayerAt(1, 1);
        TrackerSwarm sw = new TrackerSwarm(99, 2, 1, true);
        engine.getSwarms().add(sw);


        engine.handleInput(EMP);
        assertTrue(engine.getSwarms().isEmpty(), "1-HP swarm must be killed and removed in one hit");
    }

    //killing phantomdrone adds 35 score

    @Test
    @DisplayName("killing a PhantomDrone (35 pts) adds score to player")
    void killDroneAddsScore() {
        placePlayerAt(1, 1);
        int[][] route = {{2, 1}, {2, 2}};
        engine.getDrones().add(new PhantomDrone(99, route));
        int scoreBefore = engine.getPlayer().getScore();


        engine.handleInput(EMP); // hit 1 — stuns, score unchanged
        engine.handleInput(EMP); // hit 2 — kills, score awarded


        assertTrue(engine.getPlayer().getScore() > scoreBefore,
            "killing a drone should award score");
    }

    //emp ray stops at wall

    @Test
    @DisplayName("EMP ray stops at a wall — enemy behind the wall is not hit")
    void empRayBlockedByWall() {
        placePlayerAt(6, 3);
        engine.getPlayer().move(Direction.RIGHT, engine.getBoard()); // sets facing RIGHT; move is blocked by wall at (6,4)
        SentinelAI s = new SentinelAI(99, 6, 6);
        engine.getSentinels().add(s);


        engine.handleInput(EMP); // ray travels RIGHT from (6,3), hits wall at (6,4) and stops
        assertFalse(s.isStunned(), "sentinel behind wall should not be hit");
    }

    //successive kills within time window increase combo multiplier

    @Test
    @DisplayName("two rapid kills (within combo window) raise combo count above 1")
    void rapidKillsIncreaseComboCount() {
        placePlayerAt(1, 1);
        engine.getSwarms().add(new TrackerSwarm(97, 2, 1, true));
        engine.handleInput(EMP); // kill #1


        engine.getSwarms().add(new TrackerSwarm(98, 2, 1, true));
        engine.handleInput(EMP); // kill #2 — within the combo window
        assertTrue(engine.getCombat().getComboCount() >= 2,
            "two rapid kills should push combo count to at least 2");
    }

    //enemy occupying same cell as player triggers enemycontact lose

    @Test
    @DisplayName("enemy occupying same cell as player triggers ENEMY_CONTACT LOSE")
    void enemyContactTriggersLose() {
        placePlayerAt(1, 1);
        engine.getSwarms().add(new TrackerSwarm(99, 1, 1)); // same cell as player
        engine.handleInput(LEFT); // advances one tick, which detects the contact
        assertEquals(GameEngine.State.LOSE, engine.getState());
        assertEquals(GameEngine.LoseCause.ENEMY_CONTACT, engine.getLoseCause());
    }

    //ghost protocol prevents enemy contact death
    
    @Test
    @DisplayName("ghost protocol prevents enemy-contact death")
    void ghostProtocolPreventsContactDeath() {
        placePlayerAt(1, 1);
        engine.getPlayer().activateGhost(); // 15-tick invulnerability window
        engine.getSwarms().add(new TrackerSwarm(99, 1, 1));
        engine.handleInput(LEFT);
        assertEquals(GameEngine.State.RUNNING, engine.getState());
        assertTrue(engine.getPlayer().isAlive());
    }

    //combat system resets kills and combo and engine restart

    @Test
    @DisplayName("combat system resets kills and combo on engine.restart()")
    void combatResetOnRestart() {
        placePlayerAt(1, 1);
        engine.getSwarms().add(new TrackerSwarm(99, 2, 1));
        engine.handleInput(EMP); // 1 kill recorded


        engine.restart();
        assertEquals(0, engine.getCombat().getTotalKills());
        assertEquals(0, engine.getCombat().getComboCount());
    }
    
}


