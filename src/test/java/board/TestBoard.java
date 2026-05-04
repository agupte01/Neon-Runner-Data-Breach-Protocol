package board;

import enums.CellType;
import tiles.Cell;
import tiles.MapSite;
import tiles.Wall;

// A customizable board intended for isolated unit testing
public class TestBoard extends Board {

    private static final int SIZE = 10;

    public TestBoard() {
        super(SIZE, SIZE);
    }

    public TestBoard(int rows, int cols) {
        super(rows, cols);
    }

    // Overrides standard level generation to provide a predictable blank slate
    @Override
    protected void buildMap() {
        // Fill the entire grid with empty cells first
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                grid[r][c] = new Cell(CellType.EMPTY);

        // Enclose the perimeter with walls to prevent out-of-bounds movement during tests
        for (int r = 0; r < rows; r++) {
            grid[r][0]        = new Wall();
            grid[r][cols - 1] = new Wall();
        }
        for (int c = 0; c < cols; c++) {
            grid[0][c]        = new Wall();
            grid[rows - 1][c] = new Wall();
        }
    }

    // Utility methods to manually inject specific cell scenarios for test cases
    public void setTestCell(int r, int c, CellType type) {
        grid[r][c] = new Cell(type);
    }

    public void setTestCell(int r, int c, CellType type, int value) {
        grid[r][c] = new Cell(type, value);
    }

    public void setTestTile(int r, int c, MapSite tile) {
        grid[r][c] = tile;
    }
}