package tiles;

import enums.CellType;
import java.util.Set;

/**
 * Abstract base class for all map tiles.
 */
public abstract class MapSite {

    /**
     * Returns the cell type of this tile.
     *
     * @return the {@link CellType} of this tile
     */
    public abstract CellType getCellType();

    /**
     * Returns whether this tile can be walked on.
     *
     * @return {@code true} by default
     */
    public boolean isWalkable() {
        return true;
    }

    /**
     * Returns whether this tile can be walked on given a set of keycards.
     *
     * @param keycards the player's current keycards
     * @return {@code true} if walkable with the given keycards
     */
    public boolean isWalkableWith(Set<CellType> keycards) {
        return isWalkable();
    }

    /**
     * Returns the point value of this tile.
     *
     * @return 0 by default
     */
    public int getValue() {
        return 0;
    }

    /**
     * Marks this tile as collected. No-op by default.
     */
    public void collect() { }

    /**
     * Sets the cell type of this tile. No-op by default.
     *
     * @param t the new {@link CellType}
     */
    public void setType(CellType t) { }

    /**
     * Returns whether this tile has been collected.
     *
     * @return {@code false} by default
     */
    public boolean isCollected() {
        return false;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + getCellType() + "]";
    }
}