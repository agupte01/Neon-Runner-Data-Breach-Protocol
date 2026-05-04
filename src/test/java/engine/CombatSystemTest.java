package engine;
  
import board.FogOfWar;
import board.TestBoard;
import characters.Echo7;
import characters.StubEnemy;
import enums.CellType;
import enums.Direction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
    
import java.util.ArrayList;
import java.util.List;
    
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CombatSystem")
class CombatSystemTest {

    /** Grid dimension used for the test board and fog-of-war instances. */
    private static final int SIZE = 20;


    /** Board shared across all tests; recreated by {@link #setUp()}. */
    private TestBoard board;


    /** Fog-of-war instance shared across all tests; recreated by {@link #setUp()}. */
    private FogOfWar fog;


    /** Player character shared across all tests; recreated by {@link #setUp()}. */
    private Echo7 player;

    private CombatSystem makeCS() {
        return new CombatSystem(ControlledRandom.neverDrop());
    }

    private CombatSystem makeCSAlwaysDrop() {
        return new CombatSystem(ControlledRandom.alwaysDrop());
    }

    private StubEnemy enemy(int row, int col) {
        return new StubEnemy(1, row, col, 1, 10);
    }

    private StubEnemy toughEnemy(int row, int col, int hp) {
        return new StubEnemy(1, row, col, hp, 10);
    }


    @BeforeEach
    void setUp() {
        board = new TestBoard(SIZE, SIZE);
        fog = new FogOfWar(SIZE, SIZE);
        player = new Echo7(10, 5);
        player.move(Direction.RIGHT, board);
    }


    @Test
    @DisplayName("comboCount starts at 0")
    void initialComboCount() {
        assertEquals(0, makeCS().getComboCount());
    }

    //shotFlash is inactive at start

    @Test
    @DisplayName("shotFlash is inactive at start")
    void initialShotFlashInactive() {
        assertFalse(makeCS().hasShotFlash());
    }

    //resolveshot returns empty list when ray hits no enemy

    @Test
    @DisplayName("resolveShot returns empty list when ray hits no enemy")
    void shotMissReturnsEmptyList() {
        CombatSystem cs = makeCS();
        player.fireEmp();
        List<?> killed = cs.resolveShot(player, List.of(), board, fog);
        assertTrue(killed.isEmpty());
    }

    //resolveShot kills the enemy

    @Test
    @DisplayName("resolveShot kills the hit enemy")
    void shotHitKillsEnemy() {
        CombatSystem cs = makeCS();
        StubEnemy e = enemy(10, 9);
        player.fireEmp();
        cs.resolveShot(player, List.of(e), board, fog);
        assertFalse(e.isAlive());
    }

    //resolveshot increments totalkills

    @Test
    @DisplayName("resolveShot increments totalKills")
    void shotHitIncrementsKills() {
        CombatSystem cs = makeCS();
        player.fireEmp();
        cs.resolveShot(player, List.of(enemy(10, 9)), board, fog);
        assertEquals(1, cs.getTotalKills());
    }

    //resolveshot does not hit enemy behind wall

    @Test
    @DisplayName("resolveShot does not hit enemy behind a WALL")
    void wallBlocksShot() {
        CombatSystem cs = makeCS();
        board.setTestCell(10, 8, CellType.WALL);
        StubEnemy e = enemy(10, 9);
        player.fireEmp();
        List<?> killed = cs.resolveShot(player, List.of(e), board, fog);
        assertTrue(killed.isEmpty(), "Enemy behind wall should not be hit");
        assertTrue(e.isAlive());
    }

    //resolve destroys a destructible tile and stops

    @Test
    @DisplayName("resolveShot destroys a DESTRUCTIBLE tile and stops")
    void shotDestroysDestructibleTile() {
        CombatSystem cs = makeCS();
        board.setTestCell(10, 8, CellType.DESTRUCTIBLE);
        player.fireEmp();
        cs.resolveShot(player, List.of(), board, fog);
        assertEquals(CellType.EMPTY, board.getCell(10, 8).getCellType());
    }

