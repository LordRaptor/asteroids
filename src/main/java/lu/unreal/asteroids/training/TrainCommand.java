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
import java.util.stream.Stream;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/** Trains and evaluates players from the command line, without a window. */
public final class TrainCommand {
    private static final String USAGE = """
            Usage:
              asteroids --train NAME [--seed N] [--population N] [--games N] [--generations N] [--minutes N]
                        [--threads N] [--runs-dir PATH]
                        [--start-connections N] [--add-node P] [--add-connection P]
                        [--weight-nudge X] [--game-minutes N] [--rising-levels on|off]
                        [--inputs basic|danger|toughness] [--hit-rate-power X]
                        [--extra-games-for N] [--same-games on|off] [--survivors N]
                        [--mode levels|survival] [--from RUN [--from-generation N]]
              asteroids --evaluate NAME [--runs-dir PATH]

            --train starts a run, or continues it if it exists. It goes on until Ctrl+C, unless --generations or
            --minutes sets an end. --start-connections says how many random connections each of the first networks has,
            or all or none. --add-node and --add-connection are the probabilities, from 0 to 1, that a child gets a new
            node or connection. --weight-nudge says how far a child's weights move, from 0 to 5.
            --game-minutes is the longest time of a game, from 1 to 60. With --rising-levels on, training games also
            start at later levels once the players have mastered the earlier ones. --inputs says what the networks
            sense: basic, danger to also sense the next collision, or toughness to also sense how much armour the
            nearest asteroids have left. --hit-rate-power rewards aiming in training only: the points in the fitness
            are multiplied by the hit rate to this power, from 0 (off, the usual value) to 3.
            --extra-games-for lets the best N players of each generation play 10 more games, which then decide their
            order; 0 is off and the usual value. With --same-games on, every generation plays the games of the first
            one instead of new ones.
            --survivors says how many of the best of each species go on unchanged, from 0 to 10, usually 1. They take
            the places of children, and a species has only about 15 of 150 players, so a large number slows learning.
            With --mode survival, games have no levels: asteroids keep coming until the ship is lost. Such games last at
            most 15 minutes unless --game-minutes says something else, and can't have --rising-levels.
            --from starts with changed copies of a player of another run instead of random networks: its best one, or the
            best of the generation that --from-generation says. RUN is the name of the run or the path of its folder. It
            can be from an older version of the game that can't continue it, since version 1.13, and never changes. The
            inputs are those of the player unless --inputs says something else.
            These can only be chosen for a new run.
            --evaluate compares the best player of a run with a simple scripted one.""";
    private static final Set<String> TRAIN_OPTIONS = Set.of("--train", "--seed", "--population", "--games",
            "--generations", "--minutes", "--threads", "--runs-dir", "--start-connections", "--add-node",
            "--add-connection", "--weight-nudge", "--game-minutes", "--rising-levels", "--inputs",
            "--hit-rate-power", "--extra-games-for", "--same-games", "--survivors",
            "--mode", "--from", "--from-generation");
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

    private Optional<Double> decimal(String option, double highest) {
        String value = options.get(option);
        if (value == null) {
            return Optional.empty();
        }
        try {
            double number = Double.parseDouble(value);
            if (number >= 0 && number <= highest) {
                return Optional.of(number);
            }
        } catch (NumberFormatException e) {
            // Same message as for a number out of range.
        }
        throw new UsageException(option + " must be a number from 0 to " + format("%.0f", highest) + ": " + value);
    }

    private Optional<Boolean> onOrOff(String option) {
        return switch (options.get(option)) {
            case null -> Optional.empty();
            case "on" -> Optional.of(true);
            case "off" -> Optional.of(false);
            default -> throw new UsageException(option + " must be on or off: " + options.get(option));
        };
    }

    private Optional<InputSet> inputs() {
        String value = options.get("--inputs");
        if (value == null) {
            return Optional.empty();
        }
        List<String> labels = Stream.of(InputSet.values()).map(InputSet::label).toList();
        if (!labels.contains(value)) {
            throw new UsageException("--inputs must be one of " + String.join(", ", labels) + ": " + value);
        }
        return Optional.of(InputSet.values()[labels.indexOf(value)]);
    }

    private Optional<GameMode> mode() {
        String value = options.get("--mode");
        if (value == null) {
            return Optional.empty();
        }
        return Optional.of(Stream.of(GameMode.values()).filter(mode -> mode.label().equals(value)).findFirst()
                .orElseThrow(() -> new UsageException("--mode must be levels or survival: " + value)));
    }

