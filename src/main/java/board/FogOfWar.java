package board;

import board.Board;
import enums.CellType;

import java.util.Arrays;

/**
 * Maintains "fog-of-war" exploration state for a {@link Board}.
 *
 * <p>The fog-of-war system distinguishes between:
 * <ul>
 *   <li><b>Explored</b> cells: the player has seen them at least once</li>
 *   <li><b>Unexplored</b> cells: the player has never seen them</li>
 * </ul>
 *
 * <p>Whenever the player moves, {@link #reveal(int, int, Board)} is called to mark
 * nearby cells as explored within a circular radius around the player's current position.
 * The renderer can then draw unexplored cells as a dark overlay, creating a minimap/vision effect.</p>
 *
 * <p><b>Vision radius rules:</b>
 * <ul>
 *   <li>Normal tiles: {@link #VISION_RADIUS}</li>
 *   <li>Standing on a {@link CellType#FOG_ZONE} tile: {@link #FOG_ZONE_RADIUS} (reduced visibility)</li>
 * </ul>
 *
 * <p><b>Note:</b> Exploration is persistent during a run: once a cell becomes explored, it stays explored
 * until {@link #reset()} is called (typically on restart).</p>
 */
public class FogOfWar {

    /** Default reveal radius (in grid cells) while standing on non-fog tiles. */
    public static final int VISION_RADIUS = 8;

    /** Reduced reveal radius (in grid cells) while standing on {@link CellType#FOG_ZONE}. */
    public static final int FOG_ZONE_RADIUS = 5;

    /**
     * Explored-state grid. {@code explored[r][c] == true} means the cell has been seen at least once.
     */
    private final boolean[][] explored;

    /** Cached board dimensions for bounds checking. */
    private final int rows;
    private final int cols;

    /**
     * Creates a fog-of-war tracker for a board of the given size.
     *
     * @param rows number of rows in the board (commonly {@link Board#BOARD_ROWS})
     * @param cols number of columns in the board (commonly {@link Board#BOARD_COLS})
     */
    public FogOfWar(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
        this.explored = new boolean[rows][cols];
    }

    /**
     * Reveals (marks as explored) all cells within a circular radius of the provided center coordinate.
     *
     * <p>Radius depends on the tile the player is currently standing on:
     * standing on {@link CellType#FOG_ZONE} reduces visibility.</p>
     *
     * <p><b>Reveal shape:</b> This uses a circular distance check ({@code dr^2 + dc^2 <= r^2}),
     * not raycasting and not Manhattan distance.</p>
     *
     * <p>Typically called:
     * <ul>
     *   <li>once at game start (to reveal the spawn area)</li>
     *   <li>after every successful player move</li>
     * </ul>
     *
     * @param centerR player row position (center of reveal)
     * @param centerC player column position (center of reveal)
     * @param board   active board instance (used to detect {@link CellType#FOG_ZONE})
     */
    public void reveal(int centerR, int centerC, Board board) {
        // Determine whether the player is currently standing inside a fog zone.
        boolean inFogZone =
                board.inBounds(centerR, centerC) &&
                board.getCell(centerR, centerC).getCellType() == CellType.FOG_ZONE;

        // Pick the vision radius based on the current tile type.
        int radius = inFogZone ? FOG_ZONE_RADIUS : VISION_RADIUS;

        // Reveal all cells inside the circular radius around (centerR, centerC).
        for (int dr = -radius; dr <= radius; dr++) {
            for (int dc = -radius; dc <= radius; dc++) {
                // Circular reveal check.
                if (dr * dr + dc * dc <= radius * radius) {
                    int nr = centerR + dr;
                    int nc = centerC + dc;

                    // Bounds check: only mark valid coordinates.
                    if (nr >= 0 && nr < rows && nc >= 0 && nc < cols) {
                        explored[nr][nc] = true;
                    }
                }
            }
        }
    }

    /**
     * Checks whether a cell has been explored (seen at least once).
     *
     * <p>Commonly used by rendering/minimap logic to decide whether to draw:
     * <ul>
     *   <li>the full tile sprite (explored)</li>
     *   <li>a dark overlay or hidden state (unexplored)</li>
     * </ul>
     *
     * @param r row index
     * @param c column index
     * @return true if (r, c) has been revealed previously
     */
    public boolean isExplored(int r, int c) {
        return explored[r][c];
    }

    /**
     * Clears all exploration state.
     *
     * <p>After calling this, all cells become "unexplored" again until revealed.
     * Typically used when restarting the game/run.</p>
     */
    public void reset() {
        for (boolean[] row : explored) {
            Arrays.fill(row, false);
        }
    }
}