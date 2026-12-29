package lu.unreal.asteroids.ppo;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ForkJoinPool;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.omnius.ppo.LearningReport;
import lu.unreal.omnius.ppo.PpoSettings;
import lu.unreal.omnius.ppo.Schedule;

/** The command line of the prototype: trains a player with PPO, or opens a window that shows how it plays. */
public final class PpoCommand {
    private static final String USAGE = """
            Usage:
              ppo --train NAME [--minutes N] [--rounds N] [--threads N] [--runs-dir PATH]
                  only for a new training:
                  [--seed N] [--worlds N] [--steps-per-round N] [--steps-per-decision N] [--game-seconds N]
                  [--rounds-between-saves N] [--layers N,N,...] [--learning-rate X] [--planned-rounds N]
                  [--discount X] [--advantage-decay X] [--entropy X] [--epochs N] [--minibatches N]
              ppo --watch NAME [--round N] [--runs-dir PATH] [--minimized on|off]

            --train starts a training, or continues it if it exists. It goes on until Ctrl+C, unless --minutes or
            --rounds sets an end. It is saved every --rounds-between-saves rounds and ends only then. Ctrl+C loses
            what came after the last save.
            The learning rate and the entropy bonus fall evenly to a tenth during --planned-rounds and stay there. If
            they are 0, both never change.
            --watch opens a window with the latest snapshot, or with the last one up to --round.
            Trainings are in the folder ppo-runs, unless --runs-dir says something else.""";
    private static final Set<String> FOR_NEW = Set.of("--seed", "--worlds", "--steps-per-round",
            "--steps-per-decision", "--game-seconds", "--rounds-between-saves", "--layers", "--learning-rate",
            "--planned-rounds", "--discount", "--advantage-decay", "--entropy", "--epochs", "--minibatches");
    private static final Set<String> FOR_TRAINING = Set.of("--train", "--minutes", "--rounds", "--threads",
            "--runs-dir");
    private static final Set<String> FOR_WATCHING = Set.of("--watch", "--round", "--runs-dir", "--minimized");
    private static final long NANOS_BETWEEN_LINES = 15_000_000_000L;

    private final Map<String, String> options;
    private final PrintStream out;

    private PpoCommand(Map<String, String> options, PrintStream out) {
        this.options = options;
        this.out = out;
    }

    /** Runs the command. The program goes on while a window is open. */
    public static void main(String[] args) {
        int code = run(args, System.out, System.err);
        if (code != 0) {
            System.exit(code);
        }
    }

