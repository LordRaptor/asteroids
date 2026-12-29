package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.await;
import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static lu.unreal.asteroids.ui.training.Records.record;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import lu.unreal.asteroids.training.Evaluation;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.HitRateReward;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.Selection;
import lu.unreal.asteroids.training.TrainingLimit;
import lu.unreal.asteroids.training.TrainingService.State;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class OptionsPanelTest {
    private static final Evaluation RESULT =
            new Evaluation(List.of(new Evaluation.Comparison(3, new Evaluation.Result(4500, 50, 0.314),
                    new Evaluation.Result(3000, 50, 0.2)),
                    new Evaluation.Comparison(10, new Evaluation.Result(9000, 50, 0.4),
                    new Evaluation.Result(3000, 50, 0.2))));

    private final FakeTraining training = new FakeTraining();
    private final AtomicInteger threadsHeard = new AtomicInteger();
    private final List<Boolean> pointsHeard = new ArrayList<>();
    private OptionsPanel panel;

    @Test
    void limitsCountFromEveryStart() throws Exception {
        create((_, _, _, _) -> RESULT);
        assertTrue(start());
        assertEquals(TrainingLimit.NONE, training.limit);
        type("limitGenerations", " 10 ");
        type("limitMinutes", "30");
        update();
        click("applyLimits");
        assertEquals(new TrainingLimit(OptionalInt.of(10), Optional.of(Duration.ofMinutes(30))), training.limit);
    }

    @Test
    void wrongLimitsDoNotStartTheTraining() throws Exception {
        create((_, _, _, _) -> RESULT);
        for (String wrong : new String[] {"0", "-1", "abc", "3000000000"}) {
            type("limitGenerations", wrong);
            type("limitMinutes", wrong);
            assertFalse(start());
            assertEquals("From 1 to 2,147,483,647, or empty", label("limitGenerationsError"));
            assertEquals("From 1 to 1,000,000, or empty", label("limitMinutesError"));
        }
        assertEquals(State.PAUSED, training.state);
        type("limitGenerations", "");
        type("limitMinutes", "1");
        assertTrue(start());
        assertEquals("", label("limitGenerationsError") + label("limitMinutesError"));
    }

    @Test
    void threadsChangeAtOnceAndStayInRange() throws Exception {
        create((_, _, _, _) -> RESULT);
        click("fewerThreads");
        assertEquals(1, training.threads);
        assertEquals(1, threadsHeard.get());
        assertFalse(enabled("fewerThreads"));
        int most = Math.max(2, Runtime.getRuntime().availableProcessors());
        for (int i = 0; i < most + 3; i++) {
            click("moreThreads");
        }
        assertEquals(most, training.threads);
        assertEquals(most + " of " + most, label("threads"));
    }

    @Test
    void testShowsItsProgressAndResult() throws Exception {
        CountDownLatch go = new CountDownLatch(1);
        create((player, settings, progress, _) -> {
            assertSame(record(3).best(), ((GenerationRecord) player).best());
            assertEquals(training.settings(), settings);
            progress.accept(120);
            awaitLatch(go);
            return RESULT;
        });
        click("testBest");
        await(() -> {
            update();
            return result().equals("Testing generation 3: 120 of 200 games");
        });
        assertFalse(enabled("testBest") || enabled("testSelected"));
        go.countDown();
        await(() -> enabled("testBest"));
        assertEquals("""
                Generation 3

                Games of at most 3 minutes, to compare players of all runs with the same mode:
                Player: 4,500 points and 50 seconds on average, 31% of its shots hit
                Script: 3,000 points and 50 seconds on average, 20% of its shots hit
                The player has 1.50 times the points of the script.

                Games of at most 10 minutes, as in this run:
                Player: 9,000 points and 50 seconds on average, 40% of its shots hit
                Script: 3,000 points and 50 seconds on average, 20% of its shots hit
                The player has 3.00 times the points of the script.""", result());
        assertFalse(enabled("cancelTest"));
        assertEquals(State.PAUSED, training.state);
    }

    @Test
    void selectedGenerationCanBeTestedAndCancelled() throws Exception {
        create((player, _, _, cancelled) -> {
            assertSame(record(1).best(), ((GenerationRecord) player).best());
            while (!cancelled.getAsBoolean()) {
                Thread.onSpinWait();
            }
            throw new CancellationException();
        });
        assertTrue(find(panel, JButton.class, "testSelected").getText().endsWith("1"));
        click("testSelected");
        click("cancelTest");
        await(() -> enabled("testSelected"));
        assertEquals("Cancelled.", result());
    }

    @Test
    void failuresAreExplained() throws Exception {
        create((_, _, _, _) -> {
            throw new IllegalArgumentException("wrong inputs");
        });
        click("testBest");
        await(() -> result().contains("another version"));
        assertTrue(enabled("testBest"));
    }

    @Test
    void scriptWithoutPointsHasNoFactor() {
        String text = OptionsPanel.describe(Method.NEAT, 3,
                new Evaluation(List.of(
                        new Evaluation.Comparison(3, new Evaluation.Result(10, 50, 0),
                                new Evaluation.Result(0, 50, 0)))));
        assertTrue(text.contains("no factor"), text);
    }

    @Test
    void detailsTellWhatTheCommandLinePrints() throws Exception {
        create((_, _, _, _) -> RESULT);
        String text = text("details");
        for (String part : new String[] {training.folder().toString(), "Seed: 42", "Players per generation: 150",
                "Games per player: 5", "Longest game in minutes: 7", "Generation 1", "Best fitness: 100", "Species: 5", "took 1.5 seconds",
                "first network: all", "new node: 0.125", "new connection: 0.25",
                "Weight nudge: 0.5", "Reward for aiming: off", "Extra games for the best: off",
                "Training games: new ones in every generation", "Inputs: basic, the nearest asteroids"}) {
            assertTrue(text.contains(part), part + " in " + text);
        }
    }

    @Test
    void detailsTellTheStartLevels() throws Exception {
        training.risingStartLevels = true;
        training.highestStartLevel = 4;
        create((_, _, _, _) -> RESULT);
        GenerationRecord record = new GenerationRecord(7, Records.record(1).best(), 9, 8, 100, 5, 3, 1234);
        onSwingThread(() -> panel.update(record, record, record, 0));
        String text = text("details");
        for (String part : new String[] {"Start levels: rising, now from 1 to 4", "Test score from level 1: 100",
                "Highest start level: 3", "Points from there, in 10 other games: 1,234"}) {
            assertTrue(text.contains(part), part + " in " + text);
        }
        onSwingThread(() -> assertEquals("Test generation 7 (best from level 1)",
                find(panel, JButton.class, "testBest").getText()));
    }

    @Test
    void detailsSayThatRewardedFitnessIsNotPoints() throws Exception {
        training.hitRateReward = HitRateReward.ofPower(1);
        create((_, _, _, _) -> RESULT);
        String text = text("details");
        for (String part : new String[] {"Reward for aiming: hit rate to the power of 1.0",
                "Best fitness \u00D7 hits, not points: 100", "Average fitness \u00D7 hits, not points: 50"}) {
            assertTrue(text.contains(part), part + " in " + text);
        }
    }

    @Test
    void detailsTellHowTheBestAreChosen() throws Exception {
        training.selection = new Selection(12, true, 3);
        create((_, _, _, _) -> RESULT);
        String text = text("details");
        for (String part : new String[] {"Survivors per species: 3",
                "Extra games for the best: 10 for each of the best 12 players",
                "Training games: the same in every generation", "Best fitness, average of 15 games: 100",
                "Average fitness: 50"}) {
            assertTrue(text.contains(part), part + " in " + text);
        }
        training.hitRateReward = HitRateReward.ofPower(1);
        update();
        assertTrue(text("details").contains("Best fitness \u00D7 hits, not points, average of 15 games: 100"));
    }

    @Test
    void asteroidPointsCanBeSwitchedOffAndOn() throws Exception {
        create((_, _, _, _) -> RESULT);
        onSwingThread(() -> {
            JCheckBox points = find(panel, JCheckBox.class, "asteroidPoints");
            assertTrue(points.isSelected());
            points.doClick(0);
            points.doClick(0);
        });
        assertEquals(List.of(false, true), pointsHeard);
    }

    private void create(OptionsPanel.Tester tester) throws Exception {
        onSwingThread(() -> panel = new OptionsPanel(training, threadsHeard::set, true, pointsHeard::add, tester));
        update();
    }

    /** The best player is of generation 3, and generation 1 is selected. */
    private void update() throws Exception {
        onSwingThread(() -> panel.update(record(3), record(1), record(4), 1_500_000_000));
    }

    private boolean start() throws Exception {
        boolean[] started = new boolean[1];
        onSwingThread(() -> started[0] = panel.start());
        return started[0];
    }

    private void type(String field, String text) throws Exception {
        onSwingThread(() -> find(panel, JTextField.class, field).setText(text));
    }

    private void click(String button) throws Exception {
        onSwingThread(() -> find(panel, JButton.class, button).doClick(0));
    }

    private boolean enabled(String button) throws Exception {
        boolean[] enabled = new boolean[1];
        onSwingThread(() -> enabled[0] = find(panel, JButton.class, button).isEnabled());
        return enabled[0];
    }

    private String label(String name) throws Exception {
        String[] text = new String[1];
        onSwingThread(() -> text[0] = find(panel, JLabel.class, name).getText());
        return text[0];
    }

    private String result() throws Exception {
        return text("testResult");
    }

    private String text(String name) throws Exception {
        String[] text = new String[1];
        onSwingThread(() -> text[0] = find(panel, JTextArea.class, name).getText());
        return text[0];
    }

    private static void awaitLatch(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
