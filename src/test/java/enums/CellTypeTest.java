package enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CellType")
class CellTypeTest {

    // Catch unintended enum additions or removals
    @Test
    @DisplayName("CellType has exactly 34 values")
    void totalCellTypeCount() {
        assertEquals(34, CellType.values().length);
    }

    // Core structural elements
    @Test
    @DisplayName("WALL is defined")
    void wallExists() {
        assertNotNull(CellType.WALL);
    }

    @Test
    @DisplayName("EMPTY is defined")
    void emptyExists() {
        assertNotNull(CellType.EMPTY);
    }

    @Test
    @DisplayName("EXIT is defined")
    void exitExists() {
        assertNotNull(CellType.EXIT);
    }

    // Interactive and trap elements
    @Test
    @DisplayName("DATA_FRAGMENT is defined (win-condition collectible)")
    void dataFragmentExists() {
        assertNotNull(CellType.DATA_FRAGMENT);
    }

    @Test
    @DisplayName("FIREWALL_TRAP is defined")
    void firewallTrapExists() {
        assertNotNull(CellType.FIREWALL_TRAP);
    }

    @Test
    @DisplayName("FOG_ZONE is defined")
    void fogZoneExists() {
        assertNotNull(CellType.FOG_ZONE);
    }

    // Matched sets verification (Keys and Doors)
    @Test
    @DisplayName("all three keycard colours are defined")
    void allKeycardsExist() {
        Set<CellType> keycards = EnumSet.of(
            CellType.KEYCARD_RED,
            CellType.KEYCARD_GREEN,
            CellType.KEYCARD_BLUE
        );
        assertEquals(3, keycards.size());
    }

    @Test
    @DisplayName("door colour count matches keycard colour count")
    void doorAndKeycardCountsMatch() {
        Set<CellType> keycards = EnumSet.of(
            CellType.KEYCARD_RED, CellType.KEYCARD_GREEN, CellType.KEYCARD_BLUE);
        Set<CellType> doors = EnumSet.of(
            CellType.DOOR_RED, CellType.DOOR_GREEN, CellType.DOOR_BLUE);
        assertEquals(keycards.size(), doors.size()); // Ensure 1:1 mapping
    }

    // Movement-altering tiles
    @Test
    @DisplayName("three teleporter variants (A, B, C) are defined")
    void allTeleportersExist() {
        Set<CellType> teleporters = EnumSet.of(
            CellType.TELEPORT_A,
            CellType.TELEPORT_B,
            CellType.TELEPORT_C
        );
        assertEquals(3, teleporters.size());
    }

    @Test
    @DisplayName("all four accel pad directions are defined")
    void allAccelPadsExist() {
        Set<CellType> accels = EnumSet.of(
            CellType.ACCEL_RIGHT,
            CellType.ACCEL_LEFT,
            CellType.ACCEL_DOWN,
            CellType.ACCEL_UP
        );
        assertEquals(4, accels.size());
    }

    @Test
    @DisplayName("accel pad count matches one-way tile count (4 directions each)")
    void accelAndOneWayCountsMatch() {
        Set<CellType> accels = EnumSet.of(
            CellType.ACCEL_RIGHT, CellType.ACCEL_LEFT,
            CellType.ACCEL_DOWN,  CellType.ACCEL_UP);
        Set<CellType> oneWays = EnumSet.of(
            CellType.ONE_WAY_RIGHT, CellType.ONE_WAY_LEFT,
            CellType.ONE_WAY_DOWN,  CellType.ONE_WAY_UP);
        assertEquals(accels.size(), oneWays.size());
    }

    @Test
    @DisplayName("valueOf() can retrieve DATA_FRAGMENT by name")
    void valueOfDataFragment() {
        assertEquals(CellType.DATA_FRAGMENT, CellType.valueOf("DATA_FRAGMENT"));
    }
}