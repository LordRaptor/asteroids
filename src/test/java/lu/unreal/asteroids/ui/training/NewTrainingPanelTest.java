package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import lu.unreal.asteroids.training.RunFolder;
import lu.unreal.asteroids.training.RunLockedException;
import lu.unreal.asteroids.training.TrainingRun;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NewTrainingPanelTest {
    @TempDir
    private Path root;
    private final CompletableFuture<TrainingRun> created = new CompletableFuture<>();

    @Test
    void rejectsBadInput() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(root, created::complete, () -> { });
            assertTrue(panel.check());
            type(panel, "name", "  ");
            type(panel, "seed", "abc");
            type(panel, "population", "1");
            type(panel, "games", "99999999999999");
            click(panel, "Start training");
            for (String field : new String[] {"name", "seed", "population", "games"}) {
                assertFalse(error(panel, field).isBlank(), field);
            }
            type(panel, "name", "Good");
            assertFalse(panel.check());
            assertTrue(error(panel, "name").isBlank());
            assertFalse(error(panel, "seed").isBlank());
            Records.paint(panel, 1280, 900);
            Records.paint(panel, 320, 240);
        });
        try (var files = Files.list(root)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void createsTheRun() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(root, created::complete, () -> { });
            type(panel, "name", "My run");
            type(panel, "seed", "-7");
            type(panel, "population", "20");
            type(panel, "games", "3");
            click(panel, "Start training");
        });
        try (TrainingRun run = created.get(20, TimeUnit.SECONDS)) {
            assertEquals("My run", run.settings().name());
            assertEquals(-7, run.settings().seed());
            assertEquals(20, run.settings().population());
            assertEquals(3, run.settings().gamesPerPlayer());
        }
    }

    @Test
    void failureIsExplainedAndCanBeRepeated() throws Exception {
        Path file = Files.createFile(root.resolve("not a folder"));
        NewTrainingPanel[] panel = new NewTrainingPanel[1];
        onSwingThread(() -> {
            panel[0] = new NewTrainingPanel(file, created::complete, () -> { });
            click(panel[0], "Start training");
            assertFalse(find(panel[0], JButton.class, "Start training").isEnabled());
        });
        boolean[] enabled = new boolean[1];
        while (!enabled[0]) {
            Thread.sleep(5);
            onSwingThread(() -> enabled[0] = find(panel[0], JButton.class, "Start training").isEnabled());
        }
        onSwingThread(() -> assertTrue(find(panel[0], JTextArea.class, "message").getText().contains("try again")));
    }

    @Test
    void leavingWhileTheRunIsCreatedClosesIt() throws Exception {
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(root, created::complete, () -> { });
            type(panel, "name", "run");
            click(panel, "Start training");
            click(panel, "Back");
        });
        long end = System.nanoTime() + 20_000_000_000L;
        boolean closed = false;
        while (!closed) {
            assertTrue(System.nanoTime() < end);
            Thread.sleep(20);
            if (!RunFolder.list(root).isEmpty()) {
                try {
                    TrainingRun.open(root.resolve("run"), 1).close();
                    closed = true;
                } catch (RunLockedException e) {
                    // Not closed yet.
                }
            }
        }
        assertFalse(created.isDone());
    }

    private static void type(NewTrainingPanel panel, String field, String text) {
        find(panel, JTextField.class, field).setText(text);
    }

    private static String error(NewTrainingPanel panel, String field) {
        return find(panel, JLabel.class, field + "Error").getText();
    }

    private static void click(NewTrainingPanel panel, String button) {
        find(panel, JButton.class, button).doClick(0);
    }
}
