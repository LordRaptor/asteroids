package lu.unreal.asteroids.ui.training;

import java.awt.Component;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.ppo.PpoLearning;
import lu.unreal.asteroids.ppo.Penalties;
import lu.unreal.asteroids.ppo.PpoSetup;
import lu.unreal.asteroids.ppo.PpoTraining;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.PpoRunSettings;
import lu.unreal.asteroids.training.RoundRecord;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.Activation;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.neat.Settings;
import lu.unreal.omnius.ppo.Policy;
import lu.unreal.omnius.training.Trainer;
import lu.unreal.omnius.training.TrainerSettings;

/** Generations without any training, and a way to paint and test panels without a window. */
final class Records {
    private static final List<Genome> GENOMES = genomes();

    private Records() {
    }

    interface Test {
        void run() throws Exception;
    }

    /** Networks that grow a little from one to the next. */
    private static List<Genome> genomes() {
        Settings settings = Settings.builder(InputSet.BASIC.count(), Senses.OUTPUTS, BrainKind.withoutMemory())
                .outputActivation(Activation.TANH).build();
        Trainer trainer = Trainer.create(Neat.create(settings, 7),
                TrainerSettings.builder().populationSize(20).parallel(false).build());
        List<Genome> genomes = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            genomes.add(trainer.evolve((genome, _) -> genome.nodes().size()).best());
        }
        return genomes;
    }

    static GenerationRecord record(int generation, double testScore, double averageFitness) {
        return new GenerationRecord(generation, GENOMES.get(Math.min(generation, GENOMES.size() - 1)),
                averageFitness * 2, averageFitness, testScore, 5);
    }

    static GenerationRecord record(int generation) {
        return record(generation, 100 * generation, 50 * generation);
    }

    /** Generations with scores that rise and jump about, like those of a real run. */
    static List<GenerationRecord> history(int generations) {
        List<GenerationRecord> records = new ArrayList<>();
        for (int i = 0; i < generations; i++) {
            double progress = 1 - Math.exp(-3.0 * i / Math.max(60, generations));
            double noise = Math.sin(i * 12.9898) * 43758.5453;
            noise -= Math.floor(noise);
            records.add(record(i, 150 + 8000 * progress * (0.6 + 0.4 * noise), 60 + 3000 * progress * (0.8 + 0.2 * noise)));
        }
        return records;
    }

    static final PpoRunSettings PPO = PpoRunSettings.usual("ppo", 1, GameMode.LEVELS).withTimes(1, 4, 50);
    private static final Policy POLICY =
            PpoTraining.create(new PpoSetup(1, InputSet.BASIC, GameMode.LEVELS, 4, 600, 50, Worlds.RULES, Penalties.NONE),
                    PpoLearning.DEFAULT.withRound(1, 4, 1, 1)).policy();

    static RoundRecord round(int number, double testScore, double trainingAverage) {
        return new RoundRecord(number, POLICY, testScore, trainingAverage);
    }

    /** Players of a run with PPO that get better, with the gaps between their rounds that a real run has. */
    static List<RoundRecord> rounds(int players) {
        List<RoundRecord> records = new ArrayList<>();
        int number = 0;
        for (GenerationRecord like : history(players)) {
            records.add(round(number, like.testScore(), number == 0 ? Double.NaN : like.averageFitness()));
            number += Math.clamp(number / 10, 1, 250);
        }
        return records;
    }

    static void onSwingThread(Test test) throws Exception {
        Throwable[] failure = new Throwable[1];
        try {
            EventQueue.invokeAndWait(() -> {
                try {
                    test.run();
                } catch (Throwable e) {
                    failure[0] = e;
                }
            });
        } catch (InvocationTargetException e) {
            throw new AssertionError(e);
        }
        switch (failure[0]) {
            case null -> { }
            case Exception e -> throw e;
            case Error e -> throw e;
            default -> throw new AssertionError(failure[0]);
        }
    }

    /** Waits, away from Swing's thread. The time limit is that of the test. */
    static void await(Callable<Boolean> condition) throws Exception {
        while (!condition.call()) {
            Thread.sleep(5);
        }
    }

    /** Lays a component out and paints it, without a window. */
    static BufferedImage paint(Component component, int width, int height) {
        component.setSize(width, height);
        layOut(component);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        component.paint(g);
        g.dispose();
        return image;
    }

    private static void layOut(Component component) {
        if (component instanceof Container container) {
            container.doLayout();
            for (Component child : container.getComponents()) {
                layOut(child);
            }
        }
    }

    /** Finds a component by its type, and by its name unless that is {@code null}. */
    static <T extends Component> T find(Container parent, Class<T> type, String name) {
        List<T> found = new ArrayList<>();
        collect(parent, type, name, found);
        if (found.size() != 1) {
            throw new AssertionError(found.size() + " components named " + name);
        }
        return found.getFirst();
    }

    private static <T extends Component> void collect(Container parent, Class<T> type, String name, List<T> found) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child) && (name == null || name.equals(child.getName()))) {
                found.add(type.cast(child));
            }
            if (child instanceof Container container) {
                collect(container, type, name, found);
            }
        }
    }
}
