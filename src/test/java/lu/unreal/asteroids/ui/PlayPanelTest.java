package lu.unreal.asteroids.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.util.Arrays;
import javax.swing.JButton;
import javax.swing.JFrame;
import lu.unreal.asteroids.ui.training.Session;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

/** Plays without a window: the tests give the time and the keys. */
class PlayPanelTest {
    private static final long TICK = 20_000_000;
    private static final Session SESSION = new Session(Path.of("unused"));

    private long now;

    @Test
    void pausedGameStandsStillAndDoesNotCatchUp() throws Exception {
        onSwingThread(() -> {
            PlayPanel panel = new PlayPanel(() -> { }, Worlds.RULES, GameMode.LEVELS, SESSION);
            tick(panel, 10);
            long steps = panel.world().steps();
            assertTrue(steps > 0);
            panel.pressed(KeyEvent.VK_ESCAPE);
            panel.pressed(KeyEvent.VK_ESCAPE); // repeated by the keyboard
            assertFalse(panel.running());
            tick(panel, 100);
            assertEquals(steps, panel.world().steps());
            choose(panel, "Continue");
            assertTrue(panel.running());
            tick(panel, 1);
            assertEquals(steps, panel.world().steps());
            tick(panel, 1);
            assertEquals(steps + 1, panel.world().steps());
        });
    }

    @Test
    void survivalIsPlayedAgainAfterSurvival() throws Exception {
        onSwingThread(() -> {
            PlayPanel panel = new PlayPanel(() -> { }, Worlds.RULES, GameMode.SURVIVAL, SESSION);
            World first = panel.world();
            assertEquals(GameMode.SURVIVAL, first.mode());
            for (int i = 0; i < 1_000_000 && panel.running(); i++) {
                tick(panel, 1);
            }
            assertTrue(first.gameOver());
            choose(panel, "Play again");
            assertNotSame(first, panel.world());
            assertEquals(GameMode.SURVIVAL, panel.world().mode());
        });
    }

    @Test
    void asteroidPointsAreSwitchedInThePauseAndStaySoForTheNextGame() throws Exception {
        onSwingThread(() -> {
            Session session = new Session(Path.of("unused"));
            assertTrue(session.asteroidPoints());
            PlayPanel panel = paused(new PlayPanel(() -> { }, Worlds.RULES, GameMode.LEVELS, session));
            choose(panel, "Asteroid points: on");
            assertFalse(session.asteroidPoints());
            assertFalse(panel.running(), "the menu stays open");
            PlayPanel next = paused(new PlayPanel(() -> { }, Worlds.RULES, GameMode.SURVIVAL, session));
            choose(next, "Asteroid points: off");
            assertTrue(session.asteroidPoints());
        });
    }

    @Test
    void lostFocusPausesAndReleasesTheKeys() throws Exception {
        onSwingThread(() -> {
            PlayPanel panel = new PlayPanel(() -> { }, Worlds.RULES, GameMode.LEVELS, SESSION);
            panel.pressed(KeyEvent.VK_LEFT);
            tick(panel, 5);
            assertEquals(Turn.LEFT, panel.world().lastControls().turn());
            panel.focusLost();
            assertFalse(panel.running());
            choose(panel, "Continue");
            tick(panel, 5);
            assertEquals(Controls.IDLE, panel.world().lastControls());
        });
    }

    @Test
    void gameOverOffersAnotherGameAndTheMenu() throws Exception {
        onSwingThread(() -> {
            int[] menus = new int[1];
            PlayPanel panel = new PlayPanel(() -> menus[0]++, Worlds.RULES, GameMode.LEVELS, SESSION);
            World first = panel.world();
            for (int i = 0; i < 1_000_000 && panel.running(); i++) {
                tick(panel, 1);
            }
            assertTrue(first.gameOver());
            panel.pressed(KeyEvent.VK_ESCAPE);
            assertFalse(panel.running());
            choose(panel, "Menu");
            assertEquals(1, menus[0]);
            choose(panel, "Play again");
            assertTrue(panel.running());
            assertNotSame(first, panel.world());
            assertNotEquals(first.seed(), panel.world().seed());
        });
    }

