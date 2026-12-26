package lu.unreal.asteroids.training;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/** Trains and evaluates players from the command line, without a window. */
public final class TrainCommand {
    private static final String USAGE = """
            Usage:
              asteroids --train NAME [--seed N] [--population N] [--games N] [--generations N] [--minutes N]
                        [--threads N] [--runs-dir PATH]
              asteroids --evaluate NAME [--runs-dir PATH]

            --train starts a run, or continues it if it exists. It goes on until Ctrl+C, unless --generations or
            --minutes sets an end. --evaluate compares the best player of a run with a simple scripted one.""";
    private static final Set<String> TRAIN_OPTIONS = Set.of("--train", "--seed", "--population", "--games",
            "--generations", "--minutes", "--threads", "--runs-dir");
    private static final Set<String> EVALUATE_OPTIONS = Set.of("--evaluate", "--runs-dir");

    private static final int DONE = 0;
    private static final int FAILED = 1;
    private static final int WRONG_ARGUMENTS = 2;

    private final Map<String, String> options;
    private final PrintStream out;
    private final PrintStream err;
    /** The time in nanoseconds. */
    private final LongSupplier clock;

    private TrainCommand(Map<String, String> options, PrintStream out, PrintStream err, LongSupplier clock) {
        this.clock = clock;
        this.options = options;
        this.out = out;
        this.err = err;
    }

    /**
     * Runs a command and returns when it is done.
     *
     * @return the exit code: 0 for success, 1 for a failure, 2 for wrong arguments
     */
    public static int run(String[] args, PrintStream out, PrintStream err) {
        return run(args, out, err, System::nanoTime);
    }

    static int run(String[] args, PrintStream out, PrintStream err, LongSupplier clock) {
        try {
            Map<String, String> options = parse(args);
            TrainCommand command = new TrainCommand(options, out, err, clock);
            return options.containsKey("--train") ? command.train() : command.evaluate();
        } catch (UsageException e) {
            err.println(e.getMessage());
            err.println(USAGE);
            return WRONG_ARGUMENTS;
        } catch (IOException e) {
            err.println(e instanceof RunLockedException ? e.getMessage() : "Failed: " + e.getMessage());
            return FAILED;
        }
    }

    private static final class UsageException extends RuntimeException {
        private static final long serialVersionUID = 1;