    private Optional<Integer> startingConnections(InputSet inputs) {
        String option = "--start-connections";
        return switch (options.get(option)) {
            case "all" -> Optional.of(Evolution.allConnections(inputs));
            case "none" -> Optional.of(0);
            case null, default -> number(option, 0, Evolution.allConnections(inputs)).map(Long::intValue);
        };
    }

    /** Finds the players that {@code --from} asks for. */
    private static SavedPlayers players(Path root, String from) throws IOException {
        Optional<Path> named = find(root, from);
        if (named.isPresent()) {
            return RunFolder.players(named.get());
        }
        try {
            Path folder = Path.of(from);
            if (Files.exists(folder.resolve("run.json"))) {
                return RunFolder.players(folder);
            }
        } catch (InvalidPathException e) {
            // Same message as for a folder that isn't there.
        }
        throw new IOException("there is no run named " + from + " in " + root + ", and no folder of a run at this path");
    }

    /** The player that a new run starts from. */
    private Optional<Origin> origin(Path root, Optional<Integer> generation) throws IOException {
        String from = options.get("--from");
        if (from == null) {
            return Optional.empty();
        }
        SavedPlayers players = players(root, from);
        players.warning().ifPresent(warning -> err.println("Warning: " + warning));
        int chosen = generation.orElseGet(
                () -> GenerationRecord.champion(players.generations()).orElseThrow().generation());
        return Optional.of(players.origin(chosen).orElseThrow(() -> new IOException("the history of " + players.run()
                + " has no generation " + chosen + ". The last one is "
                + players.generations().getLast().generation())));
    }

    /** Whether a run started from the player that is asked for. The other run need not exist any more. */
    private boolean startedFrom(RunSettings saved, Path root, Optional<Integer> generation) {
        String from = options.get("--from");
        if (from == null) {
            return true;
        }
        if (saved.origin().isEmpty()
                || generation.isPresent() && generation.get() != saved.origin().get().generation()) {
            return false;
        }
        String run = saved.origin().get().run();
        try {
            Path folder = Path.of(from).getFileName();
            if (run.equals(from) || folder != null
                    && List.of(run, RunFolder.folderName(run)).contains(folder.toString())) {
                return true;
            }
            return run.equals(players(root, from).run()); // The folder can have another name than the run.
        } catch (IOException | InvalidPathException e) {
            return false;
        }
    }