    @Test
    void escapeAlsoContinues() throws Exception {
        onSwingThread(() -> {
            PlayPanel panel = new PlayPanel(() -> { }, Worlds.RULES, GameMode.LEVELS, SESSION);
            panel.pressed(KeyEvent.VK_ESCAPE);
            panel.released(KeyEvent.VK_ESCAPE);
            assertFalse(panel.running());
            panel.pressed(KeyEvent.VK_ESCAPE);
            assertTrue(panel.running());
        });
    }

    @Test
    void timerPlaysOnlyWhileThePanelIsShown() throws Exception {
        PlayPanel panel = shownPanel();
        assertTrue(advances(panel, 5000), "after showing");
        onSwingThread(() -> {
            choose(paused(panel), "Continue");
            assertTrue(panel.running());
        });
        assertTrue(advances(panel, 5000), "after a pause");
        onSwingThread(panel::removeNotify);
        assertFalse(advances(panel, 300), "after removal");
    }

    @Test
    void keysReachThePanelOnlyWhileItIsShown() throws Exception {
        PlayPanel panel = shownPanel();
        onSwingThread(() -> {
            type(panel, KeyEvent.VK_ESCAPE);
            assertFalse(panel.running());
            type(panel, KeyEvent.VK_ESCAPE);
            assertTrue(panel.running());
            panel.removeNotify();
            type(panel, KeyEvent.VK_ESCAPE);
            assertTrue(panel.running());
        });
    }

    /** Needs a display, but the window is never made visible. */
    @Test
    void windowReportsLostFocusToThePanel() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        onSwingThread(() -> {
            JFrame window = new JFrame();
            window.setAutoRequestFocus(false);
            window.setExtendedState(Frame.ICONIFIED);
            PlayPanel panel = new PlayPanel(() -> { }, Worlds.RULES, GameMode.LEVELS, SESSION);
            window.add(panel);
            int before = window.getWindowFocusListeners().length;
            window.addNotify();
            try {
                assertEquals(before + 1, window.getWindowFocusListeners().length);
                for (WindowFocusListener listener : window.getWindowFocusListeners()) {
                    listener.windowLostFocus(new WindowEvent(window, WindowEvent.WINDOW_LOST_FOCUS));
                }
                assertFalse(panel.running());
                window.remove(panel);
                assertEquals(before, window.getWindowFocusListeners().length);
            } finally {
                window.dispose();
            }
        });
    }

    /** A panel that behaves as if it was in a window. */
    private static PlayPanel shownPanel() throws Exception {
        PlayPanel[] panel = new PlayPanel[1];
        onSwingThread(() -> {
            panel[0] = new PlayPanel(() -> { }, Worlds.RULES, GameMode.LEVELS, SESSION);
            panel[0].addNotify();
        });
        return panel[0];
    }

    private static PlayPanel paused(PlayPanel panel) {
        panel.pressed(KeyEvent.VK_ESCAPE);
        panel.released(KeyEvent.VK_ESCAPE);
        assertFalse(panel.running());
        return panel;
    }

    /** Waits until the game goes on by itself, or until the time is up. */
    private static boolean advances(PlayPanel panel, int millis) throws Exception {
        long[] steps = new long[2];
        onSwingThread(() -> steps[0] = panel.world().steps());
        long end = System.nanoTime() + millis * 1_000_000L;
        do {
            Thread.sleep(20);
            onSwingThread(() -> steps[1] = panel.world().steps());
        } while (steps[1] == steps[0] && System.nanoTime() < end);
        return steps[1] > steps[0];
    }

    /** Sends a key the way Swing does, but only inside this program. */
    private static void type(PlayPanel panel, int keyCode) {
        for (int id : new int[] {KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED}) {
            KeyboardFocusManager.getCurrentKeyboardFocusManager()
                    .dispatchEvent(new KeyEvent(panel, id, 0, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
        }
    }

    private void tick(PlayPanel panel, int times) {
        for (int i = 0; i < times; i++) {
            now += TICK;
            panel.tick(now);
        }
    }

    private static void choose(PlayPanel panel, String entry) {
        TextMenu menu = (TextMenu) panel.getComponent(0);
        Arrays.stream(menu.getComponents())
                .filter(component -> component instanceof JButton button && button.getName().equals(entry))
                .map(JButton.class::cast)
                .findFirst().orElseThrow()
                .doClick(0);
    }

    private static void onSwingThread(Runnable test) throws Exception {
        try {
            EventQueue.invokeAndWait(test);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            throw e;
        }
    }
}
