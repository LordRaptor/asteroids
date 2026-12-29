package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.awt.Cursor;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JTextArea;
import lu.unreal.asteroids.training.OldRuns;
import lu.unreal.asteroids.training.Run;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.SavedPlayers;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class RunListPanelTest {
    @TempDir
    private Path root;
    private final CompletableFuture<Run> opened = new CompletableFuture<>();
    private final CompletableFuture<SavedPlayers> players = new CompletableFuture<>();
    private RunListPanel panel;

    @Test
    void emptyListSaysWhatToDo() throws Exception {
        show(root.resolve("missing"));
        awaitMessage("New training");
        assertFalse(Files.exists(root.resolve("missing")), "only looking must not create anything");
    }

    @Test
    void opensARun() throws Exception {
        create("run").close();
        show(root);
        awaitMessage("opens paused");
        open();
        try (Run run = opened.get(20, TimeUnit.SECONDS)) {
            assertEquals("run", run.settings().name());
        }
    }

    @Test
    void cursorShowsThatOpeningTakesTime() throws Exception {
        create("run").close();
        show(root);
        awaitMessage("opens paused");
        onSwingThread(() -> {
            find(panel, JButton.class, "Open").doClick(0);
            // The result can only arrive after this.
            assertEquals(Cursor.WAIT_CURSOR, panel.getCursor().getType());
        });
        opened.get(20, TimeUnit.SECONDS).close();
    }

    @Test
    void cursorIsNormalAgainAfterAFailure() throws Exception {
        try (TrainingRun _ = create("run")) {
            show(root);
            awaitMessage("opens paused");
            open();
            awaitMessage("already open");
            onSwingThread(() -> assertEquals(Cursor.DEFAULT_CURSOR, panel.getCursor().getType()));
        }
    }

    @Test
    void runInUseCanBeOpenedLater() throws Exception {
        try (TrainingRun run = create("run")) {
            show(root);
            awaitMessage("opens paused");
            open();
            awaitMessage("already open");
            assertFalse(opened.isDone());
            assertEquals("run", run.settings().name());
        }
        open();
        opened.get(20, TimeUnit.SECONDS).close();
    }

    @Test
    void damagedRunsAreExplained() throws Exception {
        TrainingRun run = create("run");
        for (int i = 0; i < 3; i++) {
            run.trainGeneration(() -> false);
        }
        run.close();
        Files.writeString(run.folder().resolve("trainer.json"), "{");
        Files.writeString(run.folder().resolve("trainer.json.bak"), "{");
        Files.createDirectory(root.resolve("broken"));
        Files.writeString(root.resolve("broken").resolve("run.json"), "{");
        show(root);
        awaitMessage("broken");
        open();
        awaitMessage("damaged");
        assertFalse(opened.isDone());
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 9, 99}) // Too old, older and newer.
    void runsOfAnotherVersionAreNotCalledDamaged(int format) throws Exception {
        TrainingRun run = create("run");
        run.close();
        Path settings = run.folder().resolve("run.json");
        Files.writeString(settings, Files.readString(settings).replaceFirst("\"format\": *\\d+", "\"format\": " + format));
        show(root);
        awaitMessage("opens paused");
        open();
        awaitMessage("Another version");
        awaitMessage("not damaged");
        onSwingThread(() -> assertEquals(format == 9,
                find(panel, JTextArea.class, "message").getText().contains("Players\u2026")));
        assertFalse(opened.isDone());
    }

    @Test
    void playersOfAnOlderVersionCanBeUsed() throws Exception {
        OldRuns.copy(OldRuns.FORMAT_8, root);
        show(root);
        awaitMessage("opens paused");
        onSwingThread(() -> find(panel, JButton.class, "Players\u2026").doClick(0));
        assertEquals("tough-607", players.get(20, TimeUnit.SECONDS).run());
        assertFalse(opened.isDone());
    }

    @Test
    void missingPlayersAreExplained() throws Exception {
        create("run").close();
        show(root);
        awaitMessage("opens paused");
        onSwingThread(() -> find(panel, JButton.class, "Players\u2026").doClick(0));
        awaitMessage("no generation is finished");
        open();
        opened.get(20, TimeUnit.SECONDS).close();
    }

    @Test
    void runsOfAnotherFolderCanBeListed() throws Exception {
        create("run").close();
        Path other = root.resolve("other");
        Session session = new Session(other, (_, current) -> {
            assertEquals(other, current);
            return Optional.of(root);
        });
        onSwingThread(() -> panel = new RunListPanel(session, opened::complete, players::complete, () -> { }));
        awaitMessage("no saved trainings");
        onSwingThread(() -> find(panel, JButton.class, "Other folder\u2026").doClick(0));
        awaitMessage("opens paused");
        open();
        opened.get(20, TimeUnit.SECONDS).close();
        assertEquals(root, session.runs());
    }

    private TrainingRun create(String name) throws IOException {
        return TrainingRun.create(root, new RunSettings(name, 1, 4, 1, World.RULES_VERSION, Worlds.RULES, Instant.now()), 2);
    }

    private void show(Path folder) throws Exception {
        onSwingThread(() -> panel = new RunListPanel(new Session(folder), opened::complete, players::complete, () -> { }));
    }

    private void open() throws Exception {
        onSwingThread(() -> find(panel, JButton.class, "Open").doClick(0));
    }

    private void awaitMessage(String part) throws Exception {
        String[] text = {""};
        while (!text[0].contains(part)) {
            Thread.sleep(5);
            onSwingThread(() -> text[0] = find(panel, JTextArea.class, "message").getText());
        }
    }
}
