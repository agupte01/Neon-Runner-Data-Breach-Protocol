package characters;

import board.Board;
import enums.Direction;
import java.awt.Graphics2D;

// A simplified mock enemy used exclusively for testing without complex AI or rendering
public class StubEnemy extends MovingEnemy {

    public StubEnemy(int id, int row, int col, int hp, int pointValue) {
        super(id, row, col, hp, pointValue);
    }

    // Convenience constructor with default health and points
    public StubEnemy(int id, int row, int col) {
        this(id, row, col, 1, 10);
    }

    public void setFacing(Direction dir) {
        this.facingDirection = dir;
    }

    public void setPosition(int r, int c) {
        this.row = r;
        this.col = c;
    }

    // No-op overrides to prevent complex logic during isolated unit testing
    @Override
    public void tick(Board board, Echo7 target) {}

    @Override
    public void draw(Graphics2D g2d, int cellSize) {}
}