package characters;

import board.Board;
import enums.CellType;
import enums.Direction;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/**
 * A patrolling drone enemy that chases Echo7 when spotted within its vision cone.
 * Has a waypoint-based patrol path and a temporary chase state.
 */
public class PhantomDrone extends MovingEnemy {

    private static final int DRONE_MAX_HP      = 2;
    private static final int DRONE_POINT_VALUE = 35;

    private static final int VISION_RANGE         = 6;
    private static final int CHASE_DURATION       = 12;
    private static final int ANIM_RATE            = 2;
    private static final int WALK_FRAMES          = 4;

    // Dot-product thresholds for cone angle checks (cos 45 and cos 60 degrees)
    private static final double COS_45 = 0.707;
    private static final double COS_30 = 0.500;

    private static final Color COL_BODY      = new Color(230, 210,   0, 220);
    private static final Color COL_RIM       = new Color(255, 240,  60, 180);
    private static final Color COL_GLOW      = new Color(255, 220,   0,  40);
    private static final Color COL_ROTOR     = new Color(180, 160,   0, 150);
    private static final Color COL_EYE       = new Color(255, 255, 100, 230);
    private static final Color COL_CONE      = new Color(255, 230,   0,  28);
    private static final Color COL_CONE_RIM  = new Color(255, 230,   0,  80);
    private static final Color COL_STUN      = new Color( 80, 180, 255, 100);

    private final int[][]  waypoints;
    private final int[][]  initWaypoints;  // original waypoints for reset
    private int            waypointIndex;
    private boolean        chasing;
    private int            chaseTicks;
    private boolean        wideConeModeActive;

    /**
     * Creates a PhantomDrone that patrols the given waypoints.
     *
     * @param unitId    unique identifier for this drone
     * @param waypoints 2D array of [row, col] patrol positions; must have at least one entry
     */
    public PhantomDrone(int unitId, int[][] waypoints) {
        super(unitId,
              waypoints[0][0], waypoints[0][1],
              DRONE_MAX_HP, DRONE_POINT_VALUE);
        this.waypoints     = deepCopy(waypoints);
        this.initWaypoints = deepCopy(waypoints);
        this.waypointIndex = 1 % waypoints.length;
        this.chasing       = false;
        this.chaseTicks    = 0;
    }

    /**
     * Advances the drone by one game tick: updates chase state, moves toward
     * the target or next waypoint, and advances the animation frame.
     * Does nothing if stunned or if Echo7's freeze is active.
     *
     * @param board  the game board used for walkability checks
     * @param target the player character being tracked
     */
    @Override
    public void tick(Board board, Echo7 target) {
        if (stunTimer > 0 || target.isFreezeActive()) return;

        // Update chase state based on visibility
        if (canSee(target)) {
            chasing    = true;
            chaseTicks = CHASE_DURATION;
        } else if (chasing) {
            chaseTicks--;
            if (chaseTicks <= 0) chasing = false;
        }

        int targetRow, targetCol;
        if (chasing) {
            targetRow = target.getRow();
            targetCol = target.getCol();
        } else {
            targetRow = waypoints[waypointIndex][0];
            targetCol = waypoints[waypointIndex][1];
        }

        int dr = Integer.signum(targetRow - row);
        int dc = Integer.signum(targetCol - col);

        // Prefer vertical movement; fall back to horizontal
        if (dr != 0 && board.isWalkable(row + dr, col)) {
            row += dr;
            facingDirection = deltaToDir(dr, 0);
        } else if (dc != 0 && board.isWalkable(row, col + dc)) {
            col += dc;
            facingDirection = deltaToDir(0, dc);
        }

        if (++animTick >= ANIM_RATE) {
            animTick  = 0;
            animFrame = (animFrame + 1) % WALK_FRAMES;
        }

        // Advance waypoint when patrol destination is reached
        if (!chasing && row == waypoints[waypointIndex][0]
                     && col == waypoints[waypointIndex][1]) {
            waypointIndex = (waypointIndex + 1) % waypoints.length;
        }
    }

    /**
     * Renders the drone (vision cone, body, rotors, eye, HP bar) onto the board grid.
     *
     * @param g2d      the graphics context to draw on
     * @param cellSize pixel size of one board cell
     */
    @Override
    public void draw(Graphics2D g2d, int cellSize) {
        int px  = col * cellSize + (cellSize - 14) / 2;
        int py  = row * cellSize + (cellSize - 14) / 2;
        int cx  = col * cellSize + cellSize / 2;
        int cy  = row * cellSize + cellSize / 2;
        long t  = System.currentTimeMillis();

        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                             RenderingHints.VALUE_ANTIALIAS_ON);

        drawVisionCone(g2d, cx, cy, cellSize);

        // Stun overlay
        if (stunTimer > 0) {
            g2d.setColor(COL_STUN);
            g2d.fillOval(px - 5, py - 5, 24, 24);
        }

        // Ambient glow
        g2d.setColor(COL_GLOW);
        g2d.fillOval(px - 3, py - 3, 20, 20);

