package engine;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import javax.swing.JPanel;

/**
 * Difficulty-selection menu shown before gameplay starts.
 *
 * <p>Displays the title, a difficulty selector (arrow keys or A/D),
 * a key bindings reference, and a START prompt.</p>
 *
 * <p>Flow: {@code Main} creates {@code MenuPanel} → user picks difficulty
 * and presses ENTER → {@code MenuPanel} fires the {@code onStart} callback
 * → {@code Main} swaps to {@code GamePanel}.</p>
 */
public class MenuPanel extends JPanel implements KeyListener {

    private static final Color BG = new Color(3, 8, 14);
    private static final Color CYAN = new Color(0, 245, 255);
    private static final Color DIM = new Color(40, 80, 100);
    private static final Color WHITE = new Color(220, 235, 240);
    private static final Color RED_C = new Color(255, 60, 60);
    private static final Color GOLD      = new Color(255, 215,   0);
    private static final Color GREEN_C   = new Color(  0, 220, 100);
    private static final Color ORANGE_C  = new Color(255, 160,  40);

    private static final Color[] DIFF_COLS = {
        new Color(60, 220, 100),
        new Color(0, 245, 255),
        new Color(255, 160, 40),
        new Color(255, 60, 60)
    };

    private final DifficultyConfig[] levels = DifficultyConfig.values();
    private int selectedIndex = 1;

    private final Runnable onStart;
    private final javax.swing.Timer repaintTimer;

    /**
     * Creates a menu panel and starts its repaint timer.
     *
     * @param onStart callback executed when the player confirms start
     */
    public MenuPanel(Runnable onStart) {
        this.onStart = onStart;
        setPreferredSize(new Dimension(1170, 660));
        setFocusable(true);
        setBackground(BG);
        addKeyListener(this);
        repaintTimer = new javax.swing.Timer(16, e -> repaint());
        repaintTimer.start();
    }

    /**
     * Returns the currently highlighted difficulty.
     *
     * @return selected difficulty configuration
     */
    public DifficultyConfig getSelectedDifficulty() {
        return levels[selectedIndex];
    }