    /** Returns 0 for success, 1 for a failure and 2 for wrong arguments. */
    static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            PpoCommand command = new PpoCommand(parse(args), out);
            if (command.options.containsKey("--train")) {
                command.train();
            } else {
                command.watch();
            }
            return 0;
        } catch (IllegalArgumentException e) { // Also numbers that are none.
            err.println(e.getMessage());
            err.println(USAGE);
            return 2;
        } catch (IOException e) {
            err.println("Failed: " + e);
            return 1;
        }
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> options = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            if (i + 1 == args.length) {
                throw new IllegalArgumentException("A value is missing after " + args[i]);
            }
            if (options.put(args[i], args[i + 1]) != null) {
                throw new IllegalArgumentException("Given twice: " + args[i]);
            }
        }
        if (options.containsKey("--train") == options.containsKey("--watch")) {
            throw new IllegalArgumentException("Either --train or --watch is needed");
        }
        for (String option : options.keySet()) {
            boolean known = options.containsKey("--watch") ? FOR_WATCHING.contains(option)
                    : FOR_TRAINING.contains(option) || FOR_NEW.contains(option);
            if (!known) {
                throw new IllegalArgumentException("Unknown or not possible here: " + option);
            }
        }
        return options;
    }

    private PpoFolder folder(String name) {
        return new PpoFolder(Path.of(options.getOrDefault("--runs-dir", "ppo-runs")).resolve(name));
    }

    private void watch() throws IOException {
        PpoFolder folder = folder(options.get("--watch"));
        if (!folder.exists()) {
            throw new IOException("There is no such training: " + options.get("--watch"));
        }
        // Loaded only here, so that training works without a display.
        PpoWindow.open(folder, integer("--round", Integer.MAX_VALUE),
                options.getOrDefault("--minimized", "off").equals("on"));
    }

    private void train() throws IOException {
        int threads = integer("--threads", Math.max(1, Runtime.getRuntime().availableProcessors() - 1));
        double minutes = number("--minutes", Double.POSITIVE_INFINITY);
        int rounds = integer("--rounds", Integer.MAX_VALUE);
        PpoFolder folder = folder(options.get("--train"));
        if (!folder.exists()) {
            // Checked before anything is written.
            PpoSetup setup = newSetup();
            PpoTraining training = PpoTraining.create(setup, newSettings());
            folder.create(setup);
            folder.saveTraining(training.toJson());
            folder.saveSnapshot(0, training.policy());
        } else if (options.keySet().stream().anyMatch(FOR_NEW::contains)) {
            throw new IllegalArgumentException("The training exists already, and keeps its settings");
        }
        // Parallel streams use the pool that they are started in.
        try (FileChannel _ = folder.lock(); ForkJoinPool pool = new ForkJoinPool(threads)) {
            pool.submit(() -> {
                train(folder, minutes, rounds);
                return null;
            }).get();
        } catch (ExecutionException e) {
            // For example a full disk, files of another version, or numbers that got too large while learning.
            throw new IOException(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void train(PpoFolder folder, double minutes, int rounds) throws IOException {
        PpoTraining training = PpoTraining.resume(folder.setup(), folder.savedTraining());
        folder.shortenLog(training.round());
        out.println("Training goes on after round " + training.round());
        long start = System.nanoTime();
        long lastLine = start;
        while (!training.atSavePoint() || training.round() < rounds
                && System.nanoTime() - start < minutes * 60_000_000_000.0) {
            PpoTraining.Round round = training.playRound();
            folder.log(round);
            boolean snapshot = PpoFolder.isSnapshotDue(training.round());
            if (snapshot || training.atSavePoint()) {
                folder.saveSnapshot(training.round(), training.policy());
            }
            if (training.atSavePoint()) {
                folder.saveTraining(training.toJson());
            }
            long now = System.nanoTime();
            if (snapshot || training.atSavePoint() || now - lastLine >= NANOS_BETWEEN_LINES) {
                lastLine = now;
                out.println(line(round, (now - start) / 1e9));
            }
        }
        out.println("Saved after round " + training.round());
    }

    private static String line(PpoTraining.Round round, double seconds) {
        LearningReport report = round.report();
        SideBySideGames.Tally games = round.games();
        return String.format(Locale.ROOT, "%7.0f s  round %d: %.1f points a minute, %d games with %.0f points and %.0f s"
                + " on average, hits %.0f%% | entropy %.3f, KL %.4f, clipped %.0f%%, explained %.2f",
                seconds, report.round() + 1, games.points * 3600.0 / games.steps, games.finished,
                (double) games.finishedPoints / games.finished, games.finishedSteps / 60.0 / games.finished,
                100.0 * games.shotsHit / games.shotsFired, report.entropy(), report.approximateKl(),
                100 * report.clipShare(), report.explainedVariance());
    }

    private PpoSetup newSetup() {
        return new PpoSetup(options.containsKey("--seed") ? Long.parseLong(options.get("--seed")) : 1,
                integer("--steps-per-decision", 4), integer("--game-seconds", 180),
                integer("--rounds-between-saves", 200), Rules.standard());
    }

    private PpoSettings newSettings() {
        List<Integer> layers = Arrays.stream(options.getOrDefault("--layers", "64,64").split(","))
                .map(Integer::valueOf).toList();
        return PpoTraining.settings(integer("--worlds", 128))
                .stepsPerRound(integer("--steps-per-round", 128))
                .policyLayers(layers).valueLayers(layers)
                .learningRate(falling(number("--learning-rate", 3e-4)))
                // With 15 decisions a second, a reward after the 2 s of a shot still counts 86%, and after 13 s a third.
                .discount(number("--discount", 0.995))
                .advantageDecay(number("--advantage-decay", 0.95))
                .entropyBonus(falling(number("--entropy", 0.01)))
                .epochs(integer("--epochs", 4)).minibatches(integer("--minibatches", 16)).build();
    }

    private Schedule falling(double value) {
        int rounds = integer("--planned-rounds", 0);
        return rounds == 0 ? Schedule.constant(value) : Schedule.linear(value, value / 10, rounds);
    }

    private int integer(String option, int usual) {
        return options.containsKey(option) ? Integer.parseInt(options.get(option)) : usual;
    }

    private double number(String option, double usual) {
        return options.containsKey(option) ? Double.parseDouble(options.get(option)) : usual;
    }
}