        // Spinning rotors (time-based angle)
        g2d.setColor(COL_ROTOR);
        g2d.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND,
                                      BasicStroke.JOIN_ROUND));
        double rotorAngle = (t / 120.0 + unitId * 45) * Math.PI / 180.0;
        for (int i = 0; i < 4; i++) {
            double a = rotorAngle + i * Math.PI / 2;
            int x1 = (int)(cx + 4 * Math.cos(a));
            int y1 = (int)(cy + 4 * Math.sin(a));
            int x2 = (int)(cx + 8 * Math.cos(a));
            int y2 = (int)(cy + 8 * Math.sin(a));
            g2d.drawLine(x1, y1, x2, y2);
        }
        g2d.setStroke(new BasicStroke(1f));

        // Diamond-shaped body
        int[] xp = { cx,      cx + 6,  cx,      cx - 6 };
        int[] yp = { cy - 6,  cy,      cy + 6,  cy     };
        g2d.setColor(stunTimer > 0 ? new Color(80,80,200,220) : COL_BODY);
        g2d.fillPolygon(xp, yp, 4);
        g2d.setColor(COL_RIM);
        g2d.drawPolygon(xp, yp, 4);

        // Pulsing center eye
        int pulse = (int)(Math.sin(t / 250.0 + unitId) * 1 + 2);
        g2d.setColor(stunTimer > 0 ? new Color(80,180,255) : COL_EYE);
        g2d.fillOval(cx - pulse, cy - pulse, pulse * 2, pulse * 2);

        if (hitPoints < maxHitPoints) drawHpBar(g2d, px, py);

        g2d.setFont(new java.awt.Font("Monospaced", java.awt.Font.BOLD, 6));
        g2d.setColor(new Color(255, 240, 100, 140));
        g2d.drawString("D" + unitId, px, py + 13);
    }

    // Returns true if target is within VISION_RANGE and inside the facing cone.
    private boolean canSee(Echo7 target) {
        int dr = target.getRow() - row;
        int dc = target.getCol() - col;
        double dist = Math.sqrt(dr * dr + dc * dc);
        if (dist > VISION_RANGE) return false;

        double[] facing = dirVector(facingDirection);
        if (dist < 0.01) return true;
        double dot = (facing[0] * dr + facing[1] * dc) / dist;
        double threshold = wideConeModeActive ? COS_30 : COS_45;
        return dot > threshold;
    }

    /**
     * Enables or disables the wide vision cone (120° instead of 90°).
     *
     * @param wide {@code true} to activate wide cone mode
     */
    public void setWideConeModeActive(boolean wide) {
        this.wideConeModeActive = wide;
    }

    // Converts a Direction enum to a unit [dRow, dCol] vector.
    private double[] dirVector(Direction d) {
        return new double[]{ d.dRow(), d.dCol() };
    }

    // Draws the filled arc representing the drone's vision cone.
    private void drawVisionCone(Graphics2D g2d, int cx, int cy, int cs) {
        double[] fv    = dirVector(facingDirection);
        double   angle = Math.atan2(fv[0], fv[1]);
        int      range = VISION_RANGE * cs;
        int      sweepDeg = wideConeModeActive ? 120 : 90;
        double   sweep    = Math.toRadians(sweepDeg);

        int arcStart = -(int)Math.toDegrees(angle + sweep / 2);

        Color coneCol    = wideConeModeActive ? new Color(255, 160,  0, 36) : COL_CONE;
        Color coneRimCol = wideConeModeActive ? new Color(255, 160,  0, 90) : COL_CONE_RIM;

        g2d.setColor(coneCol);
        g2d.fillArc(cx - range, cy - range, range * 2, range * 2,
                    arcStart, sweepDeg);
        g2d.setColor(coneRimCol);
        g2d.setStroke(new BasicStroke(0.8f));
        g2d.drawArc(cx - range, cy - range, range * 2, range * 2,
                    arcStart, sweepDeg);
        g2d.setStroke(new BasicStroke(1f));
    }

    // Draws a small HP bar above the drone sprite.
    private void drawHpBar(Graphics2D g2d, int px, int py) {
        int barW = 14;
        g2d.setColor(new Color(60, 50, 0));
        g2d.fillRect(px, py - 5, barW, 3);
        float frac = (float) hitPoints / maxHitPoints;
        g2d.setColor(frac > 0.5f ? new Color(200,200,0) : new Color(255,80,0));
        g2d.fillRect(px, py - 5, (int)(barW * frac), 3);
    }

    /**
     * Resets the drone to its initial state at position ({@code r}, {@code c}).
     * Restores waypoints, patrol index, and chase state.
     *
     * @param r starting row
     * @param c starting column
     */
    @Override
    public void reset(int r, int c) {
        super.reset(r, c);
        for (int i = 0; i < waypoints.length; i++) {
            waypoints[i][0] = initWaypoints[i][0];
            waypoints[i][1] = initWaypoints[i][1];
        }
        waypointIndex       = 1 % waypoints.length;
        chasing             = false;
        chaseTicks          = 0;
        wideConeModeActive  = false;
    }

    // Returns a deep copy of a 2-column 2D array.
    private static int[][] deepCopy(int[][] src) {
        int[][] dst = new int[src.length][2];
        for (int i = 0; i < src.length; i++) {
            dst[i][0] = src[i][0];
            dst[i][1] = src[i][1];
        }
        return dst;
    }

    /**
     * Returns whether the drone is currently in chase mode.
     *
     * @return {@code true} if chasing Echo7
     */
    public boolean isChasing() { return chasing; }
}