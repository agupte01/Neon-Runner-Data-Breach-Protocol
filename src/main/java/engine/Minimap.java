package engine;

import board.Board;
import board.FogOfWar;
import characters.Echo7;
import characters.PhantomDrone;
import characters.SentinelAI;
import characters.TrackerSwarm;
import enums.CellType;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;

/**
 * Utility class responsible for rendering the minimap overlay within the game panel.
 *
 * <p>The minimap provides a scaled-down representation of the game board and displays
 * only areas that have been explored by the player through the {@link FogOfWar} system.
 * Each visible cell is colour-coded based on its {@link CellType}. The minimap also
 * visualizes entities such as enemies and the player.</p>
 *
 * <p>The following entities are rendered on the minimap:
 * <ul>
 *     <li>{@link SentinelAI} enemies (red dots)</li>
 *     <li>{@link PhantomDrone} enemies (yellow dots)</li>
 *     <li>{@link TrackerSwarm} enemies (purple dots)</li>
 *     <li>The player {@link Echo7} (cyan dot)</li>
 * </ul>
 *
 * <p>This class is implemented as a static utility and cannot be instantiated.</p>
 */
public class Minimap {

    /** Width of the minimap in pixels. */
    private static final int MAP_W = 192;

    /** Height of the minimap in pixels. */
    private static final int MAP_H = 108;

    /** Margin between the minimap and the edge of the game panel in pixels. */
    private static final int MARGIN = 8;

    /**
     * Private constructor to prevent instantiation.
     */
    private Minimap() {}

    /**
     * Draws the minimap inside an explicitly provided rectangle.
     *
     * @param g2d the graphics context used for rendering
     * @param engine the active {@link GameEngine} instance providing game state
     * @param ox left edge of the minimap area in pixels
     * @param oy top edge of the minimap area in pixels
     * @param w of the minimap area in pixels
     * @param h h of the minimap area in pixels
     */
    public static void drawInRect(Graphics2D g2d, GameEngine engine, int ox, int oy, int w, int h) {
        Board board = engine.getBoard();
        FogOfWar fog = engine.getFog();
        Echo7 player = engine.getPlayer();

        int rows = board.getRows();
        int cols = board.getCols();

        float cw = (float) w / cols;
        float ch = (float) h / rows;

        g2d.setColor(new Color(2, 8, 16, 220));
        g2d.fillRoundRect(ox - 2, oy - 2, w + 4, h + 4, 6, 6);

        g2d.setColor(new Color(0, 80, 100, 140));
        g2d.drawRoundRect(ox - 2, oy - 2, w + 4, h + 4, 6, 6);

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {

                int px = ox + (int) (c * cw);
                int py = oy + (int) (r * ch);
                int pw = Math.max(1, (int) cw);
                int ph = Math.max(1, (int) ch);

                if (!fog.isExplored(r, c)) {
                    g2d.setColor(new Color(0, 0, 0, 200));
                    g2d.fillRect(px, py, pw, ph);
                    continue;
                }

                g2d.setColor(colourForType(board.getCell(r, c).getCellType()));
                g2d.fillRect(px, py, pw, ph);
            }
        }

        for (SentinelAI s : engine.getSentinels()) {
            if (!fog.isExplored(s.getRow(), s.getCol())) continue;

            int px = ox + (int) (s.getCol() * cw);
            int py = oy + (int) (s.getRow() * ch);

            g2d.setColor(new Color(255, 40, 40, 200));
            g2d.fillOval(px, py, Math.max(2, (int) cw + 1), Math.max(2, (int) ch + 1));
        }

        for (PhantomDrone d : engine.getDrones()) {
            if (!fog.isExplored(d.getRow(), d.getCol())) continue;

            int px = ox + (int) (d.getCol() * cw);
            int py = oy + (int) (d.getRow() * ch);

            g2d.setColor(new Color(230, 210, 0, 200));
            g2d.fillOval(px, py, Math.max(2, (int) cw + 1), Math.max(2, (int) ch + 1));
        }

        for (TrackerSwarm sw : engine.getSwarms()) {
            if (!fog.isExplored(sw.getRow(), sw.getCol())) continue;

            int px = ox + (int) (sw.getCol() * cw);
            int py = oy + (int) (sw.getRow() * ch);

            g2d.setColor(new Color(180, 0, 220, 200));
            g2d.fillOval(px, py, Math.max(2, (int) cw + 1), Math.max(2, (int) ch + 1));
        }

        g2d.setColor(new Color(0, 245, 255));

        int ppx = ox + (int) (player.getCol() * cw);
        int ppy = oy + (int) (player.getRow() * ch);

        g2d.fillOval(ppx - 1, ppy - 1, Math.max(3, (int) cw + 2), Math.max(3, (int) ch + 2));

        g2d.setFont(new Font("Monospaced", Font.BOLD, 7));
        g2d.setColor(new Color(0, 180, 200, 180));
        g2d.drawString("MINIMAP", ox, oy - 2);
    }

    /**
     * Maps a {@link CellType} to the corresponding colour used on the minimap.
     *
     * <p>This method centralizes the visual representation of board tiles within
     * the minimap. When new tile types are introduced, their colours should be
     * added here.</p>
     *
     * @param t the {@link CellType} associated with a board cell
     * @return the colour used to represent the cell on the minimap
     */
    private static Color colourForType(CellType t) {

        switch (t) {

            case WALL:           return new Color(20, 50, 80);
            case BARRIER:        return new Color(12, 30, 50);
            case START:          return new Color(0, 100, 200);
            case EXIT:           return new Color(0, 180, 80);
            case DATA_FRAGMENT:  return new Color(0, 200, 220);
            case ENCRYPTION_KEY: return new Color(255, 200, 0);
            case QUANTUM_PROC:   return new Color(180, 0, 255);
            case CORRUPTED_NODE: return new Color(200, 0, 0);
            case FIREWALL_TRAP:  return new Color(220, 60, 0);
            case KEYCARD_RED:    return new Color(255, 60, 60);
            case KEYCARD_GREEN:  return new Color(60, 255, 60);
            case KEYCARD_BLUE:   return new Color(60, 120, 255);
            case DOOR_RED:       return new Color(180, 0, 0);
            case DOOR_GREEN:     return new Color(0, 140, 0);
            case DOOR_BLUE:      return new Color(0, 0, 180);
            case TELEPORT_A:     return new Color(0, 240, 240);
            case TELEPORT_B:     return new Color(240, 0, 240);
            case TELEPORT_C:     return new Color(255, 160, 0);
            case SAFE_HAVEN:     return new Color(0, 100, 60);
            case FOG_ZONE:       return new Color(20, 35, 50);
            case ACCEL_RIGHT:
            case ACCEL_LEFT:
            case ACCEL_DOWN:
            case ACCEL_UP:       return new Color(0, 180, 120);
            case ONE_WAY_RIGHT:
            case ONE_WAY_LEFT:
            case ONE_WAY_DOWN:
            case ONE_WAY_UP:     return new Color(40, 100, 200);
            case SEC_TOKEN:      return new Color(0, 200, 120);
            case OVERRIDE_CODE:  return new Color(255, 140, 0);
            case AMMO_PACK:      return new Color(255, 180, 0);
            case MEDKIT:         return new Color(255, 0, 80);
            case DESTRUCTIBLE:   return new Color(180, 100, 0);

            default:             return new Color(8, 16, 26);
        }
    }
}
