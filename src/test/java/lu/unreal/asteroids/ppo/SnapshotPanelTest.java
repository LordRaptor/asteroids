package lu.unreal.asteroids.ppo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.ppo.Policy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Plays without a window: the tests give the time. */
class SnapshotPanelTest {
    private static final PpoSetup SETUP = new PpoSetup(3, 4, 2, 2, Worlds.RULES);

    @TempDir
    private Path runs;

    @Test
    void playsSnapshotsInTheSameGameAndFindsNewOnes() throws Exception {
        PpoFolder folder = new PpoFolder(runs.resolve("run"));
        folder.create(SETUP);
        PpoTraining training = PpoTraining.create(SETUP, PpoTraining.settings(4).stepsPerRound(16).build());
        for (int round = 0; round < 3; round++) {
            folder.saveSnapshot(round, training.policy());
            folder.log(training.playRound());
        }
        EventQueue.invokeAndWait(() -> {
            try {
                SnapshotPanel panel = new SnapshotPanel(folder, 1);
                assertEquals(1, panel.round());
                long seed = panel.world().seed();
                long now = 0;
                for (int i = 0; i < 50; i++) {
                    panel.tick(now += 20_000_000);
                }
                assertTrue(panel.world().steps() > 30);
                assertEquals(alone(folder.policy(1), seed, (int) panel.world().steps(), false),
                        Worlds.describe(panel.world()));

                panel.setSampling(true);
                panel.choose(2);
                assertEquals(2, panel.round());
                assertEquals(seed, panel.world().seed());
                paint(panel);

                folder.saveSnapshot(7, training.policy());
                for (int i = 0; i < 200 && panel.world().seed() == seed; i++) {
                    panel.tick(now += 20_000_000);
                }
                panel.choose(3);
                assertEquals(7, panel.round());
                panel.choose(100);
                assertEquals(7, panel.round());
                assertEquals(2, new SnapshotPanel(folder, 6).round());
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
    }

    private static String alone(Policy policy, long seed, int steps, boolean sampling) {
        World world = new World(seed, 0, Worlds.RULES);
        PolicyPilot pilot = new PolicyPilot(policy, SETUP.stepsPerDecision(), sampling);
        for (int i = 0; i < steps; i++) {
            world.step(pilot.decide(world));
        }
        return Worlds.describe(world);
    }

    private static void paint(SnapshotPanel panel) {
        panel.setSize(900, 700);
        panel.doLayout();
        BufferedImage image = new BufferedImage(900, 700, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        panel.paint(g);
        g.dispose();
    }
}
