package characters;

import board.TestBoard; 
import enums.CellType;
import enums.Direction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tiles.DoorNeedingKey;
import org.junit.jupiter.api.Test;

import board.TestBoard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Echo7")
class Echo7Test {

    private Echo7 player;
    private TestBoard board;

    /**
     * Creates a fresh {@link Echo7} at position {@code (5,5)} and a clean
     * 10×10 {@link TestBoard} before each test, ensuring no state leaks
     * between test methods. The player is surrounded by {@link CellType#EMPTY}
     * cells in every cardinal direction.
     */
    @BeforeEach
    void setUp() {
        player = new Echo7(5, 5);
        board  = new TestBoard(10, 10);
    }

    //checks player starts at given row and column
    @Test
    @DisplayName("starts at the given row and column")
    void initialPosition() {
        assertEquals(5, player.getRow());
        assertEquals(5, player.getCol());
    }
    
    //checks player starts with score 100
    @Test
    @DisplayName("starts with START_SCORE (100)")
    void startsWithStartScore() {
        assertEquals(Echo7.START_SCORE, player.getScore());
        assertEquals(100, player.getScore());
    }

    //check player starting ammo

    @Test
    @DisplayName("starts with START_AMMO (10)")
    void startsWithStartAmmo() {
        assertEquals(Echo7.START_AMMO, player.getAmmo());
        assertEquals(10, player.getAmmo());
    }

    //check player ability cooldowns

    @Test
    @DisplayName("all ability cooldowns are 0 at start")
    void cooldownsZeroAtStart() {
        assertEquals(0, player.getSprintCooldown());
        assertEquals(0, player.getDashCooldown());
        assertEquals(0, player.getGhostCooldown());
    }

    //check that no keycards at start

    @Test
    @DisplayName("no keycards at start")
    void noKeycardsAtStart() {
        assertTrue(player.getKeycards().isEmpty());
    }

    // check variable scorewentnegative is false

    @Test
    @DisplayName("scoreWentNegative is false at start")
    void scoreNegativeFlagFalseAtStart() {
        assertFalse(player.hasScoreWentNegative());
    }

    //check addscore increases score

    @Test
    @DisplayName("addScore() increases score")
    void addScoreIncrease() {
        player.addScore(50);
        assertEquals(150, player.getScore());
    }

    //check addscore can decrease score

    @Test
    @DisplayName("addScore() with negative delta decreases score")
    void addScoreDecrease() {
        player.addScore(-30);
        assertEquals(70, player.getScore());
    }


    //check addammo stops after 20

    @Test
    @DisplayName("addAmmo() caps at MAX_AMMO (20)")
    void addAmmoCapsAtMax() {
        player.addAmmo(100);
        assertEquals(Echo7.MAX_AMMO, player.getAmmo());
        assertEquals(20, player.getAmmo());
    }

    //check fireemp works when there is ammo and decrements ammo

    @Test
    @DisplayName("fireEmp() returns true when ammo > 0 and decrements ammo")
    void fireEmpSucceeds() {
        boolean fired = player.fireEmp();
        assertTrue(fired);
        assertEquals(9, player.getAmmo());
    }

    //check fireEmp returns false and doesnt remove ammo when ammo already 0

    @Test
    @DisplayName("fireEmp() returns false and does not decrement when ammo is 0")
    void fireEmpFailsAtZeroAmmo() {
        player.setScore(200);
        for (int i = 0; i < Echo7.START_AMMO; i++) player.fireEmp();
        player.clearEmpFired();
        assertEquals(0, player.getAmmo());


        boolean fired = player.fireEmp();
        assertFalse(fired);
        assertFalse(player.hasEmpFired());
        assertEquals(0, player.getAmmo());
    }

    //check toggleshield enables shield

    @Test
    @DisplayName("toggleShield() enables shield when off")
    void toggleShieldOn() {
        player.toggleShield();
        assertTrue(player.isShieldActive());
    }

    //check firewallactive will set it to inactive

    @Test
    @DisplayName("setFirewallActive(false) sets firewall to inactive")
    void firewallActiveSetFalse() {
        player.setFirewallActive(false);
        assertFalse(player.isFirewallActive());
    }

    //check activatesprint deducts score when using sprint

    @Test
    @DisplayName("activateSprint() deducts SPRINT_COST from score")
    void sprintDeductsCost() {
        player.activateSprint();
        assertEquals(100 - Echo7.SPRINT_COST, player.getScore());
    }

    //check activatespring sets a cooldown

    @Test
    @DisplayName("activateSprint() sets sprint cooldown to SPRINT_COOLDOWN")
    void sprintSetsCooldown() {
        player.activateSprint();
        assertEquals(Echo7.SPRINT_COOLDOWN, player.getSprintCooldown());
    }

    //check activatesprint is blocked while there is a cooldown

    @Test
    @DisplayName("activateSprint() blocked when on cooldown")
    void sprintBlockedOnCooldown() {
        player.activateSprint();
        boolean second = player.activateSprint();
        assertFalse(second);
    }

