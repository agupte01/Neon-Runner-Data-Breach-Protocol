package engine;

import board.Board;
import board.FogOfWar;
import characters.Echo7;
import characters.PhantomDrone;
import characters.TrackerSwarm;
import characters.SentinelAI;
import enums.CellType;
import tiles.MapSite;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.List;
import java.util.Set;
import javax.swing.JPanel;

/**
 * The Swing game panel: rendering, scrolling viewport, input routing.
 *
 * <p>This class owns the repaint timer (60 fps) and routes key events to
 * {@link GameEngine}. It is purely a view/controller — no game logic lives here.</p>
 *
 * <p>Rendering layers (in paint order):
 * HUD bar (top strip), right-hand sidebar (stats, controls, minimap),
 * board tiles (full 48x36 board at native cell size), sentinel path overlay (debug),
 * fog-of-war overlay and vignette, entities, EMP flash, and win/lose/pause overlays.</p>
 *
 * <p>The full 48x36 board is always rendered — there is no scrolling viewport.
 * A fixed-width sidebar sits to the right of the board and shows live stats,
 * key bindings, and the minimap.</p>
 *
 * <p>Controls: arrow keys or WASD move ECHO-7; SPACE fires EMP; SHIFT sprints;
 * E dashes; Q activates ghost mode; Z toggles shield; F toggles fog debug;
 * R restarts; P or ESC pauses.</p>
 */
public class GamePanel extends JPanel implements KeyListener {

    private final GameEngine engine;
    private javax.swing.Timer repaintTimer;

    /** Callback invoked when the player selects "Main Menu" from the pause screen. */
    private Runnable onMainMenu;

    /** Sets the callback for returning to the main menu from the pause screen. */
    public void setOnMainMenu(Runnable r) { this.onMainMenu = r; }

    /** When true, fog overlay is disabled (debug mode, toggled with F). */
    private boolean debugFog = false;

    /** When true, the game is paused — input is blocked and pause overlay shown. */
    private boolean paused = false;

    /** Difficulty selected at menu — stored for display on pause screen. */
    private DifficultyConfig difficulty = DifficultyConfig.STANDARD;

    /** Number of board columns visible in the viewport. */
    private static final int VIEW_COLS = 40;

    /** Number of board rows visible in the viewport. */
    private static final int VIEW_ROWS = 30;

    /** Alias for Board.CELL_SIZE — pixels per grid cell. */
    private static final int CS = Board.CELL_SIZE;

    /** Height of the HUD bar above the viewport (pixels). */
    private static final int HUD_H = 40;

    /** Width of the right-hand stats, controls, and minimap sidebar in pixels. */
    private static final int SIDEBAR_W = 210;

    private static final Color BG           = new Color(  3,   8,  14);
    private static final Color WALL_C       = new Color( 18,  38,  58);
    private static final Color WALL_BORDER  = new Color( 28,  62,  95);
    private static final Color BARRIER_C    = new Color( 10,  24,  40);
    private static final Color EMPTY_C      = new Color(  6,  13,  22);
    private static final Color GRID_LINE    = new Color( 12,  24,  38,  70);
    private static final Color FRAG_C       = new Color(  0, 220, 180, 220);
    private static final Color KEY_C        = new Color(255, 200,   0, 230);
    private static final Color QUANTUM_C    = new Color(200,   0, 255, 220);
    private static final Color CORRUPTED_C  = new Color(220,  30,  30, 220);
    private static final Color FIREWALL_C   = new Color(255,  80,   0, 220);
    private static final Color EXIT_C       = new Color(  0, 255, 100, 200);
    private static final Color START_C      = new Color( 80, 180, 255, 180);
    private static final Color SAFE_C       = new Color(  0,  80,  50,  80);
    private static final Color HUD_BG       = new Color(  3,   8,  16, 230);
    private static final Color CYAN         = new Color(  0, 245, 255);
    private static final Color RED          = new Color(255,  34,  34);
    private static final Color GREEN        = new Color(  0, 220, 100);

    /**
     * Constructs the game panel, initialises the {@link GameEngine}, and sizes
     * the preferred area to fit the full 48x36 board plus the right sidebar.
     */
    public GamePanel() {
        engine = new GameEngine();
        setPreferredSize(new Dimension(Board.BOARD_COLS * CS + SIDEBAR_W, Board.BOARD_ROWS * CS + HUD_H));
        setBackground(BG);
        setFocusable(true);
        addKeyListener(this);
    }

    /** Stores the chosen difficulty for display in the pause overlay. */
    public void setDifficulty(DifficultyConfig d) { this.difficulty = d; engine.setDifficulty(d); }

    /** Starts the 60-fps repaint timer. Call once after the frame is visible. */
    public void startGame() {
        repaintTimer = new javax.swing.Timer(16, e -> repaint());
        repaintTimer.start();
    }

    /**
     * Returns the pixel size of one board cell.
     * The preferred panel size is set to fit the full board at native resolution,
     * so no scaling is applied.
     */
    private int cellSize() {
        return CS;
    }

    /**
     * Returns the dynamic sidebar width, always filling from the board's right
     * edge to the panel's right edge so no gap appears between them.
     * The result is clamped to a minimum of {@link #SIDEBAR_W} pixels.
     */
    private int sidebarWidth() {
        int cs = cellSize();
        int boardW = Board.BOARD_COLS * cs;
        return Math.max(SIDEBAR_W, getWidth() - boardW);
    }

    /**
     * Always returns 0 — the full board is rendered from row 0;
     * there is no scrolling viewport in this version.
     */
    private int viewStartRow() { return 0; }

    /**
     * Always returns 0 — the full board is rendered from column 0;
     * there is no scrolling viewport in this version.
     */
    private int viewStartCol() { return 0; }

    /**
     * Renders all game layers in order: HUD, sidebar, board tiles, sentinel paths,
     * fog overlay, entities, EMP flash, end-game overlays, and the pause overlay.
     *
     * @param g the graphics context provided by Swing
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,      RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int cs  = cellSize();   // dynamic cell size: fits full 48x36 board
        int vsr = 0;
        int vsc = 0;

        // 1. HUD bar (top strip)
        drawHUD(g2d);

        // 2. Right sidebar (stats + controls + minimap)
        drawSidebar(g2d, cs);

        // Translate so board area starts below HUD
        g2d.translate(0, HUD_H);

        // 3. Board tiles (full board, dynamically scaled)
        drawBoard(g2d, vsr, vsc, cs);

        // 4. Sentinel path overlay
        drawSentinelPaths(g2d, vsr, vsc, cs);

        // 5. Fog overlay + vignette
        drawFogOverlay(g2d, vsr, vsc, cs);

        // 6. Entities
        drawEntities(g2d, vsr, vsc, cs);

        // 7. EMP shot flash
        drawEmpFlash(g2d, vsr, vsc, cs);

        g2d.translate(0, -HUD_H);

        // 8. End-game overlays
        if (engine.getState() == GameEngine.State.WIN)  drawWinOverlay(g2d);
        if (engine.getState() == GameEngine.State.LOSE) drawLoseOverlay(g2d);

        // 9. Pause overlay
        if (paused) drawPauseOverlay(g2d);
    }

    /**
     * Renders every cell on the full board at the given cell size.
     *
     * @param g2d graphics context (translated so row 0 is at the top of the viewport)
     * @param vsr viewport start row (always 0 in this version)
     * @param vsc viewport start column (always 0 in this version)
     * @param cs  pixel size of one board cell
     */
    private void drawBoard(Graphics2D g2d, int vsr, int vsc, int cs) {
        Board board = engine.getBoard();
        long  time  = System.currentTimeMillis();

        for (int r = 0; r < board.getRows(); r++) {
            for (int c = 0; c < board.getCols(); c++) {
                int     px   = c * cs;
                int     py   = r * cs;
                MapSite cell = board.getCell(r, c);
                drawCell(g2d, cell, px, py, r, c, time, cs);
            }
        }
    }

