package tiles;

import enums.CellType;

/**
 * Represents a door tile that is always walkable.
 */
public class Door extends MapSite {

    private final CellType cellType;

    /**
     * Creates a Door with the default EMPTY cell type.
     */
    public Door() {
        this.cellType = CellType.EMPTY;
    }

    /**
     * Creates a Door with the specified cell type.
     *
     * @param cellType the cell type to assign
     */
    public Door(CellType cellType) {
        this.cellType = cellType;
    }

    /**
     * Returns the cell type of this door.
     *
     * @return the cell type
     */
    @Override
    public CellType getCellType() {
        return cellType;
    }

    /**
     * Doors are always walkable.
     *
     * @return true
     */
    @Override
    public boolean isWalkable() {
        return true;
    }
}