        UsageException(String message) {
            super(message);
        }
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> options = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) {
            if (!TRAIN_OPTIONS.contains(args[i]) && !EVALUATE_OPTIONS.contains(args[i])) {
                throw new UsageException("Unknown option: " + args[i]);
            }
            if (i + 1 == args.length || args[i + 1].startsWith("--")) {
                throw new UsageException("A value is missing after " + args[i]);
            }
            if (options.put(args[i], args[i + 1]) != null) {
                throw new UsageException(args[i] + " was given twice");
            }
        }
        Set<String> allowed = options.containsKey("--train") ? TRAIN_OPTIONS : EVALUATE_OPTIONS;
        for (String option : options.keySet()) {
            if (!allowed.contains(option)) {
                throw new UsageException(option + " can't be used here");
            }
        }
        if (!options.containsKey("--train") && !options.containsKey("--evaluate")) {
            throw new UsageException("Use --train or --evaluate");
        }
        return options;
    }

    private Optional<Long> number(String option, long lowest, long highest) {
        String value = options.get(option);
        if (value == null) {
            return Optional.empty();
        }
        try {
            long number = Long.parseLong(value);
            if (number >= lowest && number <= highest) {
                return Optional.of(number);
            }
        } catch (NumberFormatException e) {
            // Same message as for a number out of range.
        }
        throw new UsageException(option + " must be a whole number from " + lowest + " to " + highest + ": " + value);
    }

    private Path root() {
        String path = options.get("--runs-dir");
        try {
            return path == null ? RunFolder.defaultRoot() : Path.of(path);
        } catch (InvalidPathException e) {
            throw new UsageException("--runs-dir is not a valid path: " + e.getMessage());
        }
    }

    /** Finds a run by its name, or by its folder if several runs have the same name. */
    private static Optional<Path> find(Path root, String name) throws IOException {
        List<RunSummary> runs = RunFolder.list(root);
        List<RunSummary> named = runs.stream().filter(run -> run.name().equals(name)).toList();
        if (named.size() == 1) {
            return Optional.of(named.getFirst().folder());
        }
        for (RunSummary run : runs) {
            if (run.folder().getFileName().toString().equals(name)) {
                return Optional.of(run.folder());
            }
        }
        if (named.size() > 1) {
            throw new IOException("several runs have this name. Use the name of a folder instead: "
                    + String.join(", ", named.stream().map(run -> run.folder().getFileName().toString()).toList()));
        }
        // A damaged run is not in the list. Opening it says what is wrong, instead of starting a new one.
        Path folder = root.resolve(RunFolder.folderName(name));
        boolean damaged = Files.exists(folder.resolve("run.json"))
                && runs.stream().noneMatch(run -> run.folder().equals(folder));
        return damaged ? Optional.of(folder) : Optional.empty();
    }

    private int train() throws IOException {
        String name = options.get("--train");
        if (name.isBlank()) {
            throw new UsageException("The name must not be empty");
        }
        Path root = root();
        Optional<Long> seed = number("--seed", Long.MIN_VALUE, Long.MAX_VALUE);
        Optional<Long> population = number("--population", 2, 10_000);
        Optional<Long> games = number("--games", 1, 100);
        long generations = number("--generations", 1, Integer.MAX_VALUE).orElse(Long.MAX_VALUE);
        Optional<Duration> time = number("--minutes", 1, 1_000_000).map(Duration::ofMinutes);
        int threads = number("--threads", 1, 1_000).orElse((long) TrainingRun.defaultThreads()).intValue();

        Optional<Path> existing = find(root, name);
        TrainingRun run;
        if (existing.isPresent()) {
            run = TrainingRun.open(existing.get(), threads);
            RunSettings saved = run.settings();
            if (seed.isPresent() && seed.get() != saved.seed()
                    || population.isPresent() && population.get() != saved.population()
                    || games.isPresent() && games.get() != saved.gamesPerPlayer()) {
                run.close();
                err.println("This run was started with other settings, which can't be changed: " + describe(saved));
                return WRONG_ARGUMENTS;
            }
            out.println("Continuing after " + run.nextGeneration() + " generations: " + run.folder());
        } else {
            run = TrainingRun.create(root, new RunSettings(name,
                    seed.orElseGet(() -> ThreadLocalRandom.current().nextLong()),
                    population.orElse((long) RunSettings.DEFAULT_POPULATION).intValue(),
                    games.orElse((long) RunSettings.DEFAULT_GAMES_PER_PLAYER).intValue(),
                    World.RULES_VERSION, Rules.standard(), Instant.now()), threads);
            out.println("New run: " + run.folder());
        }
        out.println(describe(run.settings()) + ", " + threads + " threads");
        run.warnings().forEach(warning -> err.println("Warning: " + warning));
        warnAboutRules(run.rulesChanged());
        if (run.balanceChanged()) {
            out.println("This run keeps the balance values it was started with. They differ from balance.json.");
        }
        return train(run, generations, time);
    }

    private int train(TrainingRun run, long generations, Optional<Duration> time) {
        out.println(" generation  best fitness  average fitness  test score  species  seconds");
        Printer printer = new Printer(generations, time);
        TrainingService service = new TrainingService(run, printer);
        printer.service = service;
        Thread stopper = new Thread(() -> {
            // Ctrl+C. The process ends as soon as this thread does.
            service.close();
            if (printer.saveFailure == null) {
                out.println("Stopped. The run can be continued: " + run.nextGeneration()
                        + " generations are finished.");
            } else {
                err.println(describe(printer.saveFailure));
            }
            out.flush();
        }, "stop-training");
        Runtime.getRuntime().addShutdownHook(stopper);
        service.start();
        try {
            printer.done.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        service.close();
        try {
            Runtime.getRuntime().removeShutdownHook(stopper);
        } catch (IllegalStateException e) {
            return DONE; // Ctrl+C was pressed, so the process is about to end.
        }
        if (printer.saveFailure != null) {
            err.println(describe(printer.saveFailure));
            return FAILED;
        }
        if (printer.failure != null) {
            err.println("Training failed: " + printer.failure);
            return FAILED;
        }
        run.champion().ifPresent(champion -> out.println(format("Best player so far: generation %d, test score %.1f",
                champion.generation(), champion.testScore())));
        return DONE;
    }

    /** Prints a line for each generation, and decides when it is enough. */
    private final class Printer implements TrainingListener {
        final CountDownLatch done = new CountDownLatch(1);
        volatile TrainingService service;
        volatile Throwable failure;
        /** Why the last generations could not be saved, known once the service is closed. */
        volatile Throwable saveFailure;
        private final Optional<Duration> time;
        private final long start = clock.getAsLong();
        private long generationsLeft;
        private long generationStart = start;

        Printer(long generations, Optional<Duration> time) {
            generationsLeft = generations;
            this.time = time;
        }

        @Override
        public void generationFinished(GenerationRecord record, Optional<IOException> saveFailure) {
            long now = clock.getAsLong();
            generationsLeft--;
            if (generationsLeft == 0 || time.isPresent() && now - start >= time.get().toNanos()) {
                service.pause();
            }
            out.println(format("%11d  %12.1f  %15.1f  %10.1f  %7d  %7.1f", record.generation(), record.bestFitness(),
                    record.averageFitness(), record.testScore(), record.species(), (now - generationStart) / 1e9));
            generationStart = now;
            saveFailure.ifPresent(e -> err.println("This generation could not be saved yet. Training goes on, and the "
                    + "next save tries again: " + e));
        }

        @Override
        public void stateChanged(TrainingService.State state, Throwable failure) {
            if (state == TrainingService.State.CLOSED) {
                saveFailure = failure;
            } else if (failure != null) {
                this.failure = failure;
            }
            if (state != TrainingService.State.RUNNING) {
                done.countDown();
            }
        }
    }

    private int evaluate() throws IOException {
        String name = options.get("--evaluate");
        Path root = root();
        Path folder = find(root, name).orElseThrow(() -> new IOException("there is no run named " + name + " in "
                + root));
        Optional<GenerationRecord> champion;
        RunSettings settings;
        try (RunFolder run = RunFolder.open(folder)) {
            champion = GenerationRecord.champion(run.history());
            settings = run.settings();
            run.warnings().forEach(warning -> err.println("Warning: " + warning));
        }
        if (champion.isEmpty()) {
            err.println("This run has no finished generation yet: " + folder);
            return FAILED;
        }
        warnAboutRules(settings.rulesVersion() != World.RULES_VERSION);
        Evaluation evolved = Evaluation.of(settings.rules(), new BrainPlayer(champion.get().best()));
        Evaluation scripted = Evaluation.of(settings.rules(), new SpinAndFirePlayer());
        out.println("Average of " + Seeds.EVALUATION_GAMES + " games that training has never used");
        out.println(format("%-24s  %8s  %8s", "", "Score", "Hit rate"));
        out.println(format("%-24s  %8.1f  %7.1f%%", "Best, from generation " + champion.get().generation(),
                evolved.score, 100 * evolved.hitRate));
        out.println(format("%-24s  %8.1f  %7.1f%%", "SpinAndFirePlayer", scripted.score, 100 * scripted.hitRate));
        out.println(scripted.score == 0 ? "Ratio: none, because SpinAndFirePlayer has no points"
                : format("Ratio: %.2f", evolved.score / scripted.score));
        return DONE;
    }

    private record Evaluation(double score, double hitRate) {
        static Evaluation of(Rules rules, Player player) {
            double score = 0;
            long fired = 0;
            long hit = 0;
            for (int game = 0; game < Seeds.EVALUATION_GAMES; game++) {
                GameResult result = TrainingGame.play(Seeds.evaluation(game), rules, player, () -> false);
                score += result.score();
                fired += result.shotsFired();
                hit += result.shotsHit();
            }
            return new Evaluation(score / Seeds.EVALUATION_GAMES, fired == 0 ? 0 : (double) hit / fired);
        }
    }

    private void warnAboutRules(boolean changed) {
        if (changed) {
            err.println("Warning: the rules of the game have changed since this run was started. Its players can now "
                    + "play differently than their scores say.");
        }
    }

    private static String describe(Throwable saveFailure) {
        return "Stopped. The last generations could not be saved, and will be trained again when the run continues: "
                + saveFailure;
    }

    private static String describe(RunSettings settings) {
        return "seed " + settings.seed() + ", population " + settings.population() + ", games per player "
                + settings.gamesPerPlayer();
    }

    private static String format(String format, Object... values) {
        return String.format(Locale.ROOT, format, values);
    }
}