    //resolvedshot does not hit enemy beyond max range

    @Test
    @DisplayName("resolveShot does not hit enemy beyond MAX_RANGE (8 cells)")
    void shotDoesNotExceedMaxRange() {
        CombatSystem cs = makeCS();
        StubEnemy e = enemy(10, 15);
        player.fireEmp();
        List<?> killed = cs.resolveShot(player, List.of(e), board, fog);
        assertTrue(killed.isEmpty(), "Enemy beyond MAX_RANGE should not be hit");
        assertTrue(e.isAlive());
    }

    //resolveshot stops after first enemy hit

    @Test
    @DisplayName("resolveShot stops after the first enemy hit and does not continue")
    void shotStopsAtFirstEnemy() {
        CombatSystem cs = makeCS();
        StubEnemy e1 = enemy(10, 9);
        StubEnemy e2 = enemy(10, 11);
        player.fireEmp();
        cs.resolveShot(player, List.of(e1, e2), board, fog);
        assertFalse(e1.isAlive(), "First enemy should be killed");
        assertTrue(e2.isAlive(),  "Second enemy should be unharmed");
    }

    //resolveshot skips dead enemies

    @Test
    @DisplayName("resolveShot skips already-dead enemies")
    void shotSkipsDeadEnemy() {
        CombatSystem cs = makeCS();
        StubEnemy dead = enemy(10, 9);
        dead.applyEmpHit();
        StubEnemy alive = enemy(10, 11);
        player.fireEmp();
        List<?> killed = cs.resolveShot(player, List.of(dead, alive), board, fog);
        assertTrue(killed.contains(alive));
    }

    //third kill within combo window applies 1.5x multiplier

    @Test
    @DisplayName("third kill within combo window applies 1.5× multiplier")
    void comboMultiplier1_5x() {
        CombatSystem cs = makeCS();


        player.fireEmp();
        cs.resolveShot(player, List.of(enemy(10, 9)), board, fog);
        player.reset(10, 5); player.move(Direction.RIGHT, board); player.addAmmo(5);


        player.fireEmp();
        cs.resolveShot(player, List.of(enemy(10, 10)), board, fog);
        player.reset(10, 5); player.move(Direction.RIGHT, board); player.addAmmo(5);


        int scoreBefore = player.getScore();
        player.fireEmp();
        cs.resolveShot(player, List.of(enemy(10, 11)), board, fog);
        assertEquals(scoreBefore + 15, player.getScore());
    }

    //fifth kill applies 3x multiplier

    @Test
    @DisplayName("fifth kill applies 3× multiplier (comboCount >= 4)")
    void comboMultiplier3x() {
        CombatSystem cs = makeCS();


        for (int i = 0; i < 4; i++) {
            player.fireEmp();
            cs.resolveShot(player, List.of(enemy(10, 9 + i)), board, fog);
            player.reset(10, 5); player.move(Direction.RIGHT, board); player.addAmmo(5);
        }


        int scoreBefore = player.getScore();
        player.fireEmp();
        cs.resolveShot(player, List.of(enemy(10, 13)), board, fog);
        assertEquals(scoreBefore + 30, player.getScore());
    }

    //peakcombo tracks the highest combo reached

    @Test
    @DisplayName("peakCombo tracks the highest combo reached")
    void peakComboTracked() {
        CombatSystem cs = makeCS();


        for (int i = 0; i < 3; i++) {
            player.fireEmp();
            cs.resolveShot(player, List.of(enemy(10, 9 + i)), board, fog);
            player.reset(10, 5); player.move(Direction.RIGHT, board); player.addAmmo(5);
        }
        assertEquals(3, cs.getPeakCombo());
    }

    //enemy in fog facing same direction gives stealth bonus

    @Test
    @DisplayName("stealth kill: enemy in fog facing same direction gives STEALTH_BONUS")
    void stealthKillAwardsBonus() {
        CombatSystem cs = makeCS();
        StubEnemy e = enemy(10, 9);
        e.setFacing(Direction.RIGHT);


        int scoreBefore = player.getScore();
        player.fireEmp();
        cs.resolveShot(player, List.of(e), board, fog);
        assertEquals(scoreBefore + 35, player.getScore());
    }

