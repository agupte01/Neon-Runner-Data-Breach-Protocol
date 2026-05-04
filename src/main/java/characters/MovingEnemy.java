package characters;

import board.Board;
import enums.Direction;

import java.awt.Graphics2D;

/**
 * Abstract base class representing a moving enemy in the game.
 * <p>
 * This class defines common state and behavior shared by all enemy
 * types including position, animation state, combat attributes,
 * and stun mechanics. Subclasses must implement the movement logic
 * and rendering behavior.
 */
public abstract class MovingEnemy {

    /** Current row position of the enemy on the board. */
    protected int row;

    /** Current column position of the enemy on the board. */
    protected int col;

    /** Direction the enemy is currently facing. */
    protected Direction facingDirection;

    /** Current animation frame index. */
    protected int animFrame;

    /** Animation tick counter used to control frame changes. */
    protected int animTick;

    /** Unique identifier for this enemy instance. */
    protected final int unitId;

    /** Current health points of the enemy. */
    protected int hitPoints;

    /** Maximum health points the enemy can have. */
    protected int maxHitPoints;

    /** Remaining ticks the enemy is stunned for. */
    protected int stunTimer;

    /** Indicates whether the enemy is still alive. */
    protected boolean alive;

    /** Score awarded to the player when this enemy is destroyed. */
    protected int pointValue;

    /** Number of ticks an enemy remains stunned after being hit by an EMP. */
    public static final int EMP_STUN_DURATION = 5;

    /**
     * Constructs a new MovingEnemy.
     *
     * @param unitId unique identifier for the enemy
     * @param startRow starting row position on the board
     * @param startCol starting column position on the board
     * @param maxHP maximum health points of the enemy
     * @param pointValue score awarded when the enemy is destroyed
     */
    protected MovingEnemy(int unitId, int startRow, int startCol,
                          int maxHP, int pointValue) {
        this.unitId          = unitId;
        this.row             = startRow;
        this.col             = startCol;
        this.facingDirection = Direction.DOWN;
        this.animFrame       = 0;
        this.animTick        = 0;
        this.maxHitPoints    = maxHP;
        this.hitPoints       = maxHP;
        this.stunTimer       = 0;
        this.alive           = true;
        this.pointValue      = pointValue;
    }

    /**
     * Updates the enemy's behavior for one game tick.
     *
     * @param board the game board
     * @param target the player character being targeted
     */
    public abstract void tick(Board board, Echo7 target);

    /**
     * Draws the enemy on the screen.
     *
     * @param g2d the graphics context used for rendering
     * @param cellSize the size of a board cell in pixels
     */
    public abstract void draw(Graphics2D g2d, int cellSize);

    /**
     * Applies an EMP hit to the enemy.
     * <p>
     * The enemy becomes stunned and loses one hit point.
     *
     * @return true if the enemy was killed by this hit, false otherwise
     */
    public boolean applyEmpHit() {
        if (!alive) return false;

        stunTimer = EMP_STUN_DURATION;
        hitPoints--;

        if (hitPoints <= 0) {
            alive     = false;
            hitPoints = 0;
        }

        return !alive;
    }

    /**
     * Checks whether the enemy is currently stunned.
     *
     * @return true if stunned, false otherwise
     */
    public boolean isStunned() {
        return stunTimer > 0;
    }

    /**
     * Decrements the stun timer each game tick.
     */
    public void tickStun() {
        if (stunTimer > 0) stunTimer--;
    }

    /**
     * Returns the enemy's row position.
     *
     * @return current row
     */
    public int getRow() {
        return row;
    }

    /**
     * Returns the enemy's column position.
     *
     * @return current column
     */
    public int getCol() {
        return col;
    }

    /**
     * Returns the unique identifier of the enemy.
     *
     * @return enemy ID
     */
    public int getUnitId() {
        return unitId;
    }

    /**
     * Checks if the enemy is alive.
     *
     * @return true if alive, false otherwise
     */
    public boolean isAlive() {
        return alive;
    }

    /**
     * Returns the current hit points of the enemy.
     *
     * @return current HP
     */
    public int getHitPoints() {
        return hitPoints;
    }

    /**
     * Returns the maximum hit points of the enemy.
     *
     * @return maximum HP
     */
    public int getMaxHP() {
        return maxHitPoints;
    }

    /**
     * Returns the score value awarded when the enemy is destroyed.
     *
     * @return point value
     */
    public int getPointValue() {
        return pointValue;
    }

    /**
     * Returns the remaining stun duration.
     *
     * @return stun timer value
     */
    public int getStunTimer() {
        return stunTimer;
    }

    /**
     * Returns the direction the enemy is facing.
     *
     * @return facing direction
     */
    public Direction getFacingDirection() {
        return facingDirection;
    }

    /**
     * Resets the enemy to a new position and restores its initial state.
     *
     * @param r new row position
     * @param c new column position
     */
    public void reset(int r, int c) {
        this.row             = r;
        this.col             = c;
        this.animFrame       = 0;
        this.animTick        = 0;
        this.facingDirection = Direction.DOWN;
        this.hitPoints       = maxHitPoints;
        this.stunTimer       = 0;
        this.alive           = true;
    }

    /**
     * Converts a movement delta into a direction.
     *
     * @param dRow change in row
     * @param dCol change in column
     * @return corresponding direction
     */
    protected Direction deltaToDir(int dRow, int dCol) {
        if (dRow == -1) return Direction.UP;
        if (dRow ==  1) return Direction.DOWN;
        if (dCol == -1) return Direction.LEFT;
        return Direction.RIGHT;
    }

    /**
     * Returns a string representation of the enemy state.
     *
     * @return formatted enemy information
     */
    @Override
    public String toString() {
        return String.format("%s #%d pos=(%d,%d) hp=%d/%d stun=%d alive=%b",
            getClass().getSimpleName(), unitId, row, col,
            hitPoints, maxHitPoints, stunTimer, alive);
    }
}