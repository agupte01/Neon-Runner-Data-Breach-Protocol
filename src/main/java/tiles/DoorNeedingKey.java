package tiles;

import enums.CellType;
import java.util.Set;

/**
 * A locked door that requires a matching keycard to pass through.
 */
public class DoorNeedingKey extends MapSite {

    private final CellType doorType;
    private final CellType requiredKeycard;

    /**
     * Creates a locked door with the given door type and required keycard.
     *
     * @param doorType        the cell type representing this door
     * @param requiredKeycard the keycard type needed to unlock it
     */
    public DoorNeedingKey(CellType doorType, CellType requiredKeycard) {
        this.doorType        = doorType;
        this.requiredKeycard = requiredKeycard;
    }

    /**
     * @return a red door requiring a red keycard
     */
    public static DoorNeedingKey red() {
        return new DoorNeedingKey(CellType.DOOR_RED,   CellType.KEYCARD_RED);
    }

    /**
     * @return a green door requiring a green keycard
     */
    public static DoorNeedingKey green() {
        return new DoorNeedingKey(CellType.DOOR_GREEN, CellType.KEYCARD_GREEN);
    }

    /**
     * @return a blue door requiring a blue keycard
     */
    public static DoorNeedingKey blue() {
        return new DoorNeedingKey(CellType.DOOR_BLUE,  CellType.KEYCARD_BLUE);
    }

    /**
     * Returns the keycard type required to open this door.
     *
     * @return the required keycard cell type
     */
    public CellType getRequiredKeycard() {
        return requiredKeycard;
    }

    /**
     * Returns the cell type of this door.
     *
     * @return the door's cell type
     */
    @Override
    public CellType getCellType() {
        return doorType;
    }

    /**
     * Locked doors are not walkable without a keycard.
     *
     * @return false
     */
    @Override
    public boolean isWalkable() {
        return false;
    }

    /**
     * Returns whether the door can be passed with the given keycards.
     *
     * @param keycards the set of keycards the player holds
     * @return true if the required keycard is present
     */
    @Override
    public boolean isWalkableWith(Set<CellType> keycards) {
        return keycards.contains(requiredKeycard);
    }
}