    /** Whether a run starts as asked. The number of all connections can be another one in that run. */
    private boolean startsWith(Evolution saved, int connections) {
        return "all".equals(options.get("--start-connections")) ? saved.startsWithAll()
                : saved.startingConnections() == connections;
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
        Optional<InputSet> inputs = inputs();
        Optional<Double> addNode = decimal("--add-node", 1);
        Optional<Double> addConnection = decimal("--add-connection", 1);
        Optional<Double> weightNudge = decimal("--weight-nudge", Evolution.LARGEST_NUDGE);
        Optional<Double> hitRatePower = decimal("--hit-rate-power", HitRateReward.LARGEST_POWER);
        Optional<Long> extraGamesFor = number("--extra-games-for", 0, 10_000);
        Optional<Boolean> sameGames = onOrOff("--same-games");
        Optional<Long> survivors = number("--survivors", 0, Selection.MOST_SURVIVORS);
        Optional<Long> gameMinutes = number("--game-minutes", 1, RunSettings.LONGEST_GAME_MINUTES);
        Optional<GameMode> mode = mode();
        Optional<Boolean> risingLevels = onOrOff("--rising-levels");
        Optional<Integer> fromGeneration = number("--from-generation", 0, Integer.MAX_VALUE).map(Long::intValue);
        if (fromGeneration.isPresent() && !options.containsKey("--from")) {
            throw new UsageException("--from-generation needs --from");
        }
        if (options.containsKey("--start-connections") && options.containsKey("--from")) {
            throw new UsageException("--start-connections can't be used with --from: the first networks have the"
                    + " connections of the player");
        }
        TrainingLimit limit = new TrainingLimit(
                number("--generations", 1, Integer.MAX_VALUE).stream().mapToInt(Long::intValue).findFirst(),
                number("--minutes", 1, 1_000_000).map(Duration::ofMinutes));
        int threads = number("--threads", 1, 1_000).orElse((long) TrainingRun.defaultThreads()).intValue();

        Optional<Path> existing = find(root, name);
        TrainingRun run;
        if (existing.isPresent()) {
            run = TrainingRun.open(existing.get(), threads);
            RunSettings saved = run.settings();
            Optional<Integer> start;
            try {
                start = startingConnections(inputs.orElse(saved.evolution().inputs()));
            } catch (UsageException e) {
                run.close();
                throw e;
            }
            if (seed.isPresent() && seed.get() != saved.seed()
                    || population.isPresent() && population.get() != saved.population()
                    || games.isPresent() && games.get() != saved.gamesPerPlayer()
                    || gameMinutes.isPresent() && gameMinutes.get() != saved.gameMinutes()
                    || mode.isPresent() && mode.get() != saved.mode()
                    || risingLevels.isPresent() && risingLevels.get() != saved.risingStartLevels()
                    || inputs.isPresent() && inputs.get() != saved.evolution().inputs()
                    || start.isPresent() && !startsWith(saved.evolution(), start.get())
                    || addNode.isPresent() && addNode.get() != saved.evolution().addNode()
                    || addConnection.isPresent() && addConnection.get() != saved.evolution().addConnection()
                    || weightNudge.isPresent() && weightNudge.get() != saved.evolution().weightNudge()
                    || hitRatePower.isPresent()
                    && hitRatePower.get() != saved.evolution().hitRateReward().power()
                    || extraGamesFor.isPresent()
                    && extraGamesFor.get() != saved.evolution().selection().playersWithExtraGames()
                    || sameGames.isPresent() && sameGames.get() != saved.evolution().selection().sameGames()
                    || survivors.isPresent()
                    && survivors.get() != saved.evolution().selection().survivorsPerSpecies()
                    || !startedFrom(saved, root, fromGeneration)) {
                run.close();
                err.println("This run was started with other settings, which can't be changed: " + describe(saved));
                return WRONG_ARGUMENTS;
            }
            out.println("Continuing after " + run.nextGeneration() + " generations: " + run.folder());
            if (saved.risingStartLevels()) {
                out.println("The next games start at levels 1 to " + run.startLevels().highest() + ".");
            }
        } else {
            Optional<Origin> origin = origin(root, fromGeneration);
            InputSet sensed = inputs.or(() -> origin.map(Origin::inputs)).orElse(Evolution.DEFAULT.inputs());
            try {
                origin.ifPresent(player -> player.withInputs(sensed));
            } catch (IllegalArgumentException e) {
                throw new UsageException("--inputs " + sensed.label() + " can't be used here. " + e.getMessage());
            }
            int connections = startingConnections(sensed).orElse(Evolution.DEFAULT.startingConnections());
            double newConnection = addConnection.orElse(Evolution.DEFAULT.addConnection());
            if (connections == 0 && newConnection == 0) {
                throw new UsageException("--add-connection must be more than 0 if networks start with no connections");
            }
            int gamesPerPlayer = games.orElse((long) RunSettings.DEFAULT_GAMES_PER_PLAYER).intValue();
            GameMode played = mode.orElse(GameMode.LEVELS);
            if (risingLevels.orElse(false) && played != GameMode.LEVELS) {
                throw new UsageException("--rising-levels on can't be used with --mode survival, which has no levels");
            }
            if (risingLevels.orElse(false) && gamesPerPlayer < 2) {
                throw new UsageException("--rising-levels on needs at least 2 --games");
            }
            int players = population.orElse((long) RunSettings.DEFAULT_POPULATION).intValue();
            int retested = extraGamesFor.map(Long::intValue)
                    .orElse(Selection.DEFAULT.playersWithExtraGames());
            if (retested == 1 || retested > players) {
                throw new UsageException("--extra-games-for must be 0, or from 2 to the population of " + players + ": "
                        + retested);
            }
            Evolution evolution = new Evolution(sensed, connections,
                    addNode.orElse(Evolution.DEFAULT.addNode()), newConnection,
                    weightNudge.orElse(Evolution.DEFAULT.weightNudge()),
                    hitRatePower.map(HitRateReward::ofPower).orElse(Evolution.DEFAULT.hitRateReward()),
                    new Selection(retested, sameGames.orElse(Selection.DEFAULT.sameGames()),
                            survivors.map(Long::intValue).orElse(Selection.DEFAULT.survivorsPerSpecies())));
            run = TrainingRun.create(root, new RunSettings(name,
                    seed.orElseGet(() -> ThreadLocalRandom.current().nextLong()),
                    players,
                    gamesPerPlayer,
                    gameMinutes.orElse((long) RunSettings.defaultGameMinutes(played)).intValue(), played,
                    risingLevels.orElse(false),
                    World.RULES_VERSION, Rules.standard(), evolution, Instant.now(), origin), threads);
            out.println("New run: " + run.folder());
        }
        out.println(describe(run.settings()) + ", " + threads + " threads");
        run.warnings().forEach(warning -> err.println("Warning: " + warning));
        warnAboutRules(run.rulesChanged());
        if (run.balanceChanged()) {
            out.println("This run keeps the balance values it was started with. They differ from balance.json.");
        }
        return train(run, limit);
    }

