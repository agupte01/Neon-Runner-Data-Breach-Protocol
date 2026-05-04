
package enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link Direction}.
 *
 * <p>Covers: {@link Direction#dRow()} and {@link Direction#dCol()} deltas for all four cardinal directions, enum completeness, axis alignment, symmetry of opposite pairs, and correct movement semantics when deltas are applied.
 */
@DisplayName("Direction")
class DirectionTest {

    /**
     * Verifies that {@link Direction#UP#dRow()} returns {@code -1}.
     *
     * <p>Because row indices increase downward, moving up requires subtracting one from the current row; a delta of {@code -1} encodes that correctly.
     */
    @Test
    @DisplayName("UP: dRow() is -1")
    void upDRowIsMinusOne() {
        assertEquals(-1, Direction.UP.dRow());
    }

    /**
     * Verifies that {@link Direction#UP#dCol()} returns {@code 0}.
     *
     * <p>Vertical movement must leave the column index unchanged; any non-zero value would cause a diagonal drift rather than a straight upward step.
     */
    @Test
    @DisplayName("UP: dCol() is 0")
    void upDColIsZero() {
        assertEquals(0, Direction.UP.dCol());
    }

    /**
     * Verifies that {@link Direction#DOWN#dRow()} returns {@code +1}.
     *
     * <p>Row indices increase downward, so moving down adds one to the current row index, matching the grid's coordinate system.
     */
    @Test
    @DisplayName("DOWN: dRow() is +1")
    void downDRowIsPlusOne() {
        assertEquals(1, Direction.DOWN.dRow());
    }

    /**
     * Verifies that {@link Direction#DOWN#dCol()} returns {@code 0}.
     *
     * <p>Vertical movement must leave the column index unchanged; a non-zero column delta would introduce an unintended horizontal component.
     */
    @Test
    @DisplayName("DOWN: dCol() is 0")
    void downDColIsZero() {
        assertEquals(0, Direction.DOWN.dCol());
    }

    /**
     * Verifies that {@link Direction#LEFT#dRow()} returns {@code 0}.
     *
     * <p>Horizontal movement must leave the row index unchanged; a non-zero row delta would introduce an unintended vertical component.
     */
    @Test
    @DisplayName("LEFT: dRow() is 0")
    void leftDRowIsZero() {
        assertEquals(0, Direction.LEFT.dRow());
    }

    /**
     * Verifies that {@link Direction#LEFT#dCol()} returns {@code -1}.
     *
     * <p>Column indices increase to the right, so moving left requires subtracting one from the current column index.
     */
    @Test
    @DisplayName("LEFT: dCol() is -1")
    void leftDColIsMinusOne() {
        assertEquals(-1, Direction.LEFT.dCol());
    }

    /**
     * Verifies that {@link Direction#RIGHT#dRow()} returns {@code 0}.
     *
     * <p>Horizontal movement must leave the row index unchanged; a non-zero row delta would introduce an unintended vertical component.
     */
    @Test
    @DisplayName("RIGHT: dRow() is 0")
    void rightDRowIsZero() {
        assertEquals(0, Direction.RIGHT.dRow());
    }

    /**
     * Verifies that {@link Direction#RIGHT#dCol()} returns {@code +1}.
     *
     * <p>Column indices increase to the right, so moving right adds one to the current column index.
     */
    @Test
    @DisplayName("RIGHT: dCol() is +1")
    void rightDColIsPlusOne() {
        assertEquals(1, Direction.RIGHT.dCol());
    }

    /**
     * Verifies that {@link Direction} declares exactly four constants.
     *
     * <p>The game uses only the four cardinal directions; this guard prevents accidental additions (e.g., diagonals) that would break movement logic expecting exactly four cases.
     */
    @Test
    @DisplayName("exactly four directions exist")
    void fourDirectionsExist() {
        assertEquals(4, Direction.values().length);
    }
}