    /**
     * Draws a single board cell at screen position (px, py).
     * Each CellType has its own visual treatment.
     * Add a new case here when a new CellType is introduced for a future level.
     *
     * @param g2d  graphics context
     * @param cell the tile to render
     * @param px   screen x position in pixels
     * @param py   screen y position in pixels
     * @param r    board row of this cell
     * @param c    board column of this cell
     * @param time current time in milliseconds, used for animations
     * @param cs   pixel size of one board cell
     */
    private void drawCell(Graphics2D g2d, MapSite cell, int px, int py,
                          int r, int c, long time, int cs) {
        switch (cell.getCellType()) {

            case WALL:
                g2d.setColor(WALL_C);
                g2d.fillRect(px, py, cs, cs);
                g2d.setColor(WALL_BORDER);
                g2d.drawRect(px, py, cs, cs);
                // Subtle circuit-line detail on every 4th wall tile
                if ((r + c) % 4 == 0) {
                    g2d.setColor(new Color(30, 60, 90, 40));
                    g2d.drawLine(px, py + cs / 2, px + cs, py + cs / 2);
                }
                break;

            case BARRIER:
                g2d.setColor(BARRIER_C);
                g2d.fillRoundRect(px + 1, py + 1, cs - 2, cs - 2, 4, 4);
                g2d.setColor(new Color(20, 50, 80));
                g2d.drawRoundRect(px + 1, py + 1, cs - 2, cs - 2, 4, 4);
                break;

            case DESTRUCTIBLE:
                g2d.setColor(new Color(60, 35, 5));
                g2d.fillRect(px, py, cs, cs);
                g2d.setColor(new Color(180, 100, 0, 160));
                g2d.drawRect(px, py, cs, cs);
                g2d.setFont(new Font("Monospaced", Font.BOLD, 7));
                g2d.setColor(new Color(255, 140, 0, 180));
                g2d.drawString("\u2591", px + cs / 2 - 3, py + cs / 2 + 3);
                break;

            case DATA_FRAGMENT: {
                drawEmptyCell(g2d, px, py, cs);
                double rot = (time / 1200.0 * 90 * (r + 1) * (c + 1)) % 360;
                drawDiamond(g2d, px + cs / 2, py + cs / 2, 5, FRAG_C, rot);
                break;
            }

            case ENCRYPTION_KEY: {
                drawEmptyCell(g2d, px, py, cs);
                double rot2 = (time / 800.0 * 90) % 360;
                drawDiamond(g2d, px + cs / 2, py + cs / 2, 7, KEY_C, rot2);
                g2d.setColor(new Color(255, 200, 0, 35));
                g2d.fillOval(px + 2, py + 2, cs - 4, cs - 4);
                break;
            }

            case QUANTUM_PROC: {
                drawEmptyCell(g2d, px, py, cs);
                double pulse = Math.sin(time / 400.0) * 1 + 4;
                g2d.setColor(new Color(200, 0, 255, 150));
                g2d.fillOval((int)(px + cs / 2 - pulse), (int)(py + cs / 2 - pulse),
                             (int)(pulse * 2), (int)(pulse * 2));
                g2d.setColor(QUANTUM_C);
                g2d.drawOval(px + 2, py + 2, cs - 4, cs - 4);
                break;
            }

            case CORRUPTED_NODE:
                drawEmptyCell(g2d, px, py, cs);
                g2d.setColor(CORRUPTED_C);
                g2d.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2d.drawLine(px + 4, py + 4, px + cs - 4, py + cs - 4);
                g2d.drawLine(px + cs - 4, py + 4, px + 4, py + cs - 4);
                g2d.setStroke(new BasicStroke(1f));
                g2d.setFont(new Font("Monospaced", Font.BOLD, 6));
                g2d.setColor(new Color(255, 80, 80, 180));
                g2d.drawString("-25", px + 2, py + cs - 2);
                break;

            case FIREWALL_TRAP: {
                drawEmptyCell(g2d, px, py, cs);
                // Sync with actual damage phase from GameEngine (not just a visual timer)
                boolean lit = engine.isFirewallLit();
                g2d.setColor(lit ? FIREWALL_C : new Color(80, 20, 0, 100));
                g2d.fillRect(px, py + cs / 2 - 1, cs, 3);
                if (lit) {
                    // Bright warning pulse
                    g2d.setColor(new Color(255, 100, 0, 40));
                    g2d.fillRect(px, py, cs, cs);
                }
                g2d.setFont(new Font("Monospaced", Font.BOLD, 6));
                g2d.setColor(lit ? new Color(255, 120, 0, 220) : new Color(120, 50, 0, 120));
                g2d.drawString("-15", px + 2, py + cs - 2);
                break;
            }

            case KEYCARD_RED:
                drawKeycard(g2d, px, py, new Color(255, 60, 60, 200), new Color(255, 140, 140), cs);
                break;

            case KEYCARD_GREEN:
                drawKeycard(g2d, px, py, new Color(40, 220, 40, 200), new Color(140, 255, 140), cs);
                break;

            case KEYCARD_BLUE:
                drawKeycard(g2d, px, py, new Color(40, 100, 255, 200), new Color(140, 180, 255), cs);
                break;

            case DOOR_RED:
                drawDoor(g2d, px, py, new Color(200, 0, 0, 200), new Color(255, 80, 80), cs);
                break;

            case DOOR_GREEN:
                drawDoor(g2d, px, py, new Color(0, 160, 0, 200), new Color(80, 255, 80), cs);
                break;

            case DOOR_BLUE:
                drawDoor(g2d, px, py, new Color(0, 0, 200, 200), new Color(80, 140, 255), cs);
                break;

            case TELEPORT_A: {
                drawEmptyCell(g2d, px, py, cs);
                double p = Math.sin(time / 350.0) * 1 + 4;
                drawTeleport(g2d, px, py, p, new Color(0, 220, 220), new Color(0, 240, 240, 180), cs);
                break;
            }

            case TELEPORT_B: {
                drawEmptyCell(g2d, px, py, cs);
                double p = Math.sin(time / 350.0 + 1) * 1 + 4;
                drawTeleport(g2d, px, py, p, new Color(220, 0, 220), new Color(240, 0, 240, 180), cs);
                break;
            }

            case TELEPORT_C: {
                drawEmptyCell(g2d, px, py, cs);
                double p = Math.sin(time / 350.0 + 2) * 1 + 4;
                drawTeleport(g2d, px, py, p, new Color(255, 150, 0), new Color(255, 160, 0, 180), cs);
                break;
            }

            case ONE_WAY_RIGHT: case ONE_WAY_LEFT:
            case ONE_WAY_DOWN:  case ONE_WAY_UP: {
                drawEmptyCell(g2d, px, py, cs);
                g2d.setColor(new Color(40, 100, 220, 150));
                g2d.fillRect(px + 1, py + 1, cs - 2, cs - 2);
                String arrow = arrowFor(cell.getCellType());
                g2d.setFont(new Font("Monospaced", Font.BOLD, 10));
                g2d.setColor(new Color(100, 180, 255, 220));
                g2d.drawString(arrow, px + cs / 2 - 4, py + cs / 2 + 4);
                break;
            }

            case ACCEL_RIGHT: case ACCEL_LEFT:
            case ACCEL_DOWN:  case ACCEL_UP: {
                drawEmptyCell(g2d, px, py, cs);
                g2d.setColor(new Color(0, 180, 100, 120));
                g2d.fillRect(px + 1, py + 1, cs - 2, cs - 2);
                String arr2 = accelArrowFor(cell.getCellType());
                g2d.setFont(new Font("Monospaced", Font.BOLD, 9));
                g2d.setColor(new Color(0, 240, 140, 220));
                g2d.drawString(arr2, px + cs / 2 - 4, py + cs / 2 + 4);
                break;
            }

            case SAFE_HAVEN:
                g2d.setColor(SAFE_C);
                g2d.fillRect(px, py, cs, cs);
                g2d.setColor(new Color(0, 120, 80, 80));
                g2d.drawRect(px, py, cs, cs);
                break;

            case FOG_ZONE:
                g2d.setColor(new Color(12, 22, 38));
                g2d.fillRect(px, py, cs, cs);
                g2d.setColor(new Color(18, 32, 52, 60));
                g2d.drawRect(px, py, cs, cs);
                break;

            case SEC_TOKEN:
                drawEmptyCell(g2d, px, py, cs);
                g2d.setColor(new Color(0, 200, 120, 180));
                g2d.drawOval(px + 3, py + 3, cs - 6, cs - 6);
                g2d.fillOval(px + 6, py + 6, cs - 12, cs - 12);
                break;

            case OVERRIDE_CODE:
                drawEmptyCell(g2d, px, py, cs);
                g2d.setColor(new Color(255, 140, 0, 180));
                g2d.setFont(new Font("Monospaced", Font.BOLD, 9));
                g2d.drawString("\u26A1", px + cs / 2 - 5, py + cs / 2 + 4);
                break;

            case AMMO_PACK:
                drawEmptyCell(g2d, px, py, cs);
                g2d.setColor(new Color(255, 180, 0, 180));
                g2d.setFont(new Font("Monospaced", Font.BOLD, 8));
                g2d.drawString("AM", px + 2, py + cs / 2 + 3);
                break;

            case MEDKIT:
                drawEmptyCell(g2d, px, py, cs);
                g2d.setColor(new Color(255, 0, 80, 200));
                g2d.fillRoundRect(px + 3, py + 3, cs - 6, cs - 6, 4, 4);
                g2d.setColor(Color.WHITE);
                g2d.setFont(new Font("Monospaced", Font.BOLD, 9));
                g2d.drawString("+", px + cs / 2 - 3, py + cs / 2 + 4);
                break;

            case START:
                g2d.setColor(new Color(0, 25, 55));
                g2d.fillRect(px, py, cs, cs);
                g2d.setColor(START_C);
                g2d.drawRect(px, py, cs, cs);
                g2d.setFont(new Font("Monospaced", Font.BOLD, 6));
                g2d.drawString("SRT", px + 2, py + cs / 2 + 2);
                break;

            case EXIT: {
                g2d.setColor(new Color(0, 50, 25));
                g2d.fillRect(px, py, cs, cs);
                g2d.setColor(EXIT_C);
                g2d.drawRect(px, py, cs, cs);
                double exitP = Math.sin(time / 400.0) * 2 + 4;
                g2d.setColor(new Color(0, 255, 100, 40));
                g2d.fillOval((int)(px + cs / 2 - exitP), (int)(py + cs / 2 - exitP),
                             (int)(exitP * 2), (int)(exitP * 2));
                g2d.setFont(new Font("Monospaced", Font.BOLD, 6));
                g2d.setColor(EXIT_C);
                g2d.drawString("EXIT", px + 1, py + cs / 2 + 2);
                break;
            }

            default:
                drawEmptyCell(g2d, px, py, cs);
                break;
        }
    }

