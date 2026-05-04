package enums;

/**
 * The four cardinal movement directions used throughout the game.
 *
 * <p>Each constant carries the row and column deltas needed to compute
 * the neighbouring cell in that direction. Row increases downward, so
 * {@code UP} has a negative row delta and {@code DOWN} has a positive one.
 */
public enum Direction {

    /** Move one cell upward (decreases row index). */
    UP   (-1,  0),

    /** Move one cell downward (increases row index). */
    DOWN ( 1,  0),

    /** Move one cell to the left (decreases column index). */
    LEFT ( 0, -1),

    /** Move one cell to the right (increases column index). */
    RIGHT( 0,  1);

    private final int dRow;
    private final int dCol;

    /**
     * Constructs a direction with the given movement deltas.
     *
     * @param dRow change in row index (negative = up, positive = down)
     * @param dCol change in column index (negative = left, positive = right)
     */
    Direction(int dRow, int dCol) {
        this.dRow = dRow;
        this.dCol = dCol;
    }

    /**
     * Returns the row delta for this direction.
     * Add this to a current row to get the next row in this direction.
     *
     * @return −1, 0, or 1
     */
    public int dRow() { return dRow; }

    /**
     * Returns the column delta for this direction.
     * Add this to a current column to get the next column in this direction.
     *
     * @return −1, 0, or 1
     */
    public int dCol() { return dCol; }
}
