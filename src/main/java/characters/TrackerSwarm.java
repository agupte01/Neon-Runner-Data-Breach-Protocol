package characters;

import board.Board;
import enums.Direction;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * A swarm enemy that predicts the player's position and splits into child units when close.
 */
public class TrackerSwarm extends MovingEnemy {

    private static final int SWARM_MAX_HP      = 2;
    private static final int SWARM_CHILD_HP    = 1;
    private static final int SWARM_POINT_VALUE = 20;

    static final int SPLIT_RANGE    = 4;   // distance threshold to trigger split readiness
    private static final int PREDICT_AHEAD  = 2;   // steps ahead to predict player movement
    private static final int ANIM_RATE      = 3;
    private static final int WALK_FRAMES    = 4;

    private static final Color COL_BODY      = new Color(160,   0, 200, 200);
    private static final Color COL_RIM       = new Color(210,  80, 255, 180);
    private static final Color COL_GLOW      = new Color(160,   0, 200,  40);
    private static final Color COL_PREDICT   = new Color(180,  80, 255,  50);
    private static final Color COL_CHILD     = new Color(220, 100, 255, 200);
    private static final Color COL_STUN      = new Color( 80, 180, 255, 100);

    private final boolean isChild;
    private boolean       splitReady;

    private int lastPlayerRow = -1;
    private int lastPlayerCol = -1;
    private int playerVR      = 0;  // player row velocity
    private int playerVC      = 0;  // player col velocity

    /**
     * Creates a parent TrackerSwarm at the given position.
     *
     * @param unitId   unique identifier for this unit
     * @param startRow initial row
     * @param startCol initial column
     */
    public TrackerSwarm(int unitId, int startRow, int startCol) {
        super(unitId, startRow, startCol, SWARM_MAX_HP, SWARM_POINT_VALUE);
        this.isChild    = false;
        this.splitReady = false;
    }

    /**
     * Creates a TrackerSwarm, optionally as a child unit with reduced HP.
     *
     * @param unitId   unique identifier for this unit
     * @param startRow initial row
     * @param startCol initial column
     * @param child    {@code true} if this is a child unit spawned from a split
     */
    public TrackerSwarm(int unitId, int startRow, int startCol, boolean child) {
        super(unitId, startRow, startCol, SWARM_CHILD_HP, SWARM_POINT_VALUE);
        this.isChild    = child;
        this.splitReady = false;
    }

    /**
     * Updates the swarm's state each game tick: tracks player velocity,
     * moves via A* toward the predicted player position, advances animation,
     * and checks split readiness.
     *
     * @param board  the current game board
     * @param target the player character to chase
     */
    @Override
    public void tick(Board board, Echo7 target) {
        if (stunTimer > 0 || target.isFreezeActive()) return;

        // Update player velocity estimate
        if (lastPlayerRow >= 0) {
            playerVR = target.getRow() - lastPlayerRow;
            playerVC = target.getCol() - lastPlayerCol;
        }
        lastPlayerRow = target.getRow();
        lastPlayerCol = target.getCol();

        // Predict player's future position
        int predRow = target.getRow() + PREDICT_AHEAD * playerVR;
        int predCol = target.getCol() + PREDICT_AHEAD * playerVC;

        predRow = Math.max(0, Math.min(predRow, board.getRows() - 1));
        predCol = Math.max(0, Math.min(predCol, board.getCols() - 1));

        // Fall back to current player position if predicted cell is blocked
        if (!board.isWalkable(predRow, predCol)) {
            predRow = target.getRow();
            predCol = target.getCol();
        }

        // Move one step along A* path toward target
        List<int[]> path = computeAStarPath(board, predRow, predCol);
        if (path.size() >= 2) {
            int nr = path.get(1)[0];
            int nc = path.get(1)[1];
            facingDirection = deltaToDir(nr - row, nc - col);
            row = nr;
            col = nc;
        }

        // Advance walk animation
        if (++animTick >= ANIM_RATE) {
            animTick  = 0;
            animFrame = (animFrame + 1) % WALK_FRAMES;
        }

        // Mark split ready when parent is within range of player
        if (!isChild && !splitReady) {
            double dist = Math.sqrt(Math.pow(target.getRow() - row, 2)
                                  + Math.pow(target.getCol() - col, 2));
            if (dist <= SPLIT_RANGE) {
                splitReady = true;
            }
        }
    }

    /**
     * Renders the swarm unit onto the board, including glow, body orbs,
     * stun overlay, prediction line, split flash, and HP bar.
     *
     * @param g2d      the graphics context
     * @param cellSize pixel size of one board cell
     */
    @Override
    public void draw(Graphics2D g2d, int cellSize) {
        int cx = col * cellSize + cellSize / 2;
        int cy = row * cellSize + cellSize / 2;
        long t = System.currentTimeMillis();

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                             RenderingHints.VALUE_ANTIALIAS_ON);

        // Draw dashed prediction line toward estimated next player position
        if (!isChild && (playerVR != 0 || playerVC != 0)) {
            g2d.setColor(COL_PREDICT);
            g2d.setStroke(new BasicStroke(0.8f, BasicStroke.CAP_ROUND,
                                          BasicStroke.JOIN_ROUND,
                                          1f, new float[]{2f,3f}, 0f));
            g2d.drawLine(cx, cy,
                         cx + playerVC * cellSize,
                         cy + playerVR * cellSize);
            g2d.setStroke(new BasicStroke(1f));
        }

