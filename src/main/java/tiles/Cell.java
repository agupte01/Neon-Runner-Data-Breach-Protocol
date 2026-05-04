package tiles;

import enums.CellType;
import java.util.Set;

/**
 * Represents a single map cell with a type, optional point value, and collected state.
 */
public class Cell extends MapSite {

    private CellType type;
    private int      value;
    private boolean  collected;

    /**
     * Creates a cell with the given type and value.
     *
     * @param type  the cell type
     * @param value the point value
     */
    public Cell(CellType type, int value) {
        this.type      = type;
        this.value     = value;
        this.collected = false;
    }

    /**
     * Creates a cell with the given type and value 0.
     *
     * @param type the cell type
     */
    public Cell(CellType type) {
        this(type, 0);
    }

    /**
     * Returns the cell's type.
     *
     * @return the {@link CellType}
     */
    @Override
    public CellType getCellType() {
        return type;
    }

    /**
     * Returns the cell's point value.
     *
     * @return the value
     */
    @Override
    public int getValue() {
        return value;
    }

    /**
     * Returns whether this cell has been collected.
     *
     * @return {@code true} if collected
     */
    @Override
    public boolean isCollected() {
        return collected;
    }

    /**
     * Marks the cell as collected and resets it to an empty cell with value 0.
     */
    @Override
    public void collect() {
        this.collected = true;
        this.type      = CellType.EMPTY;
        this.value     = 0;
    }

    /**
     * Returns whether the cell can be entered by a player.
     * Walls, barriers, destructible blocks, and locked doors are not walkable.
     *
     * @return {@code true} if walkable
     */
    @Override
    public boolean isWalkable() {
        switch (type) {
            case WALL:
            case BARRIER:
            case DESTRUCTIBLE:
            case DOOR_RED:
            case DOOR_GREEN:
            case DOOR_BLUE:
                return false;
            default:
                return true;
        }
    }

    /**
     * Returns whether the cell is walkable given the player's keycards.
     * Delegates to {@link #isWalkable()} as basic cells ignore keycards.
     *
     * @param keycards the set of keycard types the player holds
     * @return {@code true} if walkable
     */
    @Override
    public boolean isWalkableWith(Set<CellType> keycards) {
        return isWalkable();
    }

    /**
     * Sets the cell's type.
     *
     * @param t the new {@link CellType}
     */
    @Override
    public void setType(CellType t) {
        this.type = t;
    }

    /**
     * Returns a string representation of this cell.
     *
     * @return formatted string with type, value, and collected state
     */
    @Override
    public String toString() {
        return "Cell[" + type + ", val=" + value + ", collected=" + collected + "]";
    }
}