    //check activatedash deducts dashcost from score

    @Test
    @DisplayName("activateDash() deducts DASH_COST from score")
    void dashDeductsCost() {
        player.activateDash();
        assertEquals(100 - Echo7.DASH_COST, player.getScore());
    }

    //check activatedash is blocked on cooldown

    @Test
    @DisplayName("activateDash() blocked on cooldown")
    void dashBlockedOnCooldown() {
        player.activateDash();
        boolean second = player.activateDash();
        assertFalse(second);
    }

    //check applydash moves a player forward to dash cells

    @Test
    @DisplayName("applyDash() moves player forward up to DASH_CELLS on open floor")
    void dashMovesForwardOnOpenFloor() {
        Echo7 p2 = new Echo7(5, 1);
        p2.move(Direction.RIGHT, board);
        p2.activateDash();
        p2.applyDash(board);
        assertEquals(5, p2.getRow());
        assertEquals(5, p2.getCol());
    }

    //check applydash stops before wall

    @Test
    @DisplayName("applyDash() stops before a wall")
    void dashStopsBeforeWall() {
        board.setTestCell(5, 4, CellType.WALL);
        Echo7 p = new Echo7(5, 1);
        p.move(Direction.RIGHT, board);
        p.activateDash();
        p.applyDash(board);
        assertEquals(5, p.getRow());
        assertEquals(3, p.getCol());
    }
    
    //activateghost sets timer for ghostduration

    @Test
    @DisplayName("activateGhost() sets ghostTimer to GHOST_DURATION")
    void ghostSetsTimer() {
        player.activateGhost();
        assertEquals(Echo7.GHOST_DURATION, player.getGhostTimer());
    }

    //activateghost blocked on cooldown

    @Test
    @DisplayName("activateGhost() blocked when on cooldown")
    void ghostBlockedOnCooldown() {
        player.activateGhost();
        assertFalse(player.activateGhost());
    }

    //tickeffects decerements freezetimer by 1

    @Test
    @DisplayName("tickEffects() decrements freezeTimer by 1")
    void tickDecrementsFreeze() {
        board.setTestCell(5, 6, CellType.OVERRIDE_CODE);
        player.move(Direction.RIGHT, board);
        int before = player.getFreezeTimer();
        player.tickEffects();
        assertEquals(before - 1, player.getFreezeTimer());
    }

    //tickeffects decerements ghosttimer by 1

    @Test
    @DisplayName("tickEffects() decrements ghostTimer by 1")
    void tickDecrementsGhostTimer() {
        player.activateGhost();
        player.tickEffects();
        assertEquals(Echo7.GHOST_DURATION - 1, player.getGhostTimer());
    }

    //tickeffects does not decrement if already at 0

    @Test
    @DisplayName("tickEffects() does not decrement timers already at 0")
    void tickDoesNotGoNegative() {
        player.tickEffects();
        assertEquals(0, player.getFreezeTimer());
        assertEquals(0, player.getQuantumTimer());
        assertEquals(0, player.getSprintCooldown());
        assertEquals(0, player.getDashCooldown());
        assertEquals(0, player.getGhostTimer());
        assertEquals(0, player.getGhostCooldown());
    }

    //move() will move player and update position

    @Test
    @DisplayName("move() to EMPTY cell succeeds and updates position")
    void moveToEmptyCellSucceeds() {
        boolean result = player.move(Direction.RIGHT, board);
        assertTrue(result);
        assertEquals(5, player.getRow());
        assertEquals(6, player.getCol());
    }

    //move() into wall is blocked

    @Test
    @DisplayName("move() into a WALL is blocked and returns false")
    void moveBlockedByWall() {
        board.setTestCell(5, 6, CellType.WALL);
        boolean result = player.move(Direction.RIGHT, board);
        assertFalse(result);
        assertEquals(5, player.getCol());
    }

    //stepping on encryptionkey adds value to score

    @Test
    @DisplayName("stepping on ENCRYPTION_KEY adds its value to score")
    void encryptionKeyAddsScore() {
        board.setTestCell(5, 6, CellType.ENCRYPTION_KEY, 10);
        player.move(Direction.RIGHT, board);
        assertEquals(110, player.getScore());
    }

    //stepping on ammo pack adds 5 ammo

    @Test
    @DisplayName("stepping on AMMO_PACK adds 5 ammo (capped at MAX_AMMO)")
    void ammoPackAdds5Ammo() {
        board.setTestCell(5, 6, CellType.AMMO_PACK);
        player.move(Direction.RIGHT, board);
        assertEquals(15, player.getAmmo());
    }

    //stepping on corrupted node removes 25 points

    @Test
    @DisplayName("stepping on CORRUPTED_NODE deducts 25 points")
    void corruptedNodeDeductsPoints() {
        board.setTestCell(5, 6, CellType.CORRUPTED_NODE, -25);
        player.move(Direction.RIGHT, board);
        assertEquals(75, player.getScore());
    }

