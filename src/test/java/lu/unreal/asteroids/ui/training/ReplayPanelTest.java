package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static lu.unreal.asteroids.ui.training.Records.record;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import javax.swing.JLabel;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.training.GameResult;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.Seeds;
import lu.unreal.asteroids.training.TrainingGame;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.neat.Settings;
import lu.unreal.omnius.viewer.GenomeView;
import org.junit.jupiter.api.Test;

/** Plays without a window: the tests give the time. */
class ReplayPanelTest {
    /** Not the standard ones, because a replay must use those of its run. */
    private static final Rules RULES = Worlds.rulesWith("ship.thrust = 90");
    private static final long TICK = 20_000_000;

    private long now;

    @Test
    void panelPaintsWithoutAnyGeneration() throws Exception {
        onSwingThread(() -> {
            ReplayPanel panel = new ReplayPanel(new ReplayChoice(1, List.of()), RULES, new GenomeView());
            tick(panel, 5);
            Records.paint(panel, 700, 500);
            Records.paint(panel, 1, 1);
            assertTrue(panel.game().isEmpty());
        });
    }

    @Test
    void repeatsTheTrainingGameExactly() throws Exception {
        onSwingThread(() -> {
            GenerationRecord record = record(12);
            GameResult original = TrainingGame.play(Seeds.training(42, 12, 0), RULES, new BrainPlayer(record.best()),
                    () -> false);
            ReplayPanel panel = new ReplayPanel(new ReplayChoice(42, List.of(record(0), record)), RULES, new GenomeView());
            TrainingGame game = panel.game().orElseThrow();
            tickUntilFinished(panel);
            assertEquals(original, game.result());
        });
    }

    @Test
    void newestFollowsAfterAShortBreak() throws Exception {
        onSwingThread(() -> {
            ReplayChoice choice = new ReplayChoice(42, List.of(record(0)));
            ReplayPanel panel = new ReplayPanel(choice, RULES, new GenomeView());
            TrainingGame first = panel.game().orElseThrow();
            tick(panel, 5);
            choice.generationFinished(record(1));
            choice.generationFinished(record(2));
            panel.choiceChanged();
            assertEquals(first, panel.game().orElseThrow());
            tickUntilFinished(panel);
            tick(panel, 45);
            assertEquals(first, panel.game().orElseThrow());
            tick(panel, 10);
            assertNotEquals(first, panel.game().orElseThrow());
            assertEquals(2, choice.current().orElseThrow().record().generation());
        });
    }

    @Test
    void captionTellsLiveAndTestGamesApart() throws Exception {
        onSwingThread(() -> {
            ReplayChoice choice = new ReplayChoice(42, List.of(record(0), record(1)));
            ReplayPanel panel = new ReplayPanel(choice, RULES, new GenomeView());
            assertEquals("Generation 1", find(panel, JLabel.class, "title").getText());
            assertTrue(find(panel, JLabel.class, "subtitle").getText().startsWith("Live"));
            choice.older();
            panel.choiceChanged();
            assertEquals("Generation 0", find(panel, JLabel.class, "title").getText());
            assertTrue(find(panel, JLabel.class, "subtitle").getText().startsWith("Test game"));
        });
    }

    @Test
    void steppingSwitchesAtOnce() throws Exception {
        onSwingThread(() -> {
            ReplayChoice choice = new ReplayChoice(42, List.of(record(0), record(1)));
            ReplayPanel panel = new ReplayPanel(choice, RULES, new GenomeView());
            tick(panel, 5);
            choice.older();
            panel.choiceChanged();
            assertEquals(Seeds.test(0), panel.game().orElseThrow().world().seed());
            assertEquals(0, panel.game().orElseThrow().world().steps());
        });
    }

    @Test
    void playerThatDoesNotFitIsExplained() throws Exception {
        onSwingThread(() -> {
            var genome = Neat.create(Settings.builder(2, 1, BrainKind.withoutMemory()).build(), 1).newGenome();
            ReplayPanel panel = new ReplayPanel(
                    new ReplayChoice(1, List.of(new GenerationRecord(0, genome, 1, 1, 1, 1))), RULES, new GenomeView());
            assertTrue(panel.game().isEmpty());
            assertTrue(panel.message().contains("another version"));
            tick(panel, 5);
            Records.paint(panel, 700, 500);
        });
    }

    @Test
    void timerRunsOnlyWhileThePanelIsShown() throws Exception {
        ReplayPanel[] panel = new ReplayPanel[1];
        onSwingThread(() -> {
            panel[0] = new ReplayPanel(new ReplayChoice(42, List.of(record(0))), RULES, new GenomeView());
            panel[0].addNotify();
        });
        long end = System.nanoTime() + 5_000_000_000L;
        long[] steps = new long[1];
        while (steps[0] == 0 && System.nanoTime() < end) {
            Thread.sleep(20);
            onSwingThread(() -> steps[0] = panel[0].game().orElseThrow().world().steps());
        }
        assertTrue(steps[0] > 0);
        onSwingThread(() -> {
            panel[0].removeNotify();
            steps[0] = panel[0].game().orElseThrow().world().steps();
        });
        Thread.sleep(200);
        onSwingThread(() -> assertEquals(steps[0], panel[0].game().orElseThrow().world().steps()));
    }

    private void tickUntilFinished(ReplayPanel panel) {
        TrainingGame game = panel.game().orElseThrow();
        for (int i = 0; i < 100_000 && !game.finished(); i++) {
            tick(panel, 1);
        }
        assertTrue(game.finished());
    }

    private void tick(ReplayPanel panel, int times) {
        for (int i = 0; i < times; i++) {
            now += TICK;
            panel.tick(now);
        }
    }
}
