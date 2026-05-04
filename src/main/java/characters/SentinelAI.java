package characters;

import board.Board;
import enums.Direction;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * AI-controlled enemy unit that hunts the player using A* pathfinding.
 *
 * <p>The SentinelAI represents a mechanical spider-like enemy that actively
 * tracks the player's position and moves along the shortest path toward them.
 * The enemy has health points, can be stunned by EMP effects, and awards
 * score when destroyed.</p>
 *
 * <p>Behavioral characteristics:</p>
 * <ul>
 *     <li>Uses A* pathfinding to determine the shortest route to the player.</li>
 *     <li>Skips movement when stunned or when the global freeze effect is active.</li>
 *     <li>Animates while moving.</li>
 *     <li>Displays visual combat indicators such as health bars and stun effects.</li>
 * </ul>
 *
 * <p>Combat properties:</p>
 * <ul>
 *     <li>Maximum HP: 3</li>
 *     <li>Points awarded on destruction: 50</li>
 * </ul>
 *
 * @author Team
 */
public class SentinelAI extends MovingEnemy {

    /** Width of the rendered sprite in pixels. */
    public static final int SPRITE_W = 14;

    /** Height of the rendered sprite in pixels. */
    public static final int SPRITE_H = 14;

    /** Number of ticks between animation frame updates. */
    private static final int ANIM_RATE = 3;

    /** Number of frames in the walking animation cycle. */
    private static final int WALK_FRAMES = 4;

    /** Maximum health points for the Sentinel enemy. */
    private static final int SENTINEL_MAX_HP = 3;

    /** Score value awarded when this enemy is destroyed. */
    private static final int SENTINEL_POINT_VALUE = 50;

    /** Primary body color. */
    private static final Color COL_BODY = new Color(200, 20, 20, 220);

    /** Outline color for the body. */
    private static final Color COL_RIM = new Color(255, 80, 80, 180);

    /** Ambient glow around the enemy body. */
    private static final Color COL_GLOW = new Color(255, 20, 20, 45);

    /** Color used for mechanical legs. */
    private static final Color COL_LEGS = new Color(120, 0, 0, 160);

    /** Color of the rotating scan ring effect. */
    private static final Color COL_SCAN = new Color(255, 40, 40, 60);

    /** Color of the central eye when active. */
    private static final Color COL_EYE_OUT = new Color(255, 40, 40, 230);

    /** Color used to render the unit ID label. */
    private static final Color COL_UNIT_ID = new Color(255, 160, 160, 140);

    /** Color used for the stun visual effect. */
    private static final Color COL_STUN = new Color(80, 180, 255, 100);

    /**
     * Cached path produced by the most recent A* search.
     * Each entry contains a grid coordinate [row, col].
     */
    private List<int[]> lastPath = new ArrayList<>();

    /**
     * Constructs a new SentinelAI enemy.
     *
     * @param unitId unique identifier for the enemy unit
     * @param startRow starting row on the game board
     * @param startCol starting column on the game board
     */
    public SentinelAI(int unitId, int startRow, int startCol) {
        super(unitId, startRow, startCol, SENTINEL_MAX_HP, SENTINEL_POINT_VALUE);
    }

    /**
     * Updates the enemy's movement and animation state for the current tick.
     *
     * <p>The Sentinel computes an A* path to the player and advances
     * one step along that path. Movement is skipped if the enemy is
     * stunned or if a global freeze effect is active.</p>
     *
     * @param board the game board used for pathfinding
     * @param target the player character being hunted
     */
    @Override
    public void tick(Board board, Echo7 target) {
        if (stunTimer > 0 || target.isFreezeActive()) return;

        lastPath = computeAStarPath(board, target.getRow(), target.getCol());
        if (lastPath.size() < 2) return;

        int nextRow = lastPath.get(1)[0];
        int nextCol = lastPath.get(1)[1];

        facingDirection = deltaToDir(nextRow - row, nextCol - col);
        row = nextRow;
        col = nextCol;

        if (++animTick >= ANIM_RATE) {
            animTick = 0;
            animFrame = (animFrame + 1) % WALK_FRAMES;
        }
    }

    /**
     * Renders the Sentinel enemy sprite.
     *
     * <p>This includes visual effects such as glow, scanning ring,
     * unit ID label, and a health bar when damaged.</p>
     *
     * @param g2d graphics context used for drawing
     * @param cellSize size of one grid cell in pixels
     */
    @Override
    public void draw(Graphics2D g2d, int cellSize) {

        int px = col * cellSize + (cellSize - SPRITE_W) / 2;
        int py = row * cellSize + (cellSize - SPRITE_H) / 2;
        int cx = px + SPRITE_W / 2;
        int cy = py + SPRITE_H / 2;

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        if (stunTimer > 0) {
            g2d.setColor(COL_STUN);
            g2d.fillOval(px - 5, py - 5, SPRITE_W + 10, SPRITE_H + 10);
        }

        g2d.setColor(COL_GLOW);
        g2d.fillOval(px - 4, py - 4, SPRITE_W + 8, SPRITE_H + 8);

        g2d.setColor(new Color(0, 0, 0, 60));
        g2d.fillOval(px + 1, py + SPRITE_H - 2, SPRITE_W - 2, 5);

        g2d.setColor(COL_LEGS);
        g2d.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2d.drawLine(cx, cy, px - 3, py + SPRITE_H + 3);
        g2d.drawLine(cx, cy, px + SPRITE_W + 3, py + SPRITE_H + 3);
        g2d.drawLine(cx, cy, cx, py - 3);
        g2d.setStroke(new BasicStroke(1f));

        Polygon hex = makeHexagon(cx, cy, SPRITE_W / 2 - 1);
        g2d.setColor(stunTimer > 0 ? new Color(80, 80, 200, 220) : COL_BODY);
        g2d.fill(hex);
        g2d.setColor(COL_RIM);
        g2d.draw(hex);

        int pulse = (int)(Math.sin(System.currentTimeMillis() / 200.0 + unitId) * 1 + 3);
        g2d.setColor(stunTimer > 0 ? new Color(80, 180, 255) : COL_EYE_OUT);
        g2d.fillOval(cx - pulse, cy - pulse, pulse * 2, pulse * 2);

        g2d.setColor(COL_SCAN);
        float dashOffset = (System.currentTimeMillis() / 30f) % 5f;
        g2d.setStroke(new BasicStroke(
                0.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                1f, new float[]{2f, 3f}, dashOffset));
        g2d.drawOval(px - 1, py - 1, SPRITE_W + 2, SPRITE_H + 2);
        g2d.setStroke(new BasicStroke(1f));

        g2d.setColor(COL_UNIT_ID);
        g2d.setFont(new Font("Monospaced", Font.BOLD, 6));
        g2d.drawString("S" + unitId, px + 1, py + SPRITE_H - 1);

        if (hitPoints < maxHitPoints) {
            drawHpBar(g2d, px, py);
        }
    }

