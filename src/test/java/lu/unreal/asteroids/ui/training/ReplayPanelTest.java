package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.find;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static lu.unreal.asteroids.ui.training.Records.record;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import javax.swing.JLabel;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.training.Evolution;
import lu.unreal.asteroids.training.GameResult;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.Seeds;
import lu.unreal.asteroids.training.TrainingGame;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.genome.ConnectionGene;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.neat.InitialConnections;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.neat.Settings;
import org.junit.jupiter.api.Test;

/** Plays without a window: the tests give the time. */
class ReplayPanelTest {
    /** Not the standard ones, because a replay must use those of its run. */
    private static final Rules RULES = Worlds.rulesWith("ship.thrust = 90");
    private static final Evolution EVOLUTION = new Evolution(InputSet.BASIC, 6, 0.1, 0.2, 0.6);
    private static final RunSettings SETTINGS = settings(1);
    private static final long TICK = 20_000_000;

    private long now;

    @Test
    void panelPaintsWithoutAnyGeneration() throws Exception {
        onSwingThread(() -> {
            ReplayPanel panel = new ReplayPanel(new ReplayChoice(SETTINGS, List.of()), SETTINGS, new NetworkPanel(SETTINGS));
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
            GameResult original = TrainingGame.play(Seeds.training(42, 12, 0), RULES, new BrainPlayer(record.best(), InputSet.BASIC),
                    SETTINGS.maxSteps(), () -> false);
            ReplayPanel panel = new ReplayPanel(new ReplayChoice(SETTINGS, List.of(record(0), record)), SETTINGS, new NetworkPanel(SETTINGS));
            TrainingGame game = panel.game().orElseThrow();
            tickUntilFinished(panel);
            assertEquals(original, game.result());
        });
    }

    private static RunSettings settings(int gameMinutes) {
        return new RunSettings("run", 42, 10, 1, gameMinutes, World.RULES_VERSION, RULES, EVOLUTION,
                Instant.EPOCH);
    }

    @Test
    void replaysEndAtTheLimitOfTheirRun() throws Exception {
        // Turns and fires all the time, and can't be destroyed.
        Rules safe = Worlds.rulesWith("ship.startShieldSeconds = 3600", "asteroids.large.hitPoints = 1000000");
        Genome empty = Neat.create(Settings.builder(InputSet.BASIC.count(), Senses.OUTPUTS,
                BrainKind.withoutMemory()).initialConnections(InitialConnections.NONE).build(), 1).newGenome();
        List<ConnectionGene> connections = List.of(new ConnectionGene(0, InputSet.BASIC.count(), InputSet.BASIC.count() + 1, 5, true),
                new ConnectionGene(1, InputSet.BASIC.count(), InputSet.BASIC.count() + 3, 5, true));
        Genome player = Genome.of(BrainKind.withoutMemory(), empty.nodes(), connections);
        onSwingThread(() -> {
            for (int minutes : new int[] {1, 4}) {
                ReplayPanel panel = new ReplayPanel(
                        new ReplayChoice(SETTINGS, List.of(new GenerationRecord(0, player, 1, 1, 1, 1))),
                        new RunSettings("run", 42, 10, 1, minutes, World.RULES_VERSION, safe, EVOLUTION,
                                Instant.EPOCH), new NetworkPanel(SETTINGS));
                TrainingGame game = panel.game().orElseThrow();
                tickUntilFinished(panel);
                assertTrue(game.outOfTime());
                assertEquals(60 * minutes, game.world().seconds(), 1e-6);
            }
        });
    }

    @Test
    void newestFollowsAfterAShortBreak() throws Exception {
        onSwingThread(() -> {
            ReplayChoice choice = new ReplayChoice(SETTINGS, List.of(record(0)));
            ReplayPanel panel = new ReplayPanel(choice, SETTINGS, new NetworkPanel(SETTINGS));
            TrainingGame first = panel.game().orElseThrow();
            tick(panel, 5);
            choice.add(record(1));
            choice.add(record(2));
            panel.choiceChanged();
            assertEquals(first, panel.game().orElseThrow());
            tickUntilFinished(panel);
            tick(panel, 45);
            assertEquals(first, panel.game().orElseThrow());
            tick(panel, 10);
            assertNotEquals(first, panel.game().orElseThrow());
            assertEquals(2, choice.current().orElseThrow().record().number());
        });
    }

