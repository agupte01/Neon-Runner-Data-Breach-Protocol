package tiles;

import enums.CellType;
import java.util.Set;

/**
 * Represents an impassable wall or barrier tile.
 */
public class Wall extends MapSite {

    private final CellType cellType;

    /** Creates a standard wall tile. */
    public Wall() {
        this.cellType = CellType.WALL;
    }

    /**
     * Creates a wall tile with the given cell type.
     *
     * @param cellType the type to assign
     */
    public Wall(CellType cellType) {
        this.cellType = cellType;
    }

    /**
     * Factory method for a standard wall.
     *
     * @return a new {@code Wall} of type {@link CellType#WALL}
     */
    public static Wall wall() {
        return new Wall(CellType.WALL);
    }

    /**
     * Factory method for a barrier wall.
     *
     * @return a new {@code Wall} of type {@link CellType#BARRIER}
     */
    public static Wall barrier() {
        return new Wall(CellType.BARRIER);
    }

    /**
     * Returns the cell type of this wall.
     *
     * @return the {@link CellType} assigned at construction
     */
    @Override
    public CellType getCellType() {
        return cellType;
    }

    /**
     * Walls are never walkable.
     *
     * @return {@code false} always
     */
    @Override
    public boolean isWalkable() {
        return false;
    }

    /**
     * Walls are never walkable, regardless of keycards.
     *
     * @param keycards the player's keycards (ignored)
     * @return {@code false} always
     */
    @Override
    public boolean isWalkableWith(Set<CellType> keycards) {
        return false;
    }
}