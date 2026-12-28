package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.await;
import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static lu.unreal.asteroids.ui.training.Records.record;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import lu.unreal.asteroids.training.OldRuns;
import lu.unreal.asteroids.training.RunLockedException;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.ui.Screens;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/** The way between the screens, and closing the window, without a window. It is here to use a fake training. */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ScreensTest {
    @TempDir
    private Path root;
    private final AtomicInteger left = new AtomicInteger();
    private final FakeTraining training = new FakeTraining();
    private Screens screens;

    @Test
    void continuedRunWaitsForStart() throws Exception {
        TrainingRun.create(root, new RunSettings("run", 1, 2, 1, World.RULES_VERSION, Worlds.RULES, Instant.now()), 1)
                .close();
        open();
        click("Continue training");
        await(() -> text(JTextArea.class, "message").contains("opens paused"));
        click("Open");
        await(() -> shows(JLabel.class, "status"));
        assertEquals("Paused before the first generation.", text(JLabel.class, "status"));
        close();
        await(() -> left.get() == 1);
        TrainingRun.open(root.resolve("run"), 1).close();
    }

    @Test
    void newRunStartsAtOnce() throws Exception {
        open();
        click("New training");
        onSwingThread(() -> {
            find(screens, JTextField.class, "name").setText("run");
            find(screens, JTextField.class, "population").setText("2");
            find(screens, JTextField.class, "games").setText("1");
        });
        click("Start training");
        await(() -> shows(JLabel.class, "status"));
        assertTrue(text(JLabel.class, "status").startsWith("Training: "));
        close();
        await(() -> left.get() == 1);
    }

    @Test
    void aPlayerOfAnOldRunStartsANewOne() throws Exception {
        Path old = OldRuns.copy(OldRuns.FORMAT_7, root);
        open();
        click("Continue training");
        await(() -> text(JTextArea.class, "message").contains("opens paused"));
        click("Players\u2026");
        await(() -> shows(JButton.class, "startFrom"));
        onSwingThread(() -> {
            assertEquals("Start new training from generation 95", find(screens, JButton.class, "startFrom").getText());
            find(screens, HistoryPanel.class, null).table().setRowSelectionInterval(0, 0); // The newest one.
            Records.paint(screens, 1280, 900);
            Records.paint(screens, 320, 240);
        });
        assertTrue(text(JTextArea.class, "message").contains("lines are missing"));
        click("startFrom");
        click("Back");
        await(() -> shows(JButton.class, "startFrom"));
        onSwingThread(() -> find(screens, HistoryPanel.class, null).table().setRowSelectionInterval(0, 0));
        click("startFrom");
        assertTrue(text(JLabel.class, "origin").contains("generation 400 of \u201climit-602\u201d"));
        onSwingThread(() -> {
            find(screens, JTextField.class, "name").setText("run");
            find(screens, JTextField.class, "population").setText("2");
            find(screens, JTextField.class, "games").setText("1");
        });
        click("Start training");
        await(() -> shows(JLabel.class, "status"));
        close();
        await(() -> left.get() == 1);
        // On a busy computer, the window closes before the run does.
        await(() -> {
            try (TrainingRun run = TrainingRun.open(root.resolve("run"), 1)) {
                assertEquals(OldRuns.player(OldRuns.FORMAT_7, 400), run.settings().origin().orElseThrow());
                return true;
            } catch (RunLockedException e) {
                return false;
            }
        });
        assertTrue(Files.notExists(old.resolve("run.lock")), "the old run was only read");
    }

    @Test
    void closingTheMenuLeavesAtOnce() throws Exception {
        open();
        close();
        assertEquals(1, left.get());
    }

    @Test
    void closingGivesUpAfterAShortTimeAndSaysSo() throws Exception {
        openTraining();
        long start = System.nanoTime();
        close();
        close(); // Impatience must not cost a save that still works.
        assertEquals(0, left.get());
        await(() -> text(JTextArea.class, "problem").contains("trained again"));
        assertTrue(System.nanoTime() - start > 1_900_000_000L);
        assertEquals(0, left.get(), "the notice can be read");
        await(() -> left.get() == 1);
        assertTrue(System.nanoTime() - start < 15_000_000_000L);
        training.canClose.countDown();
    }

    @Test
    void givingUpNamesTheLastSaveError() throws Exception {
        openTraining();
        training.finish(record(0), new AccessDeniedException("trainer.json"));
        close();
        await(() -> text(JLabel.class, "status").startsWith("Closing in a few seconds"));
        String notice = text(JTextArea.class, "problem");
        assertTrue(notice.contains("access denied: trainer.json"), notice);
        assertTrue(notice.contains("trained again"), notice);
        assertFalse(notice.contains("nother program"), notice);
        close();
        assertEquals(1, left.get());
        training.canClose.countDown();
    }

    @Test
    void noticeOfLostGenerationsCanBeSkipped() throws Exception {
        training.closeFailure = new IOException("the disk is full");
        training.canClose.countDown();
        openTraining();
        close();
        await(() -> text(JLabel.class, "status").startsWith("Closing in a few seconds"));
        assertTrue(text(JTextArea.class, "problem").contains("the disk is full"));
        assertEquals(0, left.get());
        close();
        assertEquals(1, left.get());
    }

    @Test
    void lateSaveClosesWithoutMoreWaiting() throws Exception {
        openTraining();
        close();
        await(() -> text(JTextArea.class, "problem").contains("trained again"));
        training.canClose.countDown();
        long start = System.nanoTime();
        await(() -> left.get() == 1);
        assertTrue(System.nanoTime() - start < 3_000_000_000L);
    }

    private void open() throws Exception {
        onSwingThread(() -> screens = new Screens(root, left::incrementAndGet));
    }

    private void openTraining() throws Exception {
        open();
        onSwingThread(() -> screens.showScreen(training.screen(true, () -> { })));
    }

    private void close() throws Exception {
        onSwingThread(() -> screens.close());
    }

    private void click(String button) throws Exception {
        onSwingThread(() -> find(screens, JButton.class, button).doClick(0));
    }

    private boolean shows(Class<? extends java.awt.Component> type, String name) throws Exception {
        boolean[] found = new boolean[1];
        onSwingThread(() -> {
            try {
                find(screens, type, name);
                found[0] = true;
            } catch (AssertionError e) {
                found[0] = false;
            }
        });
        return found[0];
    }

    private String text(Class<? extends java.awt.Component> type, String name) throws Exception {
        String[] text = new String[1];
        onSwingThread(() -> text[0] = switch (find(screens, type, name)) {
            case JLabel label -> label.getText();
            case JTextArea area -> area.getText();
            default -> throw new AssertionError(name);
        });
        return text[0];
    }
}