    //no stealth bonus when enemy cell is explored

    @Test
    @DisplayName("no stealth bonus when enemy cell is already explored")
    void noStealthWhenCellExplored() {
        CombatSystem cs = makeCS();
        StubEnemy e = enemy(10, 9);
        e.setFacing(Direction.RIGHT);
        fog.reveal(10, 9, board);


        int scoreBefore = player.getScore();
        player.fireEmp();
        cs.resolveShot(player, List.of(e), board, fog);
        assertEquals(scoreBefore + 10, player.getScore());
        assertEquals(0, cs.getStealthKills());
    }

    //stealth kill always kills regardless of enemy HP

    @Test
    @DisplayName("stealth kill always kills regardless of enemy HP")
    void stealthKillAlwaysLethal() {
        CombatSystem cs = makeCS();
        StubEnemy e = toughEnemy(10, 9, 3);
        e.setFacing(Direction.RIGHT);


        player.fireEmp();
        cs.resolveShot(player, List.of(e), board, fog);
        assertFalse(e.isAlive(), "Stealth kill should kill regardless of HP");
    }

    //drop reward places data_fragment at enemy cell when rng triggers

    @Test
    @DisplayName("drop reward places DATA_FRAGMENT at enemy cell when rng triggers")
    void dropRewardPlacedOnKill() {
        CombatSystem cs = makeCSAlwaysDrop();
        StubEnemy e = enemy(10, 9);
        player.fireEmp();
        cs.resolveShot(player, List.of(e), board, fog);
        assertEquals(CellType.DATA_FRAGMENT, board.getCell(10, 9).getCellType());
    }

    //tick() decrements shotflashticks until 0

    @Test
    @DisplayName("tick() decrements shotFlashTicks until it reaches 0")
    void tickDecrementsShotFlash() {
        CombatSystem cs = makeCS();
        player.fireEmp();
        cs.resolveShot(player, List.of(), board, fog);
        assertTrue(cs.hasShotFlash());


        cs.tick(board);
        cs.tick(board);
        cs.tick(board);
        assertFalse(cs.hasShotFlash());
    }

    //tick() resets combocount to 0 after combo window ticks without kill

    @Test
    @DisplayName("tick() resets comboCount to 0 after COMBO_WINDOW ticks without a kill")
    void tickResetsComboAfterWindow() {
        CombatSystem cs = makeCS();
        player.fireEmp();
        cs.resolveShot(player, List.of(enemy(10, 9)), board, fog);
        assertEquals(1, cs.getComboCount());


        for (int i = 0; i < 10; i++) cs.tick(board);
        assertEquals(0, cs.getComboCount());
    }

    //reset() clears combocount

    @Test
    @DisplayName("reset() clears comboCount")
    void resetClearsComboCount() {
        CombatSystem cs = makeCS();
        player.fireEmp();
        cs.resolveShot(player, List.of(enemy(10, 9)), board, fog);
        cs.reset();
        assertEquals(0, cs.getComboCount());
    }

    //reset clears shot-flash state

    @Test
    @DisplayName("reset() clears shot-flash state")
    void resetClearsShotFlash() {
        CombatSystem cs = makeCS();
        player.fireEmp();
        cs.resolveShot(player, List.of(), board, fog);
        cs.reset();
        assertFalse(cs.hasShotFlash());
    }

    //getshotflash dr/dc reflect the player's facing direction deltas

    @Test
    @DisplayName("getShotFlashDR/DC reflect the player's facing direction deltas")
    void shotFlashDirectionMatchesFacing() {
        CombatSystem cs = makeCS();
        player.fireEmp();
        cs.resolveShot(player, List.of(), board, fog);
        assertEquals(0, cs.getShotFlashDR(), "DR should be 0 for RIGHT");
        assertEquals(1, cs.getShotFlashDC(), "DC should be 1 for RIGHT");
    }





 

}