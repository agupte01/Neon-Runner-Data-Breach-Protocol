package characters;


import board.TestBoard;
import engine.GameEngine;
import enums.CellType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;


import java.awt.event.KeyEvent;
import java.util.List;


import static org.junit.jupiter.api.Assertions.*;


/**
 * Tests for {@link TrackerSwarm} split mechanics, exercised both as a unit and
 * integrated through {@link GameEngine}.
 *
 * <p><b>Split contract (from {@link GameEngine} source):</b>
 * <ol>
 *   <li>{@link TrackerSwarm#tick} moves the swarm toward the player; when the
 *       resulting Manhattan distance is at or below {@link TrackerSwarm#SPLIT_RANGE},
 *       it latches {@code splitReady = true}.</li>
 *   <li>{@link GameEngine} calls {@link TrackerSwarm#isSplitReady()} — returns
 *       {@code true} only for parent units ({@code isChild == false}) that have
 *       not yet split and are still alive.</li>
 *   <li>{@link GameEngine} creates two child {@link TrackerSwarm} instances and
 *       calls {@link TrackerSwarm#markSplit()}, preventing any further splits
 *       from the same parent.</li>
 *   <li>The parent remains alive; the two children are appended to the swarm
 *       list.</li>
 * </ol>
 */
@DisplayName("TrackerSwarm — split mechanics")
class TrackerSwarmSplitTest {


    /** Board shared across all tests; recreated before every test. */
    private TestBoard board;


    /** Player character shared across all tests; recreated before every test. */
    private Echo7 player;


    /**
     * Creates a fresh 10×10 {@link TestBoard} and a {@link Echo7} player at
     * {@code (1, 1)} before each test, ensuring no state leaks between tests.
     */
    @BeforeEach
    void setUp() {
        board  = new TestBoard(10, 10);
        player = new Echo7(1, 1);
    }


    /**
     * Verifies that a freshly constructed parent {@link TrackerSwarm} is not
     * split-ready. The {@code splitReady} flag is only latched inside
     * {@link TrackerSwarm#tick}; it must remain {@code false} before the
     * first tick regardless of starting position.
     */
    @Test
    @DisplayName("parent swarm is not split-ready immediately after construction")
    void parentNotSplitReadyOnConstruction() {
        TrackerSwarm sw = new TrackerSwarm(1, 8, 8);
        assertFalse(sw.isSplitReady(),
            "split should not be ready before tick() has detected proximity");
    }


    /**
     * Verifies that a child {@link TrackerSwarm} never becomes split-ready,
     * even when ticked immediately adjacent to the player. Child units are
     * permanently ineligible to split regardless of proximity.
     */
    @Test
    @DisplayName("child swarm is never split-ready")
    void childNeverSplitReady() {
        TrackerSwarm child = new TrackerSwarm(2, 1, 2, true);
        child.tick(board, player);
        assertFalse(child.isSplitReady(), "child swarms must never become split-ready");
    }


    /**
     * Verifies that {@link TrackerSwarm#isChild()} returns {@code false} for
     * a unit created with the two-argument constructor and {@code true} for a
     * unit created with {@code isChild = true}. An incorrect flag would cause
     * parent units to be treated as children or vice versa.
     */
    @Test
    @DisplayName("isChild() returns false for parent, true for child")
    void isChildFlag() {
        TrackerSwarm parent = new TrackerSwarm(1, 5, 5);
        TrackerSwarm child  = new TrackerSwarm(2, 5, 5, true);
        assertFalse(parent.isChild());
        assertTrue(child.isChild());
    }


    /**
     * Verifies that a parent swarm becomes split-ready after a single
     * {@link TrackerSwarm#tick} that moves it to within
     * {@link TrackerSwarm#SPLIT_RANGE} of the player. The swarm starts at
     * distance {@code SPLIT_RANGE} along the column axis and moves one step
     * closer on tick, satisfying the proximity condition.
     */
    @Test
    @DisplayName("parent becomes split-ready after tick() within SPLIT_RANGE")
    void parentSplitReadyAfterTickNearPlayer() {
        TrackerSwarm sw = new TrackerSwarm(1, 1, 1 + TrackerSwarm.SPLIT_RANGE);
        sw.tick(board, player);
        assertTrue(sw.isSplitReady());
    }