    /**
     * Draws a health bar above the enemy sprite.
     *
     * @param g2d graphics context used for rendering
     * @param px x-coordinate of the sprite
     * @param py y-coordinate of the sprite
     */
    private void drawHpBar(Graphics2D g2d, int px, int py) {
        int barW = SPRITE_W;
        int barH = 3;
        int barX = px;
        int barY = py - barH - 2;

        g2d.setColor(new Color(60, 0, 0));
        g2d.fillRect(barX, barY, barW, barH);

        float frac = (float) hitPoints / maxHitPoints;

        Color hp = frac > 0.6f ? new Color(0,200,0)
                : frac > 0.3f ? new Color(255,200,0)
                : new Color(255,40,40);

        g2d.setColor(hp);
        g2d.fillRect(barX, barY, (int)(barW * frac), barH);
    }

    /**
     * Computes the shortest path to the target using the A* algorithm.
     *
     * @param board game board used to determine valid movement tiles
     * @param targetRow row of the target
     * @param targetCol column of the target
     * @return list of grid coordinates representing the path
     */
    private List<int[]> computeAStarPath(Board board, int targetRow, int targetCol) {

        int rows = board.getRows();
        int cols = board.getCols();

        int[][] gCost = new int[rows][cols];
        for (int[] r : gCost) Arrays.fill(r, Integer.MAX_VALUE);
        gCost[row][col] = 0;

        boolean[][] closed = new boolean[rows][cols];

        int[][][] parent = new int[rows][cols][2];
        for (int[][] pRow : parent)
            for (int[] p : pRow) { p[0] = -1; p[1] = -1; }

        PriorityQueue<int[]> open =
                new PriorityQueue<>(Comparator.comparingInt(n -> n[0]));

        open.add(new int[]{ manhattan(row, col, targetRow, targetCol), row, col });

        int[] dRow = {-1,1,0,0};
        int[] dCol = {0,0,-1,1};

        while (!open.isEmpty()) {

            int[] current = open.poll();
            int cr = current[1];
            int cc = current[2];

            if (closed[cr][cc]) continue;
            closed[cr][cc] = true;

            if (cr == targetRow && cc == targetCol)
                return reconstructPath(parent, targetRow, targetCol);

            for (int d = 0; d < 4; d++) {

                int nr = cr + dRow[d];
                int nc = cc + dCol[d];

                if (!board.inBounds(nr, nc) || closed[nr][nc]) continue;

                if (!board.isWalkable(nr, nc) &&
                        !(nr == targetRow && nc == targetCol))
                    continue;

                int tentG = gCost[cr][cc] + 1;

                if (tentG < gCost[nr][nc]) {

                    gCost[nr][nc] = tentG;
                    parent[nr][nc][0] = cr;
                    parent[nr][nc][1] = cc;

                    open.add(new int[]{
                            tentG + manhattan(nr,nc,targetRow,targetCol),
                            nr,
                            nc
                    });
                }
            }
        }

        return Collections.emptyList();
    }

    /**
     * Manhattan distance heuristic used by A*.
     */
    private int manhattan(int r1, int c1, int r2, int c2) {
        return Math.abs(r1 - r2) + Math.abs(c1 - c2);
    }

    /**
     * Reconstructs a path from the A* parent map.
     */
    private List<int[]> reconstructPath(int[][][] parent, int tr, int tc) {

        List<int[]> path = new ArrayList<>();

        int cr = tr;
        int cc = tc;

        while (cr != -1 && cc != -1) {

            path.add(new int[]{cr,cc});

            int pr = parent[cr][cc][0];
            int pc = parent[cr][cc][1];

            cr = pr;
            cc = pc;
        }

        Collections.reverse(path);
        return path;
    }

    /**
     * Creates a hexagon polygon centered at the given coordinates.
     */
    private Polygon makeHexagon(int cx, int cy, int r) {

        Polygon hex = new Polygon();

        for (int i = 0; i < 6; i++) {

            double angle = Math.PI / 6 + Math.PI / 3 * i;

            hex.addPoint(
                    (int)(cx + r * Math.cos(angle)),
                    (int)(cy + r * Math.sin(angle))
            );
        }

        return hex;
    }

    /**
     * Returns the most recently calculated path.
     *
     * @return list of grid positions
     */
    public List<int[]> getLastPath() {
        return lastPath;
    }

    /**
     * Resets the enemy to a new position and clears cached path data.
     *
     * @param r row position
     * @param c column position
     */
    @Override
    public void reset(int r, int c) {
        super.reset(r, c);
        lastPath.clear();
    }
}