    //corrupted node that takes score below 0 kills player

    @Test
    @DisplayName("CORRUPTED_NODE that drives score below 0 kills the player")
    void corruptedNodeKillsBelowZero() {
        player.setScore(10);
        board.setTestCell(5, 6, CellType.CORRUPTED_NODE, -25);
        player.move(Direction.RIGHT, board);
        assertFalse(player.isAlive());
        assertTrue(player.hasScoreWentNegative());
    }

    //stepping on quantum proc sets quantimer to quantum duration

    @Test
    @DisplayName("stepping on QUANTUM_PROC sets quantumTimer to QUANTUM_DURATION")
    void quantumProcSetsTimer() {
        board.setTestCell(5, 6, CellType.QUANTUM_PROC);
        player.move(Direction.RIGHT, board);
        assertEquals(5, player.getQuantumTimer());
    }

    //steppingo n overridecode sets freezetimer to freezeduration

    @Test
    @DisplayName("stepping on OVERRIDE_CODE sets freezeTimer to FREEZE_DURATION")
    void overrideCodeSetsFreezeTimer() {
        board.setTestCell(5, 6, CellType.OVERRIDE_CODE);
        player.move(Direction.RIGHT, board);
        assertEquals(8, player.getFreezeTimer());
        assertTrue(player.isFreezeActive());
    }

    //stepipng on red keycard adds it to set

    @Test
    @DisplayName("stepping on KEYCARD_RED adds it to keycards set")
    void keycardRedCollected() {
        board.setTestCell(5, 6, CellType.KEYCARD_RED);
        player.move(Direction.RIGHT, board);
        assertTrue(player.getKeycards().contains(CellType.KEYCARD_RED));
    }

    //player without keycard can't go thru locked door

    @Test
    @DisplayName("player without keycard cannot walk through a locked door")
    void lockedDoorBlocksWithoutKeycard() {
        board.setTestTile(5, 6, DoorNeedingKey.red());
        boolean moved = player.move(Direction.RIGHT, board);
        assertFalse(moved);
        assertEquals(5, player.getCol());
    }

    //player with right keycard can walk thru locked door

    @Test
    @DisplayName("player with matching keycard can walk through a locked door")
    void lockedDoorPassableWithKeycard() {
        board.setTestCell(5, 6, CellType.KEYCARD_RED);
        player.move(Direction.RIGHT, board);


        board.setTestCell(5, 7, CellType.EMPTY);
        board.setTestTile(5, 6, DoorNeedingKey.red());
        player.reset(5, 5);
        board.setTestCell(5, 6, CellType.KEYCARD_RED);
        player.move(Direction.RIGHT, board);
        board.setTestTile(5, 7, DoorNeedingKey.red());
        boolean moved = player.move(Direction.RIGHT, board);
        assertTrue(moved);
        assertEquals(7, player.getCol());
    }

    //setalive set to false kills player

    @Test
    @DisplayName("setAlive(false) kills the player")
    void setAliveKillsPlayer() {
        player.setAlive(false);
        assertFalse(player.isAlive());
    }

    //reset moves player to new position

    @Test
    @DisplayName("reset() moves player to new position")
    void resetUpdatesPosition() {
        player.reset(2, 3);
        assertEquals(2, player.getRow());
        assertEquals(3, player.getCol());
    }

    //reset resets score to startscore

    @Test
    @DisplayName("reset() restores score to START_SCORE")
    void resetRestoresScore() {
        player.addScore(500);
        player.reset(1, 1);
        assertEquals(Echo7.START_SCORE, player.getScore());
    }

    //reset clears keycards

    @Test
    @DisplayName("reset() clears keycards")
    void resetClearsKeycards() {
        board.setTestCell(5, 6, CellType.KEYCARD_RED);
        player.move(Direction.RIGHT, board);
        player.reset(1, 1);
        assertTrue(player.getKeycards().isEmpty());
    }

    //reset clears all effect timers

    @Test
    @DisplayName("reset() clears all effect timers")
    void resetClearsTimers() {
        player.activateGhost();
        board.setTestCell(5, 6, CellType.OVERRIDE_CODE);
        player.move(Direction.RIGHT, board);
        player.reset(1, 1);


        assertEquals(0, player.getFreezeTimer());
        assertEquals(0, player.getQuantumTimer());
        assertEquals(0, player.getGhostTimer());
        assertFalse(player.isFreezeActive());
        assertFalse(player.isGhostActive());
    }
    
    //tostring contrains position score and alive flags

    @Test
    @DisplayName("toString() contains position, score, and alive flag")
    void toStringContainsKeyInfo() {
        String s = player.toString();
        assertTrue(s.contains("5,5"),        "Should contain position");
        assertTrue(s.contains("score=100"),  "Should contain score");
        assertTrue(s.contains("alive=true"), "Should contain alive status");
    }

}