    /**
     * Fills a cell with the default empty floor colour and draws a faint grid line border.
     *
     * @param g2d graphics context
     * @param px  screen x position in pixels
     * @param py  screen y position in pixels
     * @param cs  pixel size of one board cell
     */
    private void drawEmptyCell(Graphics2D g2d, int px, int py, int cs) {
        g2d.setColor(EMPTY_C);
        g2d.fillRect(px, py, cs, cs);
        g2d.setColor(GRID_LINE);
        g2d.drawRect(px, py, cs, cs);
    }

    /**
     * Draws a keycard tile: an empty floor background with a small rounded rectangle
     * in the given colours and a "KEY" label.
     *
     * @param g2d    graphics context
     * @param px     screen x position in pixels
     * @param py     screen y position in pixels
     * @param fill   fill colour of the keycard body
     * @param border border colour of the keycard body
     * @param cs     pixel size of one board cell
     */
    private void drawKeycard(Graphics2D g2d, int px, int py, Color fill, Color border, int cs) {
        drawEmptyCell(g2d, px, py, cs);
        g2d.setColor(fill);
        g2d.fillRoundRect(px + 3, py + 4, cs - 6, cs - 8, 3, 3);
        g2d.setColor(border);
        g2d.drawRoundRect(px + 3, py + 4, cs - 6, cs - 8, 3, 3);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 5));
        g2d.setColor(Color.WHITE);
        g2d.drawString("KEY", px + 3, py + cs / 2 + 2);
    }

    /**
     * Draws a coloured locked door tile with a thick border and a door symbol.
     *
     * @param g2d    graphics context
     * @param px     screen x position in pixels
     * @param py     screen y position in pixels
     * @param fill   fill colour of the door
     * @param border border colour of the door
     * @param cs     pixel size of one board cell
     */
    private void drawDoor(Graphics2D g2d, int px, int py, Color fill, Color border, int cs) {
        g2d.setColor(fill);
        g2d.fillRect(px, py, cs, cs);
        g2d.setColor(border);
        g2d.setStroke(new BasicStroke(2f));
        g2d.drawRect(px + 1, py + 1, cs - 2, cs - 2);
        g2d.setStroke(new BasicStroke(1f));
        g2d.setColor(new Color(255, 255, 255, 160));
        g2d.setFont(new Font("Monospaced", Font.BOLD, 8));
        g2d.drawString("\u25AE", px + cs / 2 - 4, py + cs / 2 + 3);
    }

    /**
     * Draws an animated teleport tile: a pulsing filled oval and a ring outline.
     *
     * @param g2d  graphics context
     * @param px   screen x position in pixels
     * @param py   screen y position in pixels
     * @param p    current pulse radius derived from a sine wave
     * @param fill fill colour of the inner pulsing oval
     * @param ring colour of the outer ring outline
     * @param cs   pixel size of one board cell
     */
    private void drawTeleport(Graphics2D g2d, int px, int py,
                              double p, Color fill, Color ring, int cs) {
        int alpha = (int)(80 + p * 10);
        g2d.setColor(new Color(fill.getRed(), fill.getGreen(), fill.getBlue(), alpha));
        g2d.fillOval((int)(px + cs / 2 - p * 1.5), (int)(py + cs / 2 - p * 1.5),
                     (int)(p * 3), (int)(p * 3));
        g2d.setColor(ring);
        g2d.drawOval(px + 2, py + 2, cs - 4, cs - 4);
    }

    /**
     * Draws a rotating diamond (rhombus) shape centred at ({@code cx}, {@code cy}),
     * used to render data fragment and encryption key tiles.
     *
     * @param g2d    graphics context
     * @param cx     centre x in pixels
     * @param cy     centre y in pixels
     * @param r      half-width/height of the diamond in pixels
     * @param col    stroke and translucent fill colour
     * @param rotDeg current rotation angle in degrees
     */
    private void drawDiamond(Graphics2D g2d, int cx, int cy,
                             int r, Color col, double rotDeg) {
        Graphics2D gd = (Graphics2D) g2d.create();
        gd.translate(cx, cy);
        gd.rotate(Math.toRadians(rotDeg));
        int[] xp = {0, r, 0, -r};
        int[] yp = {-r, 0, r,  0};
        gd.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 40));
        gd.fillPolygon(xp, yp, 4);
        gd.setColor(col);
        gd.setStroke(new BasicStroke(1.2f));
        gd.drawPolygon(xp, yp, 4);
        gd.dispose();
    }

    /**
     * Returns the Unicode arrow character corresponding to a one-way tile direction.
     *
     * @param t the {@link CellType} of the one-way tile
     * @return a single arrow character: →, ←, ↓, or ↑
     */
    private String arrowFor(CellType t) {
        switch (t) {
            case ONE_WAY_RIGHT: return "\u2192";
            case ONE_WAY_LEFT:  return "\u2190";
            case ONE_WAY_DOWN:  return "\u2193";
            default:            return "\u2191";
        }
    }

    /**
     * Returns the Unicode arrow character corresponding to an accelerator tile direction.
     *
     * @param t the {@link CellType} of the accelerator tile
     * @return a double-arrow character indicating the boost direction: », «, ⬇, or ⬆
     */
    private String accelArrowFor(CellType t) {
        switch (t) {
            case ACCEL_RIGHT: return "\u00BB";
            case ACCEL_LEFT:  return "\u00AB";
            case ACCEL_DOWN:  return "\u2B07";
            default:          return "\u2B06";
        }
    }

    /**
     * Draws the fog-of-war overlay: unexplored cells are filled with a dark mask,
     * and a radial vignette softens the edge of ECHO-7's vision radius.
     * Does nothing when {@code debugFog} is true.
     *
     * @param g2d graphics context
     * @param vsr viewport start row (always 0)
     * @param vsc viewport start column (always 0)
     * @param cs  pixel size of one board cell
     */
    private void drawFogOverlay(Graphics2D g2d, int vsr, int vsc, int cs) {
        if (debugFog) return;

        FogOfWar fog   = engine.getFog();
        Board    board = engine.getBoard();

        // Dark fill over unexplored cells
        for (int r = 0; r < board.getRows(); r++) {
            for (int c = 0; c < board.getCols(); c++) {
                if (fog.isExplored(r, c)) continue;
                int px = c * cs;
                int py = r * cs;
                g2d.setColor(new Color(0, 0, 0, 210));
                g2d.fillRect(px, py, cs, cs);
            }
        }

        // Soft radial vignette at the edge of ECHO-7's vision radius
        Echo7 player    = engine.getPlayer();
        int   pScreenX  = player.getCol() * cs + cs / 2;
        int   pScreenY  = player.getRow() * cs + cs / 2;
        int   radius    = FogOfWar.VISION_RADIUS * cs;

        RadialGradientPaint vignette = new RadialGradientPaint(
            pScreenX, pScreenY, radius,
            new float[]{ 0.5f, 1.0f },
            new Color[]{ new Color(0, 0, 0, 0), new Color(0, 0, 0, 90) }
        );
        g2d.setPaint(vignette);
        g2d.fillRect(0, 0, Board.BOARD_COLS * cs, Board.BOARD_ROWS * cs);
        g2d.setPaint(null);
    }

    /**
     * Draws a faint dashed line along each {@link SentinelAI}'s last computed
     * A* path, for debugging purposes.
     *
     * @param g2d graphics context
     * @param vsr viewport start row (always 0)
     * @param vsc viewport start column (always 0)
     * @param cs  pixel size of one board cell
     */
    private void drawSentinelPaths(Graphics2D g2d, int vsr, int vsc, int cs) {
        for (SentinelAI s : engine.getSentinels()) {
            List<int[]> path = s.getLastPath();
            if (path.size() < 2) continue;

            g2d.setColor(new Color(255, 30, 30, 20));
            g2d.setStroke(new BasicStroke(
                0.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                1f, new float[]{2f, 4f}, 0f));

            for (int i = 1; i < path.size(); i++) {
                int r1 = path.get(i - 1)[0], c1 = path.get(i - 1)[1];
                int r2 = path.get(i)[0],     c2 = path.get(i)[1];
                int x1 = c1 * cs + cs / 2;
                int y1 = r1 * cs + cs / 2;
                int x2 = c2 * cs + cs / 2;
                int y2 = r2 * cs + cs / 2;
                if (x1 >= 0 && y1 >= 0 && x2 >= 0 && y2 >= 0)
                    g2d.drawLine(x1, y1, x2, y2);
            }
            g2d.setStroke(new BasicStroke(1f));
        }
    }

    /**
     * Renders all visible entities: {@link SentinelAI}, {@link PhantomDrone},
     * {@link TrackerSwarm}, and ECHO-7. Enemies hidden by fog are skipped
     * unless {@code debugFog} is active. ECHO-7 is always drawn last so it
     * appears on top of all other entities.
     *
     * @param g2d graphics context
     * @param vsr viewport start row (always 0)
     * @param vsc viewport start column (always 0)
     * @param cs  pixel size of one board cell
     */
    private void drawEntities(Graphics2D g2d, int vsr, int vsc, int cs) {
        FogOfWar fog = engine.getFog();

        // Sentinels
        for (SentinelAI s : engine.getSentinels()) {
            if (!fog.isExplored(s.getRow(), s.getCol()) && !debugFog) continue;
            Graphics2D gs = (Graphics2D) g2d.create();
            gs.translate(-(vsc * cs), -(vsr * cs));
            s.draw(gs, cs);
            gs.dispose();
        }

        // Phantom Drones
        for (PhantomDrone d : engine.getDrones()) {
            if (!fog.isExplored(d.getRow(), d.getCol()) && !debugFog) continue;
            Graphics2D gd = (Graphics2D) g2d.create();
            gd.translate(-(vsc * cs), -(vsr * cs));
            d.draw(gd, cs);
            gd.dispose();
        }

        // Tracker Swarms
        for (TrackerSwarm sw : engine.getSwarms()) {
            if (!fog.isExplored(sw.getRow(), sw.getCol()) && !debugFog) continue;
            Graphics2D gsw = (Graphics2D) g2d.create();
            gsw.translate(-(vsc * cs), -(vsr * cs));
            sw.draw(gsw, cs);
            gsw.dispose();
        }

        // ECHO-7 always on top
        Graphics2D gp = (Graphics2D) g2d.create();
        gp.translate(-(vsc * cs), -(vsr * cs));
        engine.getPlayer().draw(gp, cs);
        gp.dispose();
    }

    /**
     * Renders the right-hand sidebar that sits beside the board.
     *
     * <p>The sidebar is divided into three vertical regions: a stats block
     * (ECHO-7 status, fragment progress, time, ammo, keycards, active effects,
     * and ability cooldown pips), a controls reference, and the minimap anchored
     * to the bottom. Line spacing scales proportionally so the content fills the
     * available height regardless of window size.</p>
     *
     * @param g2d graphics context (panel coordinates, not translated)
     * @param cs  pixel size of one board cell
     */
    private void drawSidebar(Graphics2D g2d, int cs) {
        int pw  = getWidth();
        int ph  = getHeight();
        int sw  = sidebarWidth();
        int sx  = pw - sw;
        int pad = 8;
        int bw  = sw - pad * 2;

        Echo7        player = engine.getPlayer();
        CombatSystem combat = engine.getCombat();

        // Background fills full panel height
        int sideH = Math.max(ph, Board.BOARD_ROWS * CS + HUD_H);
        g2d.setColor(new Color(2, 8, 18, 230));
        g2d.fillRect(sx, 0, sw, sideH);
        g2d.setColor(new Color(0, 80, 100, 140));
        g2d.drawLine(sx, 0, sx, sideH);
        // Use actual panel height for content layout so minimap anchors to visible bottom
        ph = Math.max(ph, Board.BOARD_ROWS * CS + HUD_H);

        // Minimap proportional to board aspect: board is 48x36, so 4:3.
        int mmW   = bw;
        int mmH   = Math.min(160, mmW * 36 / 48);
        int mmY   = ph - pad - mmH;

        // Total content area between HUD and minimap
        int contentTop = HUD_H + pad;
        int contentBot = mmY - 10;

        // Scale line spacing so content fills available height.
        int contentH  = contentBot - contentTop;

        // Measure fixed content height at base line spacing
        int baseH = 15 + 16 + 17 + 16 + 17 + 16 + 16 + 13 + 5 + 13 + 28 + 10 + 10 + 13 + 9*12;
        // Scale line spacing proportionally, clamped to reasonable range
        float scale = Math.min(1.6f, Math.max(0.85f, (float) contentH / baseH));
        int ls = Math.round(scale);

        int y = contentTop;

        sideLabel(g2d, "[ ECHO-7 STATUS ]", sx + pad, y);
        y += Math.round(15 * scale);

        int score = player.getScore();
        sideKey(g2d, "SCORE", sx + pad, y);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.setColor(score >= 0 ? new Color(0, 245, 255) : new Color(255, 60, 60));
        g2d.drawString(String.format("%+d", score), sx + pad + 70, y);
        y += Math.round(16 * scale);

        int cf = engine.getBoard().getCollectedFragments();
        int tf = engine.getBoard().getTotalFragments();
        sideKey(g2d, "FRAGS", sx + pad, y);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.setColor(cf == tf ? new Color(0, 200, 110) : new Color(0, 245, 255));
        g2d.drawString(cf + "/" + tf, sx + pad + 70, y);
        g2d.setColor(new Color(0, 45, 45));
        g2d.fillRoundRect(sx + pad, y + 2, bw, 4, 2, 2);
        if (tf > 0) {
            g2d.setColor(cf == tf ? new Color(0, 230, 110) : new Color(0, 210, 170));
            g2d.fillRoundRect(sx + pad, y + 2, (int)(bw * cf / (float) tf), 4, 2, 2);
        }
        y += Math.round(17 * scale);

        long secs = engine.getElapsedMs() / 1000;
        sideKey(g2d, "TIME", sx + pad, y);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.setColor(new Color(80, 200, 255));
        g2d.drawString(String.format("%02d:%02d", secs / 60, secs % 60), sx + pad + 70, y);
        y += Math.round(16 * scale);

        int ammo = player.getAmmo();
        sideKey(g2d, "EMP", sx + pad, y);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.setColor(ammo > 5 ? new Color(255, 230, 0) :
                     ammo > 0 ? new Color(255, 150, 0) : new Color(255, 60, 60));
        g2d.drawString(ammo + "/" + Echo7.MAX_AMMO, sx + pad + 70, y);
        g2d.setColor(new Color(55, 45, 0));
        g2d.fillRoundRect(sx + pad, y + 2, bw, 4, 2, 2);
        g2d.setColor(new Color(255, 210, 0));
        g2d.fillRoundRect(sx + pad, y + 2, (int)(bw * ammo / (float) Echo7.MAX_AMMO), 4, 2, 2);
        y += Math.round(17 * scale);

        sideKey(g2d, "ENEMIES", sx + pad, y);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.setColor(new Color(255, 80, 80));
        g2d.drawString("×" + engine.getSentinels().size(), sx + pad + 80, y);
        y += Math.round(16 * scale);

        java.util.Set<CellType> kc = player.getKeycards();
        sideKey(g2d, "KEYS", sx + pad, y);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.setColor(kc.contains(CellType.KEYCARD_RED)   ? new Color(255, 90, 90)  : new Color(70, 25, 25));
        g2d.drawString("R", sx + pad + 50, y);
        g2d.setColor(kc.contains(CellType.KEYCARD_GREEN) ? new Color(90, 255, 90)  : new Color(25, 70, 25));
        g2d.drawString("G", sx + pad + 65, y);
        g2d.setColor(kc.contains(CellType.KEYCARD_BLUE)  ? new Color(90, 160, 255) : new Color(25, 25, 70));
        g2d.drawString("B", sx + pad + 80, y);
        y += Math.round(16 * scale);

        // Active effects
        int efx = sx + pad; boolean anyFx = false;
        g2d.setFont(new Font("Monospaced", Font.BOLD, 9));
        if (engine.getHeat().isRageMode()) {
            long t = System.currentTimeMillis();
            int a = (int)(Math.abs(Math.sin(t / 200.0)) * 180 + 75);
            g2d.setColor(new Color(255, 50, 50, Math.min(255, a)));
            g2d.drawString("RAGE!", efx, y); efx += 40; anyFx = true;
        }
        if (player.getFreezeTimer() > 0)  { g2d.setColor(new Color(0,210,255));   g2d.drawString("FRZ"+player.getFreezeTimer(), efx, y); efx+=36; anyFx=true; }
        if (player.getQuantumTimer() > 0) { g2d.setColor(new Color(210,60,255));  g2d.drawString("QNT"+player.getQuantumTimer(),efx, y); efx+=36; anyFx=true; }
        if (player.isGhostActive())       { g2d.setColor(new Color(210,210,255)); g2d.drawString("GHO"+player.getGhostTimer(),  efx, y); efx+=36; anyFx=true; }
        if (player.isShieldActive())      { g2d.setColor(new Color(0,245,255));   g2d.drawString("SHL", efx, y); efx+=30; anyFx=true; }
        if (player.getSecTokens() > 0)    { g2d.setColor(new Color(0,210,130));   g2d.drawString("TOK×"+player.getSecTokens(), efx, y); anyFx=true; }
        if (engine.isSafeHavenActive())   { g2d.setColor(new Color(60,210,90));   g2d.drawString("SAFE", efx, y); anyFx=true; }
        if (anyFx) y += Math.round(13 * scale);

        // Abilities section
        y += Math.round(5 * scale);
        sideLabel(g2d, "[ ABILITIES ]", sx + pad, y);
        y += Math.round(13 * scale);
        int pipW = (bw - 8) / 3;
        drawAbilityPip(g2d, sx + pad,              y, pipW, "SH", player.getSprintCooldown(), Echo7.SPRINT_COOLDOWN, new Color(255,255,0));
        drawAbilityPip(g2d, sx + pad + pipW + 4,   y, pipW, "DA", player.getDashCooldown(),   Echo7.DASH_COOLDOWN,   new Color(0,180,255));
        drawAbilityPip(g2d, sx + pad + (pipW+4)*2, y, pipW, "GH", player.getGhostCooldown(),  Echo7.GHOST_COOLDOWN,  new Color(200,200,255));
        y += Math.round(28 * scale);

        // Divider between abilities and controls
        g2d.setColor(new Color(0, 60, 80, 120));
        g2d.drawLine(sx + pad, y, sx + sw - pad, y);
        y += Math.round(10 * scale);

        // Controls section
        sideLabel(g2d, "[ CONTROLS ]", sx + pad, y);
        y += Math.round(13 * scale);
        String[][] ctrls = {
            {"WASD/ARROWS", "Move"},
            {"SPACE",       "Fire EMP"},
            {"SHIFT",       "Sprint"},
            {"E",           "Dash"},
            {"Q",           "Ghost"},
            {"Z",           "Shield"},
            {"P / ESC",     "Pause"},
            {"F",           "Fog debug"},
            {"R",           "Restart"},
        };
        int ctrlStep = Math.round(12 * scale);
        g2d.setFont(new Font("Monospaced", Font.PLAIN, 9));
        for (String[] row : ctrls) {
            g2d.setColor(new Color(0, 150, 170));
            g2d.drawString(row[0], sx + pad, y);
            g2d.setColor(new Color(160, 175, 185));
            g2d.drawString(row[1], sx + pad + 88, y);
            y += ctrlStep;
        }

        // Divider above minimap
        g2d.setColor(new Color(0, 60, 80, 120));
        g2d.drawLine(sx + pad, mmY - 6, sx + sw - pad, mmY - 6);

        // Minimap at bottom of sidebar
        Minimap.drawInRect(g2d, engine, sx + pad, mmY, mmW, mmH);
    }

    /**
     * Draws a section header label inside the sidebar using a small bold monospaced font.
     *
     * @param g2d  graphics context
     * @param text the label text to display
     * @param x    left edge in panel coordinates
     * @param y    baseline y in panel coordinates
     */
    private void sideLabel(Graphics2D g2d, String text, int x, int y) {
        g2d.setFont(new Font("Monospaced", Font.BOLD, 10));
        g2d.setColor(new Color(0, 180, 210, 180));
        g2d.drawString(text, x, y);
    }

    /**
     * Draws a stat key label inside the sidebar using a small bold monospaced font.
     *
     * @param g2d  graphics context
     * @param text the key name to display
     * @param x    left edge in panel coordinates
     * @param y    baseline y in panel coordinates
     */
    private void sideKey(Graphics2D g2d, String text, int x, int y) {
        g2d.setFont(new Font("Monospaced", Font.BOLD, 10));
        g2d.setColor(new Color(0, 150, 170));
        g2d.drawString(text, x, y);
    }

    /**
     * Draws the slim HUD bar at the top of the panel, showing the ECHO-7
     * title, game subtitle, and a pause hint centred over the board area.
     * All live stats are displayed in the sidebar rather than the HUD.
     *
     * @param g2d graphics context (panel coordinates)
     */
    private void drawHUD(Graphics2D g2d) {
        // Lean top bar: just title, game name, and pause hint.
        // All stats live in the right sidebar.
        int w = getWidth();
        g2d.setColor(HUD_BG);
        g2d.fillRect(0, 0, w, HUD_H);
        g2d.setColor(new Color(0, 80, 100, 140));
        g2d.drawLine(0, HUD_H - 1, w, HUD_H - 1);

        g2d.setFont(new Font("Monospaced", Font.BOLD, 14));
        g2d.setColor(new Color(0, 245, 255));
        g2d.drawString("ECHO-7", 8, 26);

        g2d.setFont(new Font("Monospaced", Font.PLAIN, 9));
        g2d.setColor(new Color(0, 130, 150));
        g2d.drawString("DATA BREACH PROTOCOL", 8, 38);

        g2d.setFont(new Font("Monospaced", Font.PLAIN, 10));
        g2d.setColor(new Color(60, 100, 120));
        String ph = "[ P ] PAUSE";
        g2d.drawString(ph, (w - sidebarWidth()) / 2 - g2d.getFontMetrics().stringWidth(ph) / 2, 26);
    }

    /**
     * Draws a compact ability cooldown indicator: a label, a thin progress
     * bar showing remaining cooldown, and a pulsing fill when the ability is ready.
     *
     * @param g2d      graphics context
     * @param x        left edge in panel coordinates
     * @param y        top edge in panel coordinates
     * @param barW     width of the cooldown bar in pixels
     * @param label    short ability label shown above the bar (e.g. "SH", "DA", "GH")
     * @param cooldown ticks remaining on cooldown; 0 means ready
     * @param maxCd    maximum cooldown ticks, used to calculate bar fill ratio
     * @param col      colour used when the ability is ready; dimmed when on cooldown
     */
    private void drawAbilityPip(Graphics2D g2d, int x, int y, int barW,
                                String label, int cooldown, int maxCd, Color col) {
        boolean ready = (cooldown == 0);
        Color activeCol = ready ? col : new Color(col.getRed(), col.getGreen(),
                                                   col.getBlue(), 80);

        // Label — bumped from 7 to 12
        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.setColor(activeCol);
        g2d.drawString(label, x, y + 10);

        // Background track
        g2d.setColor(new Color(20, 30, 40));
        g2d.fillRoundRect(x, y + 13, barW, 5, 2, 2);

        // Fill
        if (!ready) {
            float ratio = 1f - (float) cooldown / maxCd;
            g2d.setColor(activeCol);
            g2d.fillRoundRect(x, y + 13, (int)(barW * ratio), 5, 2, 2);
        } else {
            long t = System.currentTimeMillis();
            int pulse = (int)(Math.sin(t / 300.0) * 20 + 200);
            g2d.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(),
                                   Math.min(255, pulse)));
            g2d.fillRoundRect(x, y + 13, barW, 5, 2, 2);
        }

        // Cooldown tick count — bumped from 6 to 10
        if (!ready) {
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 10));
            g2d.setColor(new Color(120, 140, 160));
            g2d.drawString(String.valueOf(cooldown), x + barW + 2, y + 18);
        }
    }

    /**
     * Renders the pause overlay: a dimmed background, a centred box with the
     * current difficulty badge, menu options (resume, restart, main menu, quit),
     * and a two-column controls reference.
     *
     * @param g2d graphics context (panel coordinates)
     */
    private void drawPauseOverlay(Graphics2D g2d) {
        int w  = getWidth();
        int h  = getHeight();

        // Dim background
        g2d.setColor(new Color(0, 5, 12, 210));
        g2d.fillRect(0, 0, w, h);

        // Box centred over the board area (not the sidebar)
        int boardCx = (w - sidebarWidth()) / 2;
        int boxW = Math.min(560, w - sidebarWidth() - 40);
        int boxH = 420;
        int bx = boardCx - boxW / 2;
        int by = h / 2 - boxH / 2;
        g2d.setColor(new Color(6, 16, 28));
        g2d.fillRoundRect(bx, by, boxW, boxH, 12, 12);
        g2d.setColor(new Color(0, 140, 170));
        g2d.setStroke(new BasicStroke(2f));
        g2d.drawRoundRect(bx, by, boxW, boxH, 12, 12);
        g2d.setStroke(new BasicStroke(1f));

        // Title
        g2d.setFont(new Font("Monospaced", Font.BOLD, 28));
        drawGlowText(g2d, "PAUSED", boardCx, by + 46, new Color(0, 245, 255));

        // Difficulty badge
        Color dcol = diffColour(difficulty);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 12));
        g2d.setColor(new Color(dcol.getRed(), dcol.getGreen(), dcol.getBlue(), 180));
        String dlbl = "[ " + difficulty.label + " ]";
        FontMetrics fm = g2d.getFontMetrics();
        g2d.drawString(dlbl, boardCx - fm.stringWidth(dlbl) / 2, by + 68);

        // Separator
        g2d.setColor(new Color(0, 70, 90, 140));
        g2d.fillRect(bx + 20, by + 76, boxW - 40, 1);

        // Menu options
        int optY = by + 108;
        drawPauseOption(g2d, boardCx, optY,       "[ ESC / P ]", "RESUME",    new Color(0, 245, 255));
        drawPauseOption(g2d, boardCx, optY + 34,  "[ R ]",       "RESTART",   new Color(0, 220, 100));
        drawPauseOption(g2d, boardCx, optY + 68,  "[ M ]",       "MAIN MENU", new Color(255, 180, 40));
        drawPauseOption(g2d, boardCx, optY + 102, "[ Q ]",       "QUIT",      new Color(255, 60,  60));

        // Separator
        int secY = optY + 128;
        g2d.setColor(new Color(0, 70, 90, 140));
        g2d.fillRect(bx + 20, secY, boxW - 40, 1);

        // Controls header
        g2d.setFont(new Font("Monospaced", Font.BOLD, 11));
        g2d.setColor(new Color(50, 90, 110));
        String ctrlHdr = "CONTROLS";
        g2d.drawString(ctrlHdr, boardCx - g2d.getFontMetrics().stringWidth(ctrlHdr) / 2, secY + 16);

        // Two-column controls — columns relative to box, never overflow
        int pad  = bx + 24;
        int mid  = bx + boxW / 2 + 8;
        int keyW = 100;
        int cy2  = secY + 32;
        int gap  = 17;

        String[][] left = {
            {"WASD/ARROWS", "Move"},
            {"SPACE",       "Fire EMP"},
            {"SHIFT",       "Sprint (5pts, 3cd)"},
            {"E",           "Dash (25pts, 8cd)"},
        };
        String[][] right = {
            {"Q",     "Ghost (15-tick)"},
            {"Z",     "Shield toggle"},
            {"F",     "Fog debug"},
            {"P/ESC", "Pause/Resume"},
        };

        for (int i = 0; i < left.length; i++) {
            g2d.setFont(new Font("Monospaced", Font.BOLD, 11));
            g2d.setColor(new Color(0, 210, 230));
            g2d.drawString(left[i][0], pad, cy2 + i * gap);
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 11));
            g2d.setColor(new Color(140, 170, 185));
            g2d.drawString(left[i][1], pad + keyW, cy2 + i * gap);
        }
        for (int i = 0; i < right.length; i++) {
            g2d.setFont(new Font("Monospaced", Font.BOLD, 11));
            g2d.setColor(new Color(0, 210, 230));
            g2d.drawString(right[i][0], mid, cy2 + i * gap);
            g2d.setFont(new Font("Monospaced", Font.PLAIN, 11));
            g2d.setColor(new Color(140, 170, 185));
            g2d.drawString(right[i][1], mid + 56, cy2 + i * gap);
        }
    }
    /**
     * Draws a single pause-menu option as a key binding followed by its action label,
     * horizontally centred at {@code cx}.
     *
     * @param g2d   graphics context
     * @param cx    horizontal centre of the pause box in panel coordinates
     * @param y     baseline y position
     * @param key   key binding string shown in the accent colour (e.g. "[ R ]")
     * @param label action description shown in a lighter colour (e.g. "RESTART")
     * @param col   accent colour used for the key binding text
     */
    private void drawPauseOption(Graphics2D g2d, int cx, int y,
                                  String key, String label, Color col) {
        g2d.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2d.setColor(col);
        FontMetrics fm = g2d.getFontMetrics();
        int totalW = fm.stringWidth(key + "  " + label);
        g2d.drawString(key, cx - totalW / 2, y);
        g2d.setFont(new Font("Monospaced", Font.PLAIN, 13));
        g2d.setColor(new Color(180, 210, 220));
        g2d.drawString("  " + label, cx - totalW / 2 + g2d.getFontMetrics(
            new Font("Monospaced", Font.BOLD, 13)).stringWidth(key), y);
    }

    /**
     * Returns the accent colour used to display the given {@link DifficultyConfig}
     * label on the pause screen.
     *
     * @param d the active difficulty configuration
     * @return the colour associated with that difficulty
     */
    private Color diffColour(DifficultyConfig d) {
        switch (d) {
            case TRAINING:  return new Color( 60, 220, 100);
            case HARD:      return new Color(255, 160,  40);
            case NIGHTMARE: return new Color(255,  60,  60);
            default:        return new Color(  0, 245, 255);  // STANDARD
        }
    }

    /**
     * Renders the full-screen win overlay showing the player's rank, final
     * statistics, and a play-again or permadeath prompt.
     *
     * @param g2d graphics context (panel coordinates)
     */
    private void drawWinOverlay(Graphics2D g2d) {
        int w  = getWidth();
        int h  = getHeight();
        int cx = w / 2;

        // Dark green tint
        g2d.setColor(new Color(0, 40, 20, 200));
        g2d.fillRect(0, 0, w, h);

        g2d.setFont(new Font("Monospaced", Font.BOLD, 52));
        drawGlowText(g2d, "DATA EXTRACTED", cx, h / 2 - 145, EXIT_C);

        Echo7        player  = engine.getPlayer();
        CombatSystem combat  = engine.getCombat();
        Board        board   = engine.getBoard();
        int    finalScore    = player.getScore();
        int    totalKills    = combat.getTotalKills();
        int    stealthKills  = combat.getStealthKills();
        int    peakCombo     = combat.getPeakCombo();
        int    fragsCollected= board.getCollectedFragments();
        int    fragsTotal    = board.getTotalFragments();
        long   secs          = engine.getElapsedMs() / 1000;
        boolean perfectRun   = !player.hasScoreWentNegative();

        String rank = computeRank(finalScore, stealthKills, totalKills,
                                  fragsCollected, fragsTotal, secs, perfectRun);
        Color rankCol = rankColour(rank);

        g2d.setFont(new Font("Monospaced", Font.BOLD, 90));
        drawGlowText(g2d, rank, cx, h / 2 - 50, rankCol);
        g2d.setFont(new Font("Monospaced", Font.PLAIN, 15));
        g2d.setColor(new Color(rankCol.getRed(), rankCol.getGreen(), rankCol.getBlue(), 180));
        String rankLabel = rankDescription(rank);
        FontMetrics fm = g2d.getFontMetrics();
        g2d.drawString(rankLabel, cx - fm.stringWidth(rankLabel) / 2, h / 2 + 10);

        int statY   = h / 2 + 38;
        int lineH   = 24;
        int col1    = cx - 200;
        int col2    = cx + 20;

        g2d.setFont(new Font("Monospaced", Font.BOLD, 14));

        drawStatLine(g2d, "FINAL SCORE",  String.valueOf(finalScore),
                     col1, statY,         new Color(0, 245, 255));
        drawStatLine(g2d, "TIME",         String.format("%02d:%02d", secs / 60, secs % 60),
                     col2, statY,         new Color(80, 180, 255));
        statY += lineH;

        drawStatLine(g2d, "FRAGS",        fragsCollected + "/" + fragsTotal,
                     col1, statY,         new Color(0, 220, 180));
        drawStatLine(g2d, "ENEMIES DOWN", String.valueOf(totalKills),
                     col2, statY,         new Color(255, 80, 80));
        statY += lineH;

        drawStatLine(g2d, "STEALTH KILLS", String.valueOf(stealthKills),
                     col1, statY,          new Color(180, 100, 255));
        drawStatLine(g2d, "PEAK COMBO",   String.valueOf(peakCombo) + "×",
                     col2, statY,         new Color(255, 220, 0));
        statY += lineH;

        if (perfectRun) {
            g2d.setFont(new Font("Monospaced", Font.BOLD, 14));
            g2d.setColor(new Color(255, 215, 0));
            String pr = "★  PERFECT RUN  —  +200 PTS BONUS  ★";
            g2d.drawString(pr, cx - g2d.getFontMetrics().stringWidth(pr) / 2, statY + 4);
            statY += lineH;
        }

        g2d.setFont(new Font("Monospaced", Font.PLAIN, 15));
        if (difficulty.permadeath) {
            g2d.setColor(new Color(255, 200, 0));
            String pd = "PERMADEATH CLEAR  —  MAIN MENU  [ M ]";
            g2d.drawString(pd, cx - g2d.getFontMetrics().stringWidth(pd) / 2, statY + 22);
        } else {
            g2d.setColor(new Color(40, 140, 60));
            String again = "[ R ]  PLAY AGAIN";
            g2d.drawString(again, cx - g2d.getFontMetrics().stringWidth(again) / 2, statY + 22);
        }
    }

    /**
     * Renders the full-screen lose overlay showing the cause of failure,
     * end-of-run statistics, and a try-again or permadeath prompt.
     *
     * @param g2d graphics context (panel coordinates)
     */
    private void drawLoseOverlay(Graphics2D g2d) {
        int w  = getWidth();
        int h  = getHeight();
        int cx = w / 2;

        g2d.setColor(new Color(40, 0, 0, 200));
        g2d.fillRect(0, 0, w, h);

        g2d.setFont(new Font("Monospaced", Font.BOLD, 52));
        drawGlowText(g2d, "SYSTEM FAILURE", cx, h / 2 - 145, RED);

        GameEngine.LoseCause cause = engine.getLoseCause();
        String causeStr = (cause == GameEngine.LoseCause.SCORE_DEPLETED)
            ? "CAUSE:  SCORE DEPLETED"
            : (cause == GameEngine.LoseCause.TIMEOUT)
            ? "CAUSE:  EXTRACTION TIMEOUT"
            : "CAUSE:  ENEMY CONTACT";
        Color causeCol  = (cause == GameEngine.LoseCause.SCORE_DEPLETED)
            ? new Color(255, 180, 0)
            : (cause == GameEngine.LoseCause.TIMEOUT)
            ? new Color(255, 120, 40)
            : new Color(255, 60, 60);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 17));
        FontMetrics fm = g2d.getFontMetrics();
        g2d.setColor(causeCol);
        g2d.drawString(causeStr, cx - fm.stringWidth(causeStr) / 2, h / 2 - 90);

        Board  board         = engine.getBoard();
        Echo7  player        = engine.getPlayer();
        CombatSystem combat  = engine.getCombat();
        int fragsCollected   = board.getCollectedFragments();
        int fragsTotal       = board.getTotalFragments();
        int pct              = fragsTotal > 0 ? (fragsCollected * 100 / fragsTotal) : 0;
        long secs            = engine.getElapsedMs() / 1000;

        int statY = h / 2 - 55;
        int lineH = 24;
        int col1  = cx - 200;
        int col2  = cx + 20;

        g2d.setFont(new Font("Monospaced", Font.BOLD, 14));

        drawStatLine(g2d, "FINAL SCORE",  String.valueOf(player.getScore()),
                     col1, statY,         new Color(255, 100, 100));
        drawStatLine(g2d, "TIME SURVIVED",String.format("%02d:%02d", secs / 60, secs % 60),
                     col2, statY,         new Color(80, 180, 255));
        statY += lineH;

        drawStatLine(g2d, "FRAGS",        fragsCollected + "/" + fragsTotal + " (" + pct + "%)",
                     col1, statY,         new Color(0, 180, 140));
        drawStatLine(g2d, "ENEMIES DOWN", String.valueOf(combat.getTotalKills()),
                     col2, statY,         new Color(255, 100, 100));
        statY += lineH;

        drawStatLine(g2d, "STEALTH KILLS", String.valueOf(combat.getStealthKills()),
                     col1, statY,          new Color(180, 100, 255));
        drawStatLine(g2d, "PEAK COMBO",    String.valueOf(combat.getPeakCombo()) + "×",
                     col2, statY,          new Color(255, 220, 0));
        statY += lineH;

        int barX = cx - 130;
        int barY = statY + 8;
        g2d.setColor(new Color(50, 10, 10));
        g2d.fillRoundRect(barX, barY, 260, 12, 6, 6);
        if (fragsTotal > 0) {
            g2d.setColor(pct == 100 ? GREEN : new Color(200, 60, 60));
            g2d.fillRoundRect(barX, barY, (int)(260.0 * fragsCollected / fragsTotal), 12, 6, 6);
        }
        g2d.setFont(new Font("Monospaced", Font.PLAIN, 13));
        g2d.setColor(new Color(180, 80, 80));
        String barLabel = "DATA BREACH PROGRESS:  " + pct + "%";
        g2d.drawString(barLabel, cx - g2d.getFontMetrics().stringWidth(barLabel) / 2, barY + 28);

        g2d.setFont(new Font("Monospaced", Font.PLAIN, 15));
        if (difficulty.permadeath) {
            g2d.setColor(new Color(180, 40, 40));
            String pd = "PERMADEATH  —  RETURN TO MAIN MENU  [ M ]";
            g2d.drawString(pd, cx - g2d.getFontMetrics().stringWidth(pd) / 2, barY + 54);
        } else {
            g2d.setColor(new Color(140, 40, 40));
            String again = "[ R ]  TRY AGAIN";
            g2d.drawString(again, cx - g2d.getFontMetrics().stringWidth(again) / 2, barY + 54);
        }
    }

    /**
     * Computes the player's end-of-run rank based on score, stealth performance,
     * fragment collection, and elapsed time.
     *
     * <p>Rank thresholds in descending order: S requires a perfect run with score
     * at least 500, at least 2 stealth kills, and completion within 300 seconds;
     * A requires score at least 400 and at least 1 stealth kill; B requires score
     * at least 250; C requires score at least 100; D is awarded in all other cases,
     * including when not all fragments were collected.</p>
     *
     * @param score          final player score
     * @param stealthKills   total stealth kills achieved during the run
     * @param totalKills     total enemy kills (used for future rank extensions)
     * @param fragsCollected number of data fragments collected
     * @param fragsTotal     total data fragments present on the board
     * @param secs           elapsed time in seconds
     * @param perfectRun     true if the player's score never went negative
     * @return a single-character rank string: "S", "A", "B", "C", or "D"
     */
    private String computeRank(int score, int stealthKills, int totalKills,
                                int fragsCollected, int fragsTotal,
                                long secs, boolean perfectRun) {
        if (fragsCollected < fragsTotal) return "D";   // didn't collect all frags
        if (perfectRun && score >= 500 && stealthKills >= 2 && secs <= 300) return "S";
        if (score >= 400 && stealthKills >= 1) return "A";
        if (score >= 250) return "B";
        if (score >= 100) return "C";
        return "D";
    }

    /**
     * Returns the display colour associated with the given rank letter.
     *
     * @param rank a rank string returned by {@link #computeRank}
     * @return gold for S, green for A, blue for B, silver for C, dim red for D
     */
    private Color rankColour(String rank) {
        switch (rank) {
            case "S": return new Color(255, 215,  0);   // gold
            case "A": return new Color( 80, 255, 140);  // green
            case "B": return new Color( 80, 180, 255);  // blue
            case "C": return new Color(200, 200, 200);  // silver
            default:  return new Color(150,  60,  60);  // dim red
        }
    }

    /**
     * Returns a short flavour-text description for the given rank letter,
     * displayed beneath the rank letter on the win overlay.
     *
     * @param rank a rank string returned by {@link #computeRank}
     * @return a descriptive string for that rank
     */
    private String rankDescription(String rank) {
        switch (rank) {
            case "S": return "GHOST OPERATIVE — FLAWLESS EXTRACTION";
            case "A": return "ELITE AGENT — CLEAN BREACH";
            case "B": return "FIELD OPERATIVE — MISSION COMPLETE";
            case "C": return "AGENT — EXTRACTION SUCCESSFUL";
            default:  return "ROOKIE — BARELY MADE IT OUT";
        }
    }

    /**
     * Draws a labelled stat row: the key name in a muted colour on the left and
     * the value in the given accent colour indented to the right.
     *
     * @param g2d   graphics context
     * @param label the stat name (e.g. "FINAL SCORE")
     * @param value the stat value as a string
     * @param x     left edge in panel coordinates
     * @param y     baseline y in panel coordinates
     * @param col   colour used to render the value
     */
    private void drawStatLine(Graphics2D g2d, String label, String value,
                               int x, int y, Color col) {
        g2d.setColor(new Color(60, 80, 90));
        g2d.drawString(label + ":", x, y);
        g2d.setColor(col);
        g2d.drawString(value, x + 148, y);
    }

    /**
     * Draws centred text with a soft shadow halo to create a neon glow effect.
     * The halo is rendered as three offset copies of the string at low opacity
     * before the fully opaque text is drawn on top.
     *
     * @param g2d  graphics context (font must be set by the caller before invoking)
     * @param text the string to draw
     * @param cx   horizontal centre of the text in panel coordinates
     * @param cy   baseline y in panel coordinates
     * @param col  the text and halo colour
     */
    private void drawGlowText(Graphics2D g2d, String text, int cx, int cy, Color col) {
        FontMetrics fm = g2d.getFontMetrics();
        int tx = cx - fm.stringWidth(text) / 2;
        g2d.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 55));
        for (int d = 3; d >= 1; d--)
            g2d.drawString(text, tx - d, cy - d);
        g2d.setColor(col);
        g2d.drawString(text, tx, cy);
    }

    /**
     * Draws a bright yellow beam along the EMP shot path when the flash timer
     * is active. The beam originates at ECHO-7's firing position and extends
     * {@code shotFlashLen} cells in the shot direction, with a glowing tip.
     * Does nothing if no flash is currently active.
     *
     * @param g2d graphics context (translated so row 0 is at top of viewport)
     * @param vsr viewport start row (always 0)
     * @param vsc viewport start column (always 0)
     * @param cs  pixel size of one board cell
     */
    private void drawEmpFlash(Graphics2D g2d, int vsr, int vsc, int cs) {
        CombatSystem combat = engine.getCombat();
        if (!combat.hasShotFlash()) return;

        int r  = combat.getShotFlashRow();
        int c  = combat.getShotFlashCol();
        int dr = combat.getShotFlashDR();
        int dc = combat.getShotFlashDC();
        int len = combat.getShotFlashLen();

        g2d.setColor(new Color(255, 240, 60, 180));
        g2d.setStroke(new java.awt.BasicStroke(3f,
            java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));

        int x1 = c * cs + cs / 2;
        int y1 = r * cs + cs / 2;
        int x2 = x1 + dc * len * cs;
        int y2 = y1 + dr * len * cs;
        g2d.drawLine(x1, y1, x2, y2);

        // Bright tip glow
        g2d.setColor(new Color(255, 255, 180, 220));
        g2d.fillOval(x2 - 4, y2 - 4, 8, 8);
        g2d.setStroke(new java.awt.BasicStroke(1f));
    }

    /**
     * Handles all keyboard input for the game.
     *
     * <p>ESC or P toggles pause from any running state. While paused, only
     * R (restart), M (main menu), and Q (quit) are active. During normal play,
     * R restarts (unless permadeath and the game has ended), M returns to the
     * main menu, F toggles fog debug, and all other keys are forwarded to
     * {@link GameEngine#handleInput(int)}.</p>
     *
     * @param e the key event from the keyboard listener
     */
    @Override
    public void keyPressed(KeyEvent e) {
        int key = e.getKeyCode();

        // Pause toggle (works from RUNNING state only)
        if (key == KeyEvent.VK_ESCAPE || key == KeyEvent.VK_P) {
            GameEngine.State st = engine.getState();
            if (st == GameEngine.State.RUNNING || paused) {
                paused = !paused;
                repaint();
                return;
            }
        }

        // While paused: only pause-menu keys are active
        if (paused) {
            if (key == KeyEvent.VK_R) {
                // Restart only if not permadeath
                if (!difficulty.permadeath) {
                    paused = false;
                    engine.restart();
                }
            } else if (key == KeyEvent.VK_M) {
                // Return to main menu — signal via System exit for now;
                // Main.java can catch this and swap panels in Batch 5 wiring
                paused = false;
                if (onMainMenu != null) onMainMenu.run();
            } else if (key == KeyEvent.VK_Q) {
                System.exit(0);
            }
            repaint();
            return;
        }

        // Normal gameplay keys
        if (key == KeyEvent.VK_R) {
            // Block restart if permadeath and game has ended
            boolean gameOver = engine.getState() == GameEngine.State.WIN
                            || engine.getState() == GameEngine.State.LOSE;
            if (!difficulty.permadeath || !gameOver) {
                engine.restart(); repaint();
            }
            return;
        }
        if (key == KeyEvent.VK_M) {
            if (onMainMenu != null) onMainMenu.run();
            return;
        }
        if (key == KeyEvent.VK_F)  { debugFog = !debugFog; repaint(); return; }
        engine.handleInput(key);
        repaint();
    }

    // SPACE is passed through handleInput via VK_SPACE — no extra handling needed.

    /** Required by {@link KeyListener}; no action needed on key release. */
    @Override public void keyReleased(KeyEvent e) {}

    /** Required by {@link KeyListener}; no action needed on key typed. */
    @Override public void keyTyped(KeyEvent e)    {}
}