        // Stun overlay
        if (stunTimer > 0) {
            g2d.setColor(COL_STUN);
            g2d.fillOval(cx - 9, cy - 9, 18, 18);
        }

        g2d.setColor(COL_GLOW);
        g2d.fillOval(cx - 8, cy - 8, 16, 16);

        // Pulsing aura
        double pulse = Math.sin(t / 300.0 + unitId) * 1.5 + 6;
        g2d.setColor(new Color(180, 0, 220, 50));
        g2d.fillOval((int)(cx - pulse), (int)(cy - pulse),
                     (int)(pulse * 2), (int)(pulse * 2));

        if (isChild) {
            // Child: single small orb
            g2d.setColor(COL_CHILD);
            g2d.fillOval(cx - 4, cy - 4, 8, 8);
            g2d.setColor(COL_RIM);
            g2d.drawOval(cx - 4, cy - 4, 8, 8);
        } else {
            // Parent: three-orb cluster
            int[][] offsets = {{0,-4},{3,3},{-3,3}};
            for (int[] off : offsets) {
                g2d.setColor(stunTimer > 0 ? new Color(80,80,200,200) : COL_BODY);
                g2d.fillOval(cx + off[0] - 3, cy + off[1] - 3, 6, 6);
                g2d.setColor(COL_RIM);
                g2d.drawOval(cx + off[0] - 3, cy + off[1] - 3, 6, 6);
            }
        }

        // Flashing ring when split is imminent
        if (splitReady && (t / 200) % 2 == 0) {
            g2d.setColor(new Color(255, 60, 255, 100));
            g2d.fillOval(cx - 7, cy - 7, 14, 14);
        }

        // HP bar (only shown when damaged)
        if (hitPoints < maxHitPoints) {
            g2d.setColor(new Color(40, 0, 60));
            g2d.fillRect(cx - 6, cy - 12, 12, 3);
            float frac = (float) hitPoints / maxHitPoints;
            g2d.setColor(new Color(200, 80, 255));
            g2d.fillRect(cx - 6, cy - 12, (int)(12 * frac), 3);
        }

        g2d.setFont(new java.awt.Font("Monospaced", java.awt.Font.BOLD, 5));
        g2d.setColor(new Color(220, 130, 255, 140));
        g2d.drawString(isChild ? "t" + unitId : "T" + unitId,
                       cx - 4, cy + 10);
    }

    /**
     * Returns whether this parent swarm is ready to split into child units.
     *
     * @return {@code true} if split should be triggered
     */
    public boolean isSplitReady() { return splitReady && !isChild; }

    /**
     * Marks this swarm as having split, resetting the flag and marking it inactive.
     */
    public void markSplit() { splitReady = false; alive = false; }

    /**
     * Returns whether this swarm is a child unit.
     *
     * @return {@code true} if spawned from a split
     */
    public boolean isChild() { return isChild; }

    private List<int[]> computeAStarPath(Board board, int targetRow, int targetCol) {
        int rows = board.getRows(), cols = board.getCols();
        int[][] gCost = new int[rows][cols];
        for (int[] r : gCost) Arrays.fill(r, Integer.MAX_VALUE);
        gCost[row][col] = 0;
        boolean[][] closed = new boolean[rows][cols];
        int[][][] parent = new int[rows][cols][2];
        for (int[][] pr : parent) for (int[] p : pr) { p[0] = -1; p[1] = -1; }

        PriorityQueue<int[]> open = new PriorityQueue<>(
            Comparator.comparingInt(n -> n[0]));
        open.add(new int[]{ manhattan(row, col, targetRow, targetCol), row, col });

        int[] dRow = {-1, 1, 0, 0}, dCol = {0, 0, -1, 1};
        while (!open.isEmpty()) {
            int[] cur = open.poll();
            int cr = cur[1], cc = cur[2];
            if (closed[cr][cc]) continue;
            closed[cr][cc] = true;
            if (cr == targetRow && cc == targetCol)
                return reconstructPath(parent, targetRow, targetCol);
            for (int d = 0; d < 4; d++) {
                int nr = cr + dRow[d], nc = cc + dCol[d];
                if (!board.inBounds(nr, nc) || closed[nr][nc]) continue;
                if (!board.isWalkable(nr, nc) && !(nr == targetRow && nc == targetCol))
                    continue;
                int tg = gCost[cr][cc] + 1;
                if (tg < gCost[nr][nc]) {
                    gCost[nr][nc] = tg;
                    parent[nr][nc][0] = cr; parent[nr][nc][1] = cc;
                    open.add(new int[]{ tg + manhattan(nr, nc, targetRow, targetCol), nr, nc });
                }
            }
        }
        return Collections.emptyList();
    }

    private int manhattan(int r1, int c1, int r2, int c2) {
        return Math.abs(r1 - r2) + Math.abs(c1 - c2);
    }

    private List<int[]> reconstructPath(int[][][] parent, int tr, int tc) {
        List<int[]> path = new ArrayList<>();
        int cr = tr, cc = tc;
        while (cr != -1) {
            path.add(new int[]{cr, cc});
            int pr = parent[cr][cc][0]; int pc = parent[cr][cc][1];
            cr = pr; cc = pc;
        }
        Collections.reverse(path);
        return path;
    }

    /**
     * Resets this swarm to the given position and clears all tracked state.
     *
     * @param r target row
     * @param c target column
     */
    @Override
    public void reset(int r, int c) {
        super.reset(r, c);
        splitReady    = false;
        lastPlayerRow = -1;
        lastPlayerCol = -1;
        playerVR      = 0;
        playerVC      = 0;
    }
}