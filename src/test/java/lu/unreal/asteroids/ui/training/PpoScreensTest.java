package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.PPO;
import static lu.unreal.asteroids.ui.training.Records.await;
import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static lu.unreal.asteroids.ui.training.Records.round;
import static lu.unreal.asteroids.ui.training.Records.rounds;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.EventQueue;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.ppo.Penalties;
import lu.unreal.asteroids.ppo.PpoLearning;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.PpoRun;
import lu.unreal.asteroids.training.Progress;
import lu.unreal.asteroids.training.Run;
import lu.unreal.asteroids.training.Seeds;
import lu.unreal.asteroids.training.TrainingService.State;
import lu.unreal.asteroids.world.GameMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/** What is different in the window for runs with PPO. */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class PpoScreensTest {
    @TempDir
    private Path root;
    private final FakeTraining training = new FakeTraining();
    private final AtomicInteger menus = new AtomicInteger();
    private TrainingScreen screen;

    private void show(List<? extends PlayerRecord> history, int next) throws Exception {
        training.ppo = PPO;
        training.history = history;
        training.nextGeneration = next;
        training.progress = progress(0, OptionalInt.empty());
        onSwingThread(() -> screen = training.screen(false, menus::incrementAndGet));
    }

    private static Progress progress(int done, OptionalInt tested) {
        return new Progress(0.3, done, tested.isPresent() ? 100 : 128, tested);
    }

    private String status() throws Exception {
        String[] text = new String[1];
        onSwingThread(() -> {
            screen.update();
            text[0] = find(screen, JLabel.class, "status").getText();
        });
        return text[0];
    }

    @Test
    void theStatusSaysWhatClosingLoses() throws Exception {
        show(List.of(), 1);
        assertEquals("Paused before the first round.", status());
        onSwingThread(() -> find(screen, JButton.class, "startOrPause").doClick(0));
        training.progress = progress(12, OptionalInt.of(0));
        assertEquals("Training: test games of the untrained network, 12 of 100", status());
        training.finish(round(0, 10, Double.NaN), null);
        training.finishRound(14);
        training.unsaved = 13;
        training.progress = progress(64, OptionalInt.empty());
        assertEquals("Training: round 14. Closing now would lose 13 rounds.", status());
        training.change(State.PAUSED, null);
        assertEquals("Paused in round 14. Closing now would lose 13 rounds.", status());
        training.unsaved = 0;
        training.progress = progress(0, OptionalInt.empty());
        assertEquals("Paused after round 13.", status());
        onSwingThread(() -> {
            for (int[] size : new int[][] {{1280, 900}, {640, 480}, {320, 240}, {1, 1}}) {
                Records.paint(screen, size[0], size[1]);
            }
        });
    }

    @Test
    void theOptionsShowThePenaltyForCloseness() throws Exception {
        show(rounds(3), 200);
        training.ppo = PPO.withPenalties(new Penalties(0, 0, 250, 130, 0));
        onSwingThread(() -> {
            screen.update();
            String details = find(screen, JTextArea.class, "details").getText();
            assertTrue(details.contains("touching an asteroid, only for learning: 250 points"), details);
            assertTrue(details.contains("free space of: 130"), details);
            assertTrue(details.contains("Penalties count: from the start"), details);
        });
    }

    @Test
    void theHistoryAndTheOptionsFitTheMethod() throws Exception {
        show(rounds(40), 200);
        onSwingThread(() -> {
            JTable table = find(screen, HistoryPanel.class, null).table();
            assertEquals("Round", table.getColumnName(0));
            assertEquals("18 min", table.getValueAt(table.getRowCount() - 2, HistoryTableModel.NETWORK));
            assertThrows(AssertionError.class, () -> find(screen, JButton.class, "startFrom"));
            table.setRowSelectionInterval(0, 0);
            screen.update();
            assertTrue(find(screen, JTextArea.class, "details").getText().contains("average points in 100 games"));
            assertTrue(find(screen, JButton.class, "testSelected").getText().startsWith("Test round "));
            assertEquals("Watch round " + table.getValueAt(0, 0), find(screen, JButton.class, "Watch").getText());
        });
    }

    @Test
    void theChartGivesEveryPlayerTheSameSpace() throws Exception {
        onSwingThread(() -> {
            ProgressChart chart = new ProgressChart(PPO);
            List<? extends PlayerRecord> records = rounds(60);
            chart.setHistory(records);
            Records.paint(chart, 500, 300);
            double step = chart.xOf(records.get(1).number()) - chart.xOf(0);
            assertEquals(step, chart.xOf(records.get(59).number()) - chart.xOf(records.get(58).number()), 1e-6);
            chart.moveSelection(-1);
            assertEquals(records.get(59).number(), chart.selected());
            Records.paint(chart, 500, 300);
            chart.setHistory(List.of(round(0, 5, Double.NaN)));
            Records.paint(chart, 500, 300);
        });
    }

    @Test
    void liveReplaysGoThroughTheTestGames() {
        ReplayChoice choice = new ReplayChoice(PPO, rounds(3));
        for (int game : new int[] {0, 1, 2}) {
            Replay replay = choice.current().orElseThrow();
            assertEquals(Seeds.test(game), replay.seed());
            assertEquals(2, replay.record().number());
            choice.latest(); // Changes nothing, because it is shown already.
            assertEquals(replay, choice.current().orElseThrow());
            assertTrue(choice.replayEnded());
        }
        choice.add(round(3, 1, 1));
        choice.replayEnded();
        assertEquals(3, choice.current().orElseThrow().record().number());
        assertEquals(0, choice.current().orElseThrow().testGame());
    }

    @Test
    void aTourShowsAllPlayersAndEndsWithTheLatest() {
        ReplayChoice choice = new ReplayChoice(PPO, rounds(3));
        choice.tour();
        for (int number = 0; number < 3; number++) {
            assertTrue(choice.touring() && !choice.followingLatest());
            assertEquals(number, choice.current().orElseThrow().record().number());
            assertEquals(Seeds.test(0), choice.current().orElseThrow().seed());
            choice.replayEnded();
        }
        assertTrue(choice.followingLatest() && !choice.touring());
        choice.tour();
        choice.newer();
        assertFalse(choice.touring());
        choice.replayEnded();
        assertEquals(1, choice.current().orElseThrow().record().number());
    }

    @Test
    void theTourSelectsWhatItShows() throws Exception {
        show(rounds(5), 5);
        onSwingThread(() -> {
            find(screen, JButton.class, "All in turn").doClick(0);
            assertEquals(0, find(screen, HistoryPanel.class, null).selected());
            assertEquals("Round 0: untrained", find(screen, JLabel.class, "title").getText());
            find(screen, JButton.class, "Latest").doClick(0);
            assertEquals("Round 4", find(screen, JLabel.class, "title").getText());
        });
    }

    @Test
    void replaysCanTryThingsOut() throws Exception {
        show(rounds(2), 2);
        onSwingThread(() -> {
            JLabel subtitle = find(screen, JLabel.class, "subtitle");
            assertEquals("Live: test game 1 of 100", subtitle.getText());
            find(screen, JCheckBox.class, "sampling").doClick(0);
            assertTrue(subtitle.getText().endsWith("trying things out"), subtitle.getText());
        });
    }

    @Test
    void theWindowClosesAtOnceWhileOnlyLearningIsUnfinished() throws Exception {
        show(rounds(2), 2);
        AtomicInteger left = new AtomicInteger();
        onSwingThread(() -> screen.quit(left::incrementAndGet)); // The training never answers.
        await(() -> left.get() > 0);
        assertNotEquals("Closing in a few seconds. Close the window again to leave now.", status());
        training.canClose.countDown();
    }

    @Test
    void theFormShowsOnlyWhatTheMethodNeeds() throws Exception {
        CompletableFuture<Run> created = new CompletableFuture<>();
        onSwingThread(() -> {
            NewTrainingPanel panel = new NewTrainingPanel(new Session(root), created::complete, () -> { });
            assertTrue(find(panel, JRadioButton.class, "method neat").isSelected());
            assertFalse(visible(panel, "layers"));
            find(panel, JRadioButton.class, "method ppo").doClick(0);
            for (String name : List.of("population", "games", "addNode", "hitRatePower", "extraGamesFor")) {
                assertFalse(visible(panel, name), name);
            }
            assertFalse(find(panel, JCheckBox.class, "risingLevels").isVisible());
            assertTrue(visible(panel, "layers") && visible(panel, "seed"));
            // What is wrong with the other method does not matter.
            type(panel, "population", "x");
            type(panel, "layers", "8,x");
            type(panel, "epochs", "0");
            type(panel, "shipLossPenalty", "10001");
            type(panel, "closenessPenalty", "1001");
            type(panel, "closenessDistance", "0");
            type(panel, "worlds", "4");
            type(panel, "stepsPerRound", "4");
            assertFalse(panel.check());
            for (String name : List.of("layers", "epochs", "shipLossPenalty", "closenessPenalty",
                    "closenessDistance")) {
                assertFalse(find(panel, JLabel.class, name + "Error").getText().isBlank(), name);
            }
            type(panel, "layers", "8");
            type(panel, "epochs", "3");
            type(panel, "shipLossPenalty", "2500");
            type(panel, "turnChangePenalty", "15");
            type(panel, "closenessPenalty", "250");
            type(panel, "closenessDistance", "130");
            type(panel, "penaltiesFromRound", "70");
            assertFalse(panel.check(), "too few decisions for the minibatches");
            assertFalse(find(panel, JLabel.class, "minibatchesError").getText().isBlank());
            type(panel, "minibatches", "2");
            find(panel, JRadioButton.class, "mode survival").doClick(0);
            find(panel, JRadioButton.class, "inputs danger").doClick(0);
            type(panel, "name", "run");
            type(panel, "seed", "9");
            Records.paint(panel, 1280, 900);
            Records.paint(panel, 320, 240);
            find(panel, JButton.class, "Start training").doClick(0);
        });
        try (PpoRun run = (PpoRun) created.get(20, TimeUnit.SECONDS)) {
            assertEquals(new PpoLearning(4, 4, List.of(8), PpoLearning.DEFAULT.learningRate(), 0,
                    PpoLearning.DEFAULT.discount(), PpoLearning.DEFAULT.advantageDecay(),
                    PpoLearning.DEFAULT.entropyBonus(), 3, 2), run.settings().learning());
            assertEquals(new Penalties(2500, 15, 250, 130, 70), run.settings().penalties());
            assertEquals(InputSet.DANGER, run.settings().inputs());
            assertEquals(GameMode.SURVIVAL, run.settings().mode());
            assertEquals(200, run.settings().roundsBetweenSaves());
            assertEquals(9, run.settings().seed());
        }
        RunListPanel[] list = new RunListPanel[1];
        onSwingThread(() -> list[0] = new RunListPanel(new Session(root), _ -> { }, _ -> { }, () -> { }));
        boolean[] listed = {false};
        await(() -> {
            EventQueue.invokeAndWait(() -> listed[0] = find(list[0], JTable.class, null).getRowCount() == 1);
            return listed[0];
        });
        onSwingThread(() -> {
            JTable table = find(list[0], JTable.class, null);
            assertEquals("PPO", table.getValueAt(0, 1));
            assertEquals("0 rounds", table.getValueAt(0, 2));
            assertTrue(find(list[0], JButton.class, "Open").isEnabled());
            assertFalse(find(list[0], JButton.class, "Players\u2026").isEnabled());
        });
    }

    private static boolean visible(NewTrainingPanel panel, String field) {
        return find(panel, JTextField.class, field).isVisible();
    }

    private static void type(NewTrainingPanel panel, String field, String text) {
        find(panel, JTextField.class, field).setText(text);
    }
}