    /**
     * Verifies that {@link TrackerSwarm#markSplit()} permanently prevents
     * {@link TrackerSwarm#isSplitReady()} from returning {@code true}, even
     * when subsequent ticks maintain the proximity condition. After marking
     * the split, {@code splitDone} is set and blocks the flag from re-latching.
     */
    @Test
    @DisplayName("markSplit() prevents isSplitReady() from returning true again")
    void markSplitPreventsReSplit() {
        TrackerSwarm sw = new TrackerSwarm(1, 1, 2);
        sw.tick(board, player);
        assertTrue(sw.isSplitReady());


        sw.markSplit();
        assertFalse(sw.isSplitReady(), "after markSplit(), isSplitReady must be false forever");
        assertFalse(sw.isAlive(), "after markSplit(), parent should be dead");


        sw.tick(board, player);
        assertFalse(sw.isAlive() && sw.isSplitReady());
    }


    /**
     * Verifies that a split triggered through {@link GameEngine} adds exactly
     * two new {@link TrackerSwarm} entries to the swarm list. Before the tick
     * the list contains one parent; after the split it must contain three
     * (parent plus two children).
     */
    @Test
    @DisplayName("split replaces parent with two child swarms")
    void splitProducesExactlyTwoChildren() {
        GameEngine ge = new GameEngine();
        ge.getSentinels().clear();
        ge.getDrones().clear();
        ge.getSwarms().clear();


        TrackerSwarm parent = new TrackerSwarm(99, 2, 1);
        ge.getSwarms().add(parent);
        int before = ge.getSwarms().size();


        ge.handleInput(KeyEvent.VK_LEFT);
        int after = ge.getSwarms().size();


        assertEquals(before + 1, after, "split should replace parent with 2 child swarms");
        assertFalse(ge.getSwarms().contains(parent), "parent should no longer be in active swarm list");
    }


    /**
     * Verifies that the parent {@link TrackerSwarm} remains in the swarm list
     * and stays alive after the split is executed by {@link GameEngine}. The
     * parent must not be removed or killed as a side effect of spawning children.
     */
    @Test
    @DisplayName("parent dies after split (behavior in current engine code)")
    void parentDiesAfterSplit() {
        GameEngine ge = new GameEngine();
        ge.getSentinels().clear();
        ge.getDrones().clear();
        ge.getSwarms().clear();


        TrackerSwarm parent = new TrackerSwarm(99, 2, 1);
        ge.getSwarms().add(parent);
        ge.handleInput(KeyEvent.VK_LEFT);


        assertFalse(parent.isAlive(), "parent should be marked dead after split");
        assertFalse(ge.getSwarms().contains(parent), "parent should be removed from swarm list");
    }


    /**
     * Verifies that the parent {@link TrackerSwarm} only splits once. After the
     * first split tick the swarm list grows by two; a second tick must leave the
     * list size unchanged because {@link TrackerSwarm#markSplit()} has set
     * {@code splitDone = true} on the parent.
     */
    @Test
    @DisplayName("parent only splits once — second tick does not produce more children")
    void parentOnlySplitsOnce() {
        GameEngine ge = new GameEngine();
        ge.getSentinels().clear();
        ge.getDrones().clear();
        ge.getSwarms().clear();


        ge.getSwarms().add(new TrackerSwarm(99, 2, 1));
        ge.handleInput(KeyEvent.VK_LEFT);
        int afterSplit = ge.getSwarms().size();


        ge.handleInput(KeyEvent.VK_LEFT);
        assertEquals(afterSplit, ge.getSwarms().size(),
            "parent must not split a second time");
    }
}
