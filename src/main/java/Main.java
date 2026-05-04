import engine.DifficultyConfig;
import engine.GamePanel;
import engine.MenuPanel;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;

/**
 * Entry point for the Neon Runner: Data Breach Protocol game.
 *
 * <p>This class initializes the main application window and manages
 * transitions between the {@link MenuPanel} (difficulty selection)
 * and {@link GamePanel} (active gameplay session).
 *
 * <h2>Flow (Batch 5)</h2>
 * <ol>
 *   <li>Display {@code MenuPanel} where the player selects a difficulty and presses ENTER.</li>
 *   <li>Swap to {@code GamePanel} initialized with the chosen {@link DifficultyConfig}.</li>
 *   <li>From the pause menu, the "Main Menu" option returns to a fresh {@code MenuPanel} instance.</li>
 * </ol>
 *
 * <h3>Compile and Run</h3>
 * <pre>{@code
 * javac -d out enums/*.java tiles/*.java board/*.java \
 *               characters/*.java engine/*.java Main.java
 * java -cp out Main
 * }</pre>
 *
 * <h3>In-Game Controls</h3>
 * <ul>
 *   <li>WASD / Arrows — Move ECHO-7</li>
 *   <li>SPACE — Fire EMP Blaster</li>
 *   <li>SHIFT — Sprint</li>
 *   <li>E — Dash</li>
 *   <li>Q — Ghost Protocol</li>
 *   <li>Z — Shield toggle</li>
 *   <li>P / ESC — Pause / Resume</li>
 *   <li>F — Toggle fog-of-war debug</li>
 *   <li>R — Restart (disabled on NIGHTMARE)</li>
 * </ul>
 */
public class Main {

    /**
     * Launches the application on the Swing Event Dispatch Thread.
     *
     * <p>Creates the top-level {@link JFrame}, configures it to exit on close,
     * and delegates immediately to {@link #showMenu(JFrame)} so the difficulty
     * selection screen is the first thing the player sees.</p>
     *
     * @param args command-line arguments (not used)
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("CMPT 276 - Neon Runner: Data Breach Protocol");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setResizable(true);

            showMenu(frame);

            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    /**
     * Replaces the frame's content with the main menu screen.
     *
     * <p>Constructs a {@link MenuPanel} and registers a callback so that when
     * the player confirms their difficulty selection the menu is stopped and
     * {@link #showGame(JFrame, DifficultyConfig)} is called with the chosen
     * configuration. The frame is re-packed to fit the menu's preferred size
     * and keyboard focus is transferred to the panel.</p>
     *
     * @param frame the top-level window that hosts all panels
     */
    private static void showMenu(JFrame frame) {
        MenuPanel[] menuRef = new MenuPanel[1];
        menuRef[0] = new MenuPanel(() -> {
            DifficultyConfig chosen = menuRef[0].getSelectedDifficulty();
            menuRef[0].stop();
            showGame(frame, chosen);
        });

        frame.getContentPane().removeAll();
        frame.getContentPane().add(menuRef[0]);
        frame.pack();
        menuRef[0].requestFocusInWindow();
    }

    /**
     * Replaces the frame's content with the game screen and starts a new game.
     *
     * <p>Constructs a {@link GamePanel}, applies the player's chosen
     * {@link DifficultyConfig}, and registers a callback that returns to the
     * main menu when requested. The panel is wrapped in a {@link JScrollPane}
     * so that the full 48x36 board and stats sidebar are reachable on smaller
     * displays; scroll bars appear only when the window is too small to show
     * everything at once.</p>
     *
     * <p>Focus management: the scroll pane and its scroll bars are marked
     * non-focusable so that all keyboard events (arrow keys, WASD) are
     * delivered directly to the {@link GamePanel}, even when the player has
     * scrolled away from the default viewport position.</p>
     *
     * <p>Frame sizing: the window is set to the game's preferred size plus a
     * small border allowance, but is capped at the usable screen bounds
     * (excluding the OS taskbar) so it never extends off-screen on low-
     * resolution displays.</p>
     *
     * @param frame      the top-level window that hosts all panels
     * @param difficulty the {@link DifficultyConfig} selected by the player
     *                   on the menu screen
     */
    private static void showGame(JFrame frame, DifficultyConfig difficulty) {
        GamePanel game = new GamePanel();
        game.setDifficulty(difficulty);
        game.setOnMainMenu(() -> SwingUtilities.invokeLater(() -> showMenu(frame)));

        JScrollPane scroll = new JScrollPane(game,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(java.awt.Color.BLACK);

        scroll.setFocusable(false);
        scroll.getVerticalScrollBar().setFocusable(false);
        scroll.getHorizontalScrollBar().setFocusable(false);

        frame.getContentPane().removeAll();
        frame.getContentPane().add(scroll);

        Dimension pref = game.getPreferredSize();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();

        int frameW = Math.min(pref.width + 20, screen.width);
        int frameH = Math.min(pref.height + 40, screen.height);
        frame.setSize(frameW, frameH);
        frame.setLocationRelativeTo(null);

        game.requestFocusInWindow();
        game.startGame();
    }
}
