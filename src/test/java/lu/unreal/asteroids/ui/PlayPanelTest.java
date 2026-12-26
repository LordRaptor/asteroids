package lu.unreal.asteroids.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.EventQueue;
import java.awt.event.KeyEvent;
import java.lang.reflect.InvocationTargetException;
import java.util.Arrays;
import javax.swing.JButton;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import org.junit.jupiter.api.Test;

/** Plays without a window: the tests give the time and the keys. */
class PlayPanelTest {
    private static final long TICK = 20_000_000;

    private long now;

    @Test
    void pausedGameStandsStillAndDoesNotCatchUp() throws Exception {
        onSwingThread(() -> {
            PlayPanel panel = new PlayPanel(() -> { });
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
    void lostFocusPausesAndReleasesTheKeys() throws Exception {
        onSwingThread(() -> {
            PlayPanel panel = new PlayPanel(() -> { });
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
            PlayPanel panel = new PlayPanel(() -> menus[0]++);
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

    private void tick(PlayPanel panel, int times) {
        for (int i = 0; i < times; i++) {
            now += TICK;
            panel.tick(now);
        }
    }

    private static void choose(PlayPanel panel, String entry) {
        TextMenu menu = (TextMenu) panel.getComponent(0);
        Arrays.stream(menu.getComponents())
                .filter(component -> component instanceof JButton button && button.getText().equals(entry))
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