    private int train(TrainingRun run, TrainingLimit limit) {
        boolean rising = run.settings().risingStartLevels();
        if (run.settings().evolution().hitRateReward().isOn()) {
            out.println("The hit rate counts in the fitness, so fitness is not points. The test score is.");
        }
        Selection selection = run.settings().evolution().selection();
        if (selection.hasExtraGames()) {
            out.println("The best fitness is the average of the best player's "
                    + run.settings().gamesOfTheBest() + " games, also the extra ones.");
        }
        out.println(" generation  best fitness  average fitness  test score  species  seconds"
                + (rising ? "  start level  score from there" : ""));
        Printer printer = new Printer(rising);
        TrainingService service = new TrainingService(run, printer, clock);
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
        service.start(limit);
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
        run.champion().ifPresent(champion -> out.println(format("Best player so far%s: generation %d, test score %.1f",
                rising ? " in games from level 1" : "", champion.generation(), champion.testScore())));
        return DONE;
    }

    /** Prints a line for each generation. */
    private final class Printer implements TrainingListener {
        final CountDownLatch done = new CountDownLatch(1);
        volatile TrainingService service;
        volatile Throwable failure;
        /** Why the last generations could not be saved, known once the service is closed. */
        volatile Throwable saveFailure;
        private final boolean rising;
        private long generationStart = System.nanoTime();

        /** @param rising whether to print the start levels too */
        Printer(boolean rising) {
            this.rising = rising;
        }

        @Override
        public void generationFinished(GenerationRecord record, Optional<IOException> saveFailure) {
            long now = System.nanoTime();
            out.println(format("%11d  %12.1f  %15.1f  %10.1f  %7d  %7.1f", record.generation(), record.bestFitness(),
                    record.averageFitness(), record.testScore(), record.species(), (now - generationStart) / 1e9)
                    + (rising ? format("  %11d  %16.1f", record.startLevel(), record.startLevelScore()) : ""));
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
        Evaluation evaluation = Evaluation.of(champion.get().best(), settings, game -> { }, () -> false);
        out.println("Average of " + Seeds.EVALUATION_GAMES + " games that training has never used");
        for (Evaluation.Comparison games : evaluation.comparisons()) {
            out.println();
            out.println("Games of at most " + games.minutes() + (games.minutes() == 1 ? " minute" : " minutes")
                    + (games.isCommon() ? ", to compare players of all runs with the same mode" : ", as in this run"));
            out.println(format("%-24s  %8s  %8s  %8s", "", "Score", "Seconds", "Hit rate"));
            print("Best, from generation " + champion.get().generation(), games.player());
            print("SpinAndFirePlayer", games.spinAndFire());
            out.println(games.ratio().isEmpty() ? "Ratio: none, because SpinAndFirePlayer has no points"
                    : format("Ratio: %.2f", games.ratio().getAsDouble()));
        }
        return DONE;
    }

    private void print(String player, Evaluation.Result result) {
        out.println(format("%-24s  %8.1f  %8.1f  %7.1f%%", player, result.score(), result.seconds(),
                100 * result.hitRate()));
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
                + settings.gamesPerPlayer() + ", mode " + settings.mode().label() + ", minutes of a game "
                + settings.gameMinutes()
                + ", inputs " + settings.evolution().inputs().label()
                + ", survivors per species " + settings.evolution().selection().survivorsPerSpecies()
                + settings.origin().map(origin -> ", starting from generation " + origin.generation() + " of "
                + origin.run()).orElse(", starting connections " + settings.evolution().startingConnections())
                + ", new node "
                + settings.evolution().addNode() + ", new connection " + settings.evolution().addConnection()
                + ", weight nudge " + settings.evolution().weightNudge()
                + (settings.evolution().hitRateReward().isOn()
                ? ", hit rate power " + settings.evolution().hitRateReward().power() : "")
                + (settings.evolution().selection().hasExtraGames()
                ? ", extra games for the best " + settings.evolution().selection().playersWithExtraGames() : "")
                + (settings.evolution().selection().sameGames() ? ", same games in every generation" : "")
                + (settings.risingStartLevels() ? ", rising start levels" : "");
    }

    private static String format(String format, Object... values) {
        return String.format(Locale.ROOT, format, values);
    }
}
