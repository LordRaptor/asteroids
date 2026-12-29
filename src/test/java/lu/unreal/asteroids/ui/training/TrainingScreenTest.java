package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.await;
import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static lu.unreal.asteroids.ui.training.Records.record;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.HitRateReward;
import lu.unreal.asteroids.training.Origin;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.Seeds;
import lu.unreal.asteroids.training.TrainingLimit;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.training.TrainingService;
import lu.unreal.asteroids.training.TrainingService.State;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.Genome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Isolated("measures times and keeps Swing busy, which other tests need too")
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class TrainingScreenTest {
    private final FakeTraining training = new FakeTraining();
    private final AtomicInteger menus = new AtomicInteger();
    private TrainingScreen screen;

    @Test
    void emptyRunIsShown() throws Exception {
        create(false);
        assertEquals("Paused before the first generation.", status());
        assertFalse(enabled("< Older") || enabled("Newer >") || enabled("Latest") || enabled("Watch"));
        onSwingThread(() -> {
            for (int[] size : new int[][] {{1280, 900}, {640, 480}, {320, 240}, {1, 1}}) {
                Records.paint(screen, size[0], size[1]);
            }
        });
        click("startOrPause");
        assertEquals("Training: generation 0, 0 of 750 games", status());
    }

    @Test
    void everyStateHasItsText() throws Exception {
        training.history = Records.history(57);
        create(true);
        training.finishedGames = 312;
        update();
        assertEquals("Training: generation 57, 312 of 750 games", status());
        assertEquals("Pause", text("startOrPause"));
        click("startOrPause");
        assertEquals("Pausing after this generation: generation 57, 312 of 750 games", status());
        assertEquals("Keep training", text("startOrPause"));
        click("startOrPause");
        assertEquals(State.RUNNING, training.state);
        training.finishedGames = 750;
        update();
        assertEquals("Training: generation 57, testing the best player and saving", status());
        training.finish(record(57), null);
        training.change(State.PAUSED, null);
        assertEquals("Paused after generation 57.", status());
        assertEquals("Start", text("startOrPause"));
    }

    @Test
    void aSelectedPlayerCanStartANewTraining() throws Exception {
        training.history = Records.history(57);
        create(true);
        assertFalse(enabled("startFrom"));
        onSwingThread(() -> find(screen, HistoryPanel.class, null).table().setRowSelectionInterval(16, 16));
        assertEquals("Start new training from generation 40", text("startFrom"));
        click("startFrom");
        assertNull(training.chosen, "the training must be closed first");
        training.canClose.countDown();
        await(() -> training.chosen != null);
        assertEquals(new Origin("fake", 40, InputSet.BASIC, ((GenerationRecord) training.history.get(40)).best()), training.chosen);
        assertEquals(0, menus.get());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void largeScoresFitIntoTheHistory(boolean rising) throws Exception {
        training.risingStartLevels = rising;
        Genome network = Records.record(0).best();
        training.history = IntStream.range(0, 2000).mapToObj(generation -> new GenerationRecord(generation, network,
                300_000, 202_365, 202_365, 9, 122, 202_365)).toList();
        create(true);
        onSwingThread(() -> {
            button("History").doClick(0);
            Records.paint(screen, 1280, 900);
            JTable table = find(screen, HistoryPanel.class, null).table();
            for (int row : new int[] {0, table.convertRowIndexToView(0)}) { // The latest one, and the best one.
                for (int column = 0; column < table.getColumnCount(); column++) {
                    int needed = table.prepareRenderer(table.getCellRenderer(row, column), row, column)
                            .getPreferredSize().width;
                    int width = table.getColumnModel().getColumn(column).getWidth();
                    assertTrue(needed <= width, table.getValueAt(row, column) + ": " + needed + " of " + width);
                }
            }
        });
    }

    @Test
    void rewardedFitnessIsNotCalledPoints() throws Exception {
        assertEquals("Avg fitness", fitnessHeader());
        training.hitRateReward = HitRateReward.ofPower(1);
        assertEquals("Fitness \u00D7 hits", fitnessHeader());
        assertEquals("Average fitness \u00D7 hits", find(screen, ProgressChart.class, null).fitnessLabel());
        onSwingThread(() -> Records.paint(screen, 1280, 900));
        training.risingStartLevels = true;
        assertEquals("Start level", fitnessHeader());
    }

    private Object fitnessHeader() throws Exception {
        training.history = Records.history(57);
        create(true);
        Object[] header = new Object[1];
        onSwingThread(() -> header[0] = find(screen, HistoryPanel.class, null).table().getColumnModel()
                .getColumn(HistoryTableModel.AVERAGE_FITNESS).getHeaderValue());
        return header[0];
    }

    @Test
    void risingStartLevelsAreShown() throws Exception {
        training.risingStartLevels = true;
        training.highestStartLevel = 3;
        training.history = Records.history(57);
        create(true);
        assertEquals("Training: generation 57, 0 of 750 games, start levels 1 to 3", status());
        assertEquals("Best from level 1", find(screen, ProgressChart.class, null).bestLabel());
        onSwingThread(() -> Records.paint(screen, 1280, 900));
        training.highestStartLevel = 4;
        update();
        assertEquals("Training: generation 57, 0 of 750 games, start levels 1 to 4", status());
    }

    @Test
    void saveFailureIsShownAndCleared() throws Exception {
        create(true);
        training.finish(record(0), new IOException("the disk is full"));
        assertTrue(notice("problem").contains("the disk is full"));
        assertEquals(State.RUNNING, training.state);
        training.finish(record(1), null);
        assertEquals("", notice("problem"));
    }

    @Test
    void trainingErrorIsShownUntilTheNextStart() throws Exception {
        create(true);
        training.change(State.FAILED, new IllegalStateException("something broke"));
        assertTrue(notice("problem").contains("something broke"));
        assertEquals("Start", text("startOrPause"));
        click("startOrPause");
        assertEquals("", notice("problem"));
    }

    @Test
    void damagedHistoryIsExplainedAndUsable() throws Exception {
        training.history = List.of(record(3), record(9));
        training.nextGeneration = 12;
        training.warnings = List.of("Some players are lost.");
        create(false);
        assertEquals("Paused after generation 11.", status());
        assertTrue(notice("damage").contains("Some players are lost."));
        click("< Older");
        onSwingThread(() -> {
            assertEquals(3, part(ProgressChart.class).selected());
            assertEquals("Watch generation 3", button("Watch").getText());
        });
        click("Watch");
        click("startOrPause");
        training.finish(record(12), null);
        assertTrue(status().startsWith("Training: generation 13"));
    }

    @Test
    void lostHistoryIsNotCalledANewRun() throws Exception {
        training.nextGeneration = 12;
        create(false);
        assertEquals("Paused after generation 11.", status());
        onSwingThread(() -> assertTrue(part(ReplayPanel.class).message().contains("next generation")));
    }

    @Test
    void changedRulesAreExplained() throws Exception {
        create(false);
        assertEquals("", notice("rules"));
        training.rulesChanged = true;
        create(false);
        assertTrue(notice("rules").contains("rules"));
        assertEquals("", notice("balance"));
        training.balanceChanged = true;
        create(false);
        assertTrue(notice("balance").contains("balance.json"));
    }

    @Test
    void chartAndHistorySelectTogether() throws Exception {
        training.history = Records.history(20);
        create(false);
        onSwingThread(() -> {
            Records.paint(screen, 1280, 900);
            ProgressChart chart = part(ProgressChart.class);
            HistoryPanel history = part(HistoryPanel.class);
            chart.moveSelection(-1);
            chart.moveSelection(-1);
            assertEquals(18, history.selected());
            history.table().setRowSelectionInterval(5, 5);
            assertEquals(14, chart.selected());
            assertEquals("Watch generation 14", button("Watch").getText());
        });
        click("Watch");
        onSwingThread(() -> assertEquals(World.class,
                part(ReplayPanel.class).game().orElseThrow().world().getClass()));
        click("< Older");
        onSwingThread(() -> {
            assertEquals(13, part(HistoryPanel.class).selected());
            assertEquals(13, part(ProgressChart.class).selected());
        });
        training.finish(record(20), null);
        onSwingThread(() -> assertEquals(13, part(HistoryPanel.class).selected()));
    }

    @Test
    void newGenerationsReachTheChartAndTheHistory() throws Exception {
        training.history = Records.history(20);
        create(true);
        training.finish(record(20, 1e6, 1), null);
        onSwingThread(() -> {
            assertEquals(20, part(ProgressChart.class).champion());
            HistoryPanel history = part(HistoryPanel.class);
            assertEquals(21, history.table().getRowCount());
            assertEquals(20, history.table().getValueAt(0, HistoryTableModel.NUMBER));
        });
    }

    @Test
    void latestGoesBackToTheLiveReplay() throws Exception {
        training.history = Records.history(20);
        create(false);
        click("< Older");
        assertEquals(Seeds.test(0), replaySeed());
        click("Latest");
        assertEquals(Seeds.training(training.settings().seed(), 19, 0), replaySeed());
    }

    @Test
    void speedIsShownAndChangedByButtonsAndKeys() throws Exception {
        training.history = Records.history(3);
        create(false);
        assertEquals("1\u00D7", speed());
        assertFalse(enabled("slower"));
        click("faster");
        type('+');
        assertEquals("4\u00D7", speed());
        click("< Older");
        click("Latest");
        assertEquals("4\u00D7", speed());
        type('-');
        click("slower");
        type('-');
        assertEquals("1\u00D7", speed());
        for (int i = 0; i < 6; i++) {
            type('+');
        }
        assertEquals("16\u00D7", speed());
        assertFalse(enabled("faster"));
    }

    private String speed() throws Exception {
        String[] text = new String[1];
        onSwingThread(() -> {
            text[0] = find(screen, JLabel.class, "speed").getText();
            assertEquals(part(ReplayPanel.class).speed() + "\u00D7", text[0]);
        });
        return text[0];
    }

    /** Does what Swing does with a key in the focused window. */
    private void type(char key) throws Exception {
        onSwingThread(() -> {
            Object name = screen.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(key));
            screen.getActionMap().get(name).actionPerformed(null);
        });
    }

    /** Swing offers a key to the rest of the window only if the focused component leaves it alone. */
    @Test
    void readOnlyTextLeavesTheSpeedKeysToTheWindow() throws Exception {
        create(false);
        onSwingThread(() -> {
            List<JTextArea> areas = new ArrayList<>();
            collectTexts(screen, areas);
            assertTrue(areas.contains(find(screen, JTextArea.class, "details")));
            for (JTextArea area : areas) {
                assertFalse(area.isEditable());
                assertFalse(uses(area, '+') || uses(area, '-'), area.getName() + ": " + area.getText());
            }
        });
    }

    @Test
    void numberFieldsKeepTheirKeys() throws Exception {
        create(false);
        onSwingThread(() -> {
            JTextField input = find(screen, JTextField.class, "limitGenerations");
            for (char key : "1+-2".toCharArray()) {
                assertTrue(uses(input, key));
            }
            assertEquals("1+-2", input.getText());
        });
    }

    private static void collectTexts(Container parent, List<JTextArea> found) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JTextArea area) {
                found.add(area);
            }
            if (child instanceof Container container) {
                collectTexts(container, found);
            }
        }
    }

    /** Types a character into a component as if it had the focus. Returns whether the component used it. */
    private static boolean uses(JComponent component, char key) {
        KeyEvent event = new KeyEvent(component, KeyEvent.KEY_TYPED, 0, 0, KeyEvent.VK_UNDEFINED, key);
        KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(component, event);
        return event.isConsumed();
    }

    @Test
    void timerRunsOnlyWhileTheScreenIsShown() throws Exception {
        create(true);
        onSwingThread(() -> screen.addNotify());
        training.finishedGames = 10;
        await(() -> status().contains("10 of 750"));
        onSwingThread(() -> screen.removeNotify());
        training.finishedGames = 20;
        Thread.sleep(400);
        assertTrue(status().contains("10 of 750"), status());
    }

    @Test
    void longNameIsShortenedInsteadOfTheStatus() throws Exception {
        training.name = "A very long name ".repeat(30);
        create(true);
        onSwingThread(() -> {
            JLabel status = find(screen, JLabel.class, "status");
            JLabel name = find(screen, JLabel.class, "runName");
            for (int width : new int[] {1280, 640}) {
                Records.paint(screen, width, 480);
                assertEquals(status.getPreferredSize().width, status.getWidth());
                assertTrue(name.getX() > status.getX() + status.getWidth(), "no overlap");
                assertTrue(name.getWidth() > 50 && name.getX() + name.getWidth() < width, "name is visible");
            }
            Records.paint(screen, 200, 480);
            assertTrue(status.getWidth() < 200);
        });
    }

    @Test
    void closingSaysWhatAFailingSaveMeans() throws Exception {
        create(true);
        training.finish(record(0), new IOException("the disk is full"));
        assertFalse(notice("problem").contains("trained again"));
        click("Menu");
        assertTrue(notice("problem").contains("trained again"));
        assertTrue(notice("problem").contains("the disk is full"));
        training.canClose.countDown();
        await(() -> menus.get() == 1);
    }

    @Test
    void menuWaitsForTheRunWhileTheScreenGoesOn() throws Exception {
        training.history = Records.history(3);
        create(true);
        click("Menu");
        assertTrue(status().startsWith("Saving"));
        assertFalse(enabled("Menu") || enabled("startOrPause"));
        click("< Older");
        assertEquals(0, menus.get());
        training.canClose.countDown();
        await(() -> menus.get() == 1);
    }

    @Test
    void lostGenerationsAreReportedBeforeTheMenu() throws Exception {
        create(true);
        training.closeFailure = new IOException("the disk is full");
        training.canClose.countDown();
        click("Menu");
        await(() -> notice("problem").contains("the disk is full"));
        await(() -> enabled("Menu"));
        assertEquals(0, menus.get());
        click("Menu");
        assertEquals(1, menus.get());
    }

    @Test
    void closingDuringAGenerationReturnsQuickly(@TempDir Path root) throws Exception {
        TrainingRun run = TrainingRun.create(root,
                new RunSettings("run", 42, 500, 20, World.RULES_VERSION, Worlds.RULES, Instant.now()), 4);
        onSwingThread(() -> screen = new TrainingScreen(run, new Session(root), true, menus::incrementAndGet, _ -> { }));
        await(() -> {
            update();
            return !status().contains(", 0 of");
        });
        long start = System.nanoTime();
        click("Menu");
        await(() -> menus.get() == 1);
        assertTrue(System.nanoTime() - start < 2_000_000_000L);
        TrainingRun.open(run.folder(), 1).close();
    }

    /** Real training while Swing is busy, and a replay while it goes on. */
    @Test
    void trainingDoesNotWaitForTheScreen(@TempDir Path root) throws Exception {
        TrainingRun run = TrainingRun.create(root,
                new RunSettings("run", 42, 4, 1, World.RULES_VERSION, Worlds.RULES, Instant.now()), 2);
        onSwingThread(() -> {
            screen = new TrainingScreen(run, new Session(root), true, menus::incrementAndGet, _ -> { });
            await(() -> run.history().size() >= 3);
        });
        await(() -> !status().contains("generation 0"));
        click("Menu");
        await(() -> menus.get() == 1);
    }

    @Test
    void asteroidPointsAreRememberedForTheNextScreen() throws Exception {
        create(false);
        onSwingThread(() -> find(screen, JCheckBox.class, "asteroidPoints").doClick(0));
        assertFalse(training.session.asteroidPoints());
        create(false);
        onSwingThread(() -> assertFalse(find(screen, JCheckBox.class, "asteroidPoints").isSelected()));
    }

    private void create(boolean start) throws Exception {
        onSwingThread(() -> screen = training.screen(start, menus::incrementAndGet));
    }

    /** What the timer does while the screen is in a window. */
    private void update() throws Exception {
        onSwingThread(() -> screen.update());
    }

    private String status() throws Exception {
        String[] text = new String[1];
        onSwingThread(() -> text[0] = find(screen, JLabel.class, "status").getText());
        return text[0];
    }

    private String notice(String name) throws Exception {
        String[] text = new String[1];
        onSwingThread(() -> {
            JTextArea notice = find(screen, JTextArea.class, name);
            assertEquals(notice.isVisible(), !notice.getText().isEmpty());
            text[0] = notice.getText();
        });
        return text[0];
    }

    @Test
    void limitsAreCheckedAndShown() throws Exception {
        create(false);
        onSwingThread(() -> find(screen, JTextField.class, "limitGenerations").setText("x"));
        click("startOrPause");
        assertEquals(State.PAUSED, training.state);
        onSwingThread(() -> {
            assertTrue(part(OptionsPanel.class).getParent().getParent().isVisible(), "the mistake can be seen");
            find(screen, JTextField.class, "limitGenerations").setText("5");
        });
        click("startOrPause");
        assertEquals(TrainingLimit.generations(5), training.limit);
        training.limits = new TrainingService.Limits(OptionalInt.of(4), Optional.of(Duration.ofSeconds(61)));
        update();
        assertEquals("Training: generation 0, 0 of 750 games. Pauses after generation 4 or in 2 min", status());
    }

    @Test
    void optionsTakeThePlaceOfTheNetworkAndTheChart() throws Exception {
        create(false);
        for (boolean shown : new boolean[] {false, true, false}) {
            onSwingThread(() -> {
                assertEquals(shown, part(OptionsPanel.class).getParent().getParent().isVisible());
                assertEquals(!shown, part(ProgressChart.class).getParent().getParent().isVisible());
            });
            click("Options");
        }
    }

    @Test
    void numberOfThreadsIsKeptForTheNextRun() throws Exception {
        create(true);
        click("fewerThreads");
        assertEquals(1, training.session.threads());
    }

    /** Plays 200 real games on a thread with the lowest priority, which hardly runs while other programs are busy. */
    @Test
    @Timeout(value = 600, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void testingAPlayerLeavesTheTrainingAlone() throws Exception {
        training.history = Records.history(3);
        create(true);
        click("testBest");
        await(() -> {
            update();
            return find(screen, JTextArea.class, "testResult").getText().contains("seconds on average");
        });
        assertEquals(State.RUNNING, training.state);
        assertEquals(3, training.history.size());
    }

    @Test
    void closingCancelsATest() throws Exception {
        training.history = Records.history(3);
        create(true);
        onSwingThread(() -> {
            button("testBest").doClick(0);
            button("Menu").doClick(0);
            assertTrue(find(screen, JTextArea.class, "testResult").getText().startsWith("Stopping"));
        });
        training.canClose.countDown();
        await(() -> menus.get() == 1);
    }

    private long replaySeed() throws Exception {
        long[] seed = new long[1];
        onSwingThread(() -> seed[0] = part(ReplayPanel.class).game().orElseThrow().world().seed());
        return seed[0];
    }

    private JButton button(String name) {
        return find(screen, JButton.class, name);
    }

    private String text(String button) throws Exception {
        String[] text = new String[1];
        onSwingThread(() -> text[0] = button(button).getText());
        return text[0];
    }

    private boolean enabled(String button) throws Exception {
        boolean[] enabled = new boolean[1];
        onSwingThread(() -> enabled[0] = button(button).isEnabled());
        return enabled[0];
    }

    private void click(String button) throws Exception {
        onSwingThread(() -> button(button).doClick(0));
    }

    private <T extends Component> T part(Class<T> type) {
        return part(screen, type);
    }

    private static <T extends Component> T part(Container parent, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) {
                return type.cast(child);
            }
            if (child instanceof Container container) {
                T found = part(container, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

}