    @Test
    void captionTellsLiveAndTestGamesApart() throws Exception {
        onSwingThread(() -> {
            ReplayChoice choice = new ReplayChoice(SETTINGS, List.of(record(0), record(1)));
            ReplayPanel panel = new ReplayPanel(choice, SETTINGS, new NetworkPanel(SETTINGS));
            assertEquals("Generation 1", find(panel, JLabel.class, "title").getText());
            assertTrue(find(panel, JLabel.class, "subtitle").getText().startsWith("Live"));
            choice.older();
            panel.choiceChanged();
            assertEquals("Generation 0", find(panel, JLabel.class, "title").getText());
            assertTrue(find(panel, JLabel.class, "subtitle").getText().startsWith("Test game"));
        });
    }

    @Test
    void everySpeedGivesTheSameGame() throws Exception {
        onSwingThread(() -> {
            GenerationRecord record = record(12);
            GameResult original = TrainingGame.play(Seeds.training(42, 12, 0), RULES, new BrainPlayer(record.best(), InputSet.BASIC),
                    SETTINGS.maxSteps(), () -> false);
            int before = Integer.MAX_VALUE;
            for (int speed = 1; speed <= ReplayPanel.HIGHEST_SPEED; speed *= 2) {
                ReplayPanel panel = new ReplayPanel(new ReplayChoice(SETTINGS, List.of(record)), SETTINGS, new NetworkPanel(SETTINGS),
                        () -> 0);
                panel.setSpeed(speed);
                TrainingGame game = panel.game().orElseThrow();
                int ticks = tickUntilFinished(panel);
                assertEquals(original, game.result(), "speed " + speed);
                assertTrue(ticks < 0.7 * before, ticks + " ticks at speed " + speed);
                before = ticks;
            }
        });
    }

    @Test
    void speedStaysForTheNextReplays() throws Exception {
        onSwingThread(() -> {
            ReplayChoice choice = new ReplayChoice(SETTINGS, List.of(record(0), record(1)));
            ReplayPanel panel = new ReplayPanel(choice, SETTINGS, new NetworkPanel(SETTINGS), () -> 0);
            panel.setSpeed(8);
            TrainingGame first = panel.game().orElseThrow();
            tickUntilFinished(panel);
            tick(panel, 60);
            assertNotEquals(first, panel.game().orElseThrow());
            choice.older();
            panel.choiceChanged();
            assertEquals(8, panel.speed());
            tick(panel, 11);
            assertEquals(96, panel.game().orElseThrow().world().steps(), 1);
        });
    }

    @Test
    void slowComputerDropsStepsInsteadOfPilingThemUp() throws Exception {
        onSwingThread(() -> {
            long[] work = new long[1];
            // Every step takes 3 ms, so 3 of them fit into a tick.
            ReplayPanel panel = new ReplayPanel(new ReplayChoice(SETTINGS, List.of(record(12))), SETTINGS, new NetworkPanel(SETTINGS),
                    () -> work[0] += 3_000_000);
            panel.setSpeed(16);
            tick(panel, 11);
            assertEquals(30, panel.game().orElseThrow().world().steps());
            panel.setSpeed(1);
            tick(panel, 5);
            assertEquals(36, panel.game().orElseThrow().world().steps(), 1, "nothing is made up for later");
        });
    }

    @Test
    void steppingSwitchesAtOnce() throws Exception {
        onSwingThread(() -> {
            ReplayChoice choice = new ReplayChoice(SETTINGS, List.of(record(0), record(1)));
            ReplayPanel panel = new ReplayPanel(choice, SETTINGS, new NetworkPanel(SETTINGS));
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
                    new ReplayChoice(SETTINGS, List.of(new GenerationRecord(0, genome, 1, 1, 1, 1))), SETTINGS, new NetworkPanel(SETTINGS));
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
            panel[0] = new ReplayPanel(new ReplayChoice(SETTINGS, List.of(record(0))), SETTINGS, new NetworkPanel(SETTINGS));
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

    private int tickUntilFinished(ReplayPanel panel) {
        TrainingGame game = panel.game().orElseThrow();
        int ticks = 0;
        for (; ticks < 100_000 && !game.finished(); ticks++) {
            tick(panel, 1);
        }
        assertTrue(game.finished());
        return ticks;
    }

    private void tick(ReplayPanel panel, int times) {
        for (int i = 0; i < times; i++) {
            now += TICK;
            panel.tick(now);
        }
    }
}