    /**
     * Stops the menu repaint timer when leaving the menu.
     */
    public void stop() {
        repaintTimer.stop();
    }
    /**
     * Renders the full menu screen: animated background grid, title with glow effect,
     * difficulty cards, a key bindings reference, the pulsing START prompt,
     * an arrow-key hint, and a course badge.
     *
     * @param g the graphics context provided by Swing
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int cx = w / 2;
        long t = System.currentTimeMillis();

        g2.setColor(new Color(10, 20, 30));
        g2.fillRect(0, 0, w, h);

        g2.setColor(new Color(12, 28, 42, 60));
        for (int x = 0; x < w; x += 20) g2.drawLine(x, 0, x, h);
        for (int y = 0; y < h; y += 20) g2.drawLine(0, y, w, y);

        int glowAlpha = (int) (Math.abs(Math.sin(t / 1800.0)) * 30 + 20);
        g2.setColor(new Color(0, 200, 220, glowAlpha));
        g2.setFont(new Font("Monospaced", Font.BOLD, 52));
        FontMetrics fm52 = g2.getFontMetrics();
        String title = "NEON RUNNER";
        int tx = cx - fm52.stringWidth(title) / 2;
        for (int d = 4; d >= 1; d--) g2.drawString(title, tx - d, 88 - d);
        g2.setColor(CYAN);
        g2.drawString(title, tx, 88);

        g2.setFont(new Font("Monospaced", Font.PLAIN, 15));
        g2.setColor(new Color(0, 140, 160));
        String sub = "DATA BREACH PROTOCOL";
        g2.drawString(sub, cx - g2.getFontMetrics().stringWidth(sub) / 2, 112);

        g2.setColor(new Color(0, 80, 100, 160));
        g2.fillRect(cx - 180, 124, 360, 2);

        g2.setFont(new Font("Monospaced", Font.BOLD, 13));
        g2.setColor(DIM);
        String sel = "SELECT DIFFICULTY";
        g2.drawString(sel, cx - g2.getFontMetrics().stringWidth(sel) / 2, 158);

        int cardW = 160, cardH = 74, gap = 12;
        int totalW = levels.length * cardW + (levels.length - 1) * gap;
        int cardStartX = cx - totalW / 2;
        int cardY = 172;

        for (int i = 0; i < levels.length; i++) {
            DifficultyConfig dcfg = levels[i];
            boolean selected = (i == selectedIndex);
            Color dcol = DIFF_COLS[i];
            int x = cardStartX + i * (cardW + gap);
            int cx2 = cardStartX + i * (cardW + gap);

            if (selected) {
                g2.setColor(new Color(dcol.getRed(), dcol.getGreen(), dcol.getBlue(), 30));
                g2.fillRoundRect(x, cardY, cardW, cardH, 8, 8);
                g2.setColor(dcol);
                g2.setStroke(new BasicStroke(2f));
                g2.drawRoundRect(x, cardY, cardW, cardH, 8, 8);
                g2.setStroke(new BasicStroke(1f));
            } else {
                g2.setColor(new Color(15, 28, 38));
                g2.fillRoundRect(x, cardY, cardW, cardH, 8, 8);
                g2.setColor(new Color(dcol.getRed(), dcol.getGreen(), dcol.getBlue(), 80));
                g2.drawRoundRect(x, cardY, cardW, cardH, 8, 8);
            }

            g2.setFont(new Font("Monospaced", Font.BOLD, selected ? 15 : 13));
            g2.setColor(selected ? dcol : new Color(dcol.getRed(), dcol.getGreen(), dcol.getBlue(), 160));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(dcfg.label, x + cardW / 2 - fm.stringWidth(dcfg.label) / 2, cardY + 24);

            String spd = "SPD  " + dcfg.speedMultiplier + "x";
            g2.setFont(new Font("Monospaced", Font.PLAIN, 11));
            g2.setColor(selected ? WHITE : DIM);
            g2.drawString(spd, x + cardW / 2 - g2.getFontMetrics().stringWidth(spd) / 2, cardY + 42);

            String extra = dcfg.hasTimeout() ? "TIMEOUT  6 MIN" : "NO TIMEOUT";
            g2.setFont(new Font("Monospaced", Font.PLAIN, 10));
            g2.setColor(selected ? (dcfg.permadeath ? RED_C : DIM) : new Color(40, 60, 75));
            g2.drawString(extra, x + cardW / 2 - g2.getFontMetrics().stringWidth(extra) / 2, cardY + 57);

            if (dcfg.permadeath) {
                g2.setFont(new Font("Monospaced", Font.BOLD, 10));
                g2.setColor(selected ? RED_C : new Color(120, 30, 30));
                String pd = "PERMADEATH";
                g2.drawString(pd, x + cardW / 2 - g2.getFontMetrics().stringWidth(pd) / 2, cardY + 70);
            }

            if (selected) {
                int pulse = (int)(Math.abs(Math.sin(t / 400.0)) * 40 + 200);
                g2.setColor(new Color(dcol.getRed(), dcol.getGreen(), dcol.getBlue(), pulse));
                g2.setFont(new Font("Monospaced", Font.BOLD, 14));
                g2.drawString("\u25B2", cx2 + cardW / 2 - 5, cardY - 6);
            }
        }

        DifficultyConfig chosen = levels[selectedIndex];
        Color chosenCol = DIFF_COLS[selectedIndex];
        g2.setFont(new Font("Monospaced", Font.PLAIN, 12));
        g2.setColor(chosenCol);
        String desc = diffDescription(chosen);
        g2.drawString(desc, cx - g2.getFontMetrics().stringWidth(desc) / 2, cardY + cardH + 22);

        g2.setColor(new Color(0, 60, 80, 120));
        g2.fillRect(cx - 240, cardY + cardH + 34, 480, 1);

        int bx  = cx - 230;
        int by  = cardY + cardH + 52;
        int col2 = bx + 240;

        g2.setFont(new Font("Monospaced", Font.BOLD, 11));
        g2.setColor(DIM);
        g2.drawString("KEY BINDINGS", bx, by);
        g2.drawString("ABILITIES", col2, by);
        by += 18;

        String[][] kb = {
            {"WASD / ARROWS", "Move ECHO-7"},
            {"SPACE",         "Fire EMP Blaster"},
            {"P / ESC",       "Pause game"},
            {"R",             "Restart (from pause)"},
        };
        String[][] ab = {
            {"SHIFT",  "Sprint  (costs 5pts,  3-tick cd)"},
            {"E",      "Dash    (costs 25pts, 8-tick cd)"},
            {"Q",      "Ghost   (15-tick invulnerable)"},
            {"Z",      "Shield  (toggle)"},
        };

        g2.setFont(new Font("Monospaced", Font.PLAIN, 11));
        for (int i = 0; i < kb.length; i++) {
            g2.setColor(CYAN);
            g2.drawString(kb[i][0], bx, by + i * 16);
            g2.setColor(new Color(140, 170, 185));
            g2.drawString(kb[i][1], bx + 110, by + i * 16);
        }
        for (int i = 0; i < ab.length; i++) {
            g2.setColor(GOLD);
            g2.drawString(ab[i][0], col2, by + i * 16);
            g2.setColor(new Color(140, 170, 185));
            g2.drawString(ab[i][1], col2 + 60, by + i * 16);
        }

        int footY = by + (kb.length - 1) * 16 + 30;
        g2.setColor(new Color(0, 60, 80, 120));
        g2.fillRect(cx - 240, footY, 480, 1);

        int startAlpha = (int)(Math.abs(Math.sin(t / 600.0)) * 120 + 135);
        g2.setFont(new Font("Monospaced", Font.BOLD, 18));
        g2.setColor(new Color(chosenCol.getRed(), chosenCol.getGreen(), chosenCol.getBlue(), startAlpha));
        String startStr = "[ ENTER ]  START  //  " + chosen.label;
        g2.drawString(startStr, cx - g2.getFontMetrics().stringWidth(startStr) / 2, footY + 28);

        g2.setFont(new Font("Monospaced", Font.PLAIN, 10));
        g2.setColor(DIM);
        String hint = "\u2190 \u2192  or  A / D  to change difficulty";
        g2.drawString(hint, cx - g2.getFontMetrics().stringWidth(hint) / 2, footY + 46);

        g2.setFont(new Font("Monospaced", Font.PLAIN, 9));
        g2.setColor(new Color(30, 55, 70));
        g2.drawString("CMPT 276  \u00B7  SIMON FRASER UNIVERSITY  \u00B7  PHASE 2", cx - 155, footY + 64);
    }

    /**
     * Resolves the one-line description text for a difficulty card.
     *
     * @param d difficulty preset
     * @return short description shown under the cards
     */
    private String diffDescription(DifficultyConfig d) {
        switch (d) {
            case TRAINING:
                return "Slower enemies, no timeout - learn the map";
            case STANDARD:
                return "Balanced challenge - recommended for first run";
            case HARD:
                return "Faster enemies + 6-minute extraction deadline";
            case NIGHTMARE:
                return "1.5x speed, permadeath, 6-min timeout - no mercy";
            default:
                return "";
        }
    }

    /**
     * Processes menu navigation and start controls.
     *
     * @param e keyboard event
     */
    @Override
    public void keyPressed(KeyEvent e) {
        int key = e.getKeyCode();
        if (key == KeyEvent.VK_LEFT || key == KeyEvent.VK_A) {
            selectedIndex = (selectedIndex - 1 + levels.length) % levels.length;
        } else if (key == KeyEvent.VK_RIGHT || key == KeyEvent.VK_D) {
            selectedIndex = (selectedIndex + 1) % levels.length;
        } else if (key == KeyEvent.VK_ENTER || key == KeyEvent.VK_SPACE) {
            onStart.run();
        }
        repaint();
    }

    /** No-op key release handler required by {@link KeyListener}. */
    @Override
    public void keyReleased(KeyEvent e) { }

    /** No-op key typed handler required by {@link KeyListener}. */
    @Override
    public void keyTyped(KeyEvent e) { }
}
