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
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;
import java.util.stream.Stream;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.ppo.Penalties;
import lu.unreal.asteroids.ppo.PpoLearning;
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
                        [--inputs basic|danger|toughness|health] [--hit-rate-power X]
                        [--extra-games-for N] [--same-games on|off] [--survivors N]
                        [--mode levels|survival] [--from RUN [--from-generation N]]
              asteroids --train NAME --method ppo [--seed N] [--rounds N] [--minutes N] [--threads N]
                        [--runs-dir PATH] [--mode levels|survival] [--game-minutes N]
                        [--inputs basic|danger|toughness|health] [--worlds N] [--steps-per-round N]
                        [--steps-per-decision N] [--rounds-between-saves N] [--layers N,N,...] [--learning-rate X]
                        [--planned-rounds N] [--discount X] [--advantage-decay X] [--entropy X] [--epochs N]
                        [--minibatches N] [--ship-loss-penalty N] [--turn-change-penalty N]
                        [--closeness-penalty N] [--closeness-distance N] [--penalties-from-round N]
              asteroids --evaluate NAME [--runs-dir PATH]

            --train starts a run, or continues it if it exists. It goes on until Ctrl+C, unless --generations,
            --rounds or --minutes sets an end. --method says how it trains: neat (evolution: many networks play, and
            the best have children that differ a little; the usual one) or ppo (one network plays, and learns from its
            own games what pays off).

            With neat: --start-connections says how many random connections each of the first networks has,
            or all or none. --add-node and --add-connection are the probabilities, from 0 to 1, that a child gets a new
            node or connection. --weight-nudge says how far a child's weights move, from 0 to 5.
            --game-minutes is the longest time of a game, from 1 to 60. With --rising-levels on, training games also
            start at later levels once the players have mastered the earlier ones. --inputs says what the networks
            sense: basic, danger to also sense the next collision, toughness to also sense how much armour the nearest
            asteroids have left, or health to also sense how many hit points they have left, armoured or not.
            --hit-rate-power rewards aiming in training only: the points in the fitness are multiplied by the hit rate
            to this power, from 0 (off, the usual value) to 3.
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

            With ppo: a round is --worlds games side by side with --steps-per-round decisions each, usually 128 and 128.
            A decision counts for --steps-per-decision steps of the game, of which there are 60 in a second. The run is
            saved after every --rounds-between-saves rounds, usually 50, or 200 with --mode survival. All games are cut
            off then. A limit is extended to the next save, but Ctrl+C loses the rounds since the last one.
            --layers are the hidden nodes of the network, such as 64,64. The learning rate and the entropy bonus, which
            rewards trying things out, fall evenly to a tenth during --planned-rounds and stay there; with 0, the usual
            value, they never change. --discount says how much a reward still counts one decision earlier, and
            --advantage-decay how far ahead real rewards are used instead of estimates. The network learns --epochs
            times from each round, in --minibatches parts.
            --ship-loss-penalty (up to 10000) and --turn-change-penalty (up to 1000) make the network avoid losing its
            ship and changing directly between left and right. --closeness-penalty (up to 1000) makes it keep away from
            asteroids: it is what each second costs in which the ship touches one, and falls evenly to 0 where the space
            between them is --closeness-distance, from 10 to 400 units and usually 100. It costs nothing with a shield.
            Penalties are in points, but count only for learning, never in any score. 0 is off and the usual value.
            Large ones teach a beginner to flee and not to shoot, so they only begin after round
            --penalties-from-round, usually 500; with 0, they count from the start.

            Except for limits, threads and the folder, these can only be chosen for a new run.
            --evaluate compares the best player of a run with a simple scripted one.""";
    private static final Set<String> TRAIN_OPTIONS = Set.of("--train", "--method", "--seed", "--minutes", "--threads",
            "--runs-dir", "--mode", "--game-minutes", "--inputs");
    private static final Set<String> NEAT_OPTIONS = Set.of("--population", "--games", "--generations",
            "--start-connections", "--add-node", "--add-connection", "--weight-nudge", "--rising-levels",
            "--hit-rate-power", "--extra-games-for", "--same-games", "--survivors", "--from", "--from-generation");
    private static final Set<String> PPO_OPTIONS = Set.of("--rounds", "--worlds", "--steps-per-round",
            "--steps-per-decision", "--rounds-between-saves", "--layers", "--learning-rate", "--planned-rounds",
            "--discount", "--advantage-decay", "--entropy", "--epochs", "--minibatches", "--ship-loss-penalty",
            "--turn-change-penalty", "--closeness-penalty", "--closeness-distance", "--penalties-from-round");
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
            String option = args[i];
            if (Stream.of(TRAIN_OPTIONS, NEAT_OPTIONS, PPO_OPTIONS, EVALUATE_OPTIONS)
                    .noneMatch(known -> known.contains(option))) {
                throw new UsageException("Unknown option: " + args[i]);
            }
            if (i + 1 == args.length || args[i + 1].startsWith("--")) {
                throw new UsageException("A value is missing after " + args[i]);
            }
            if (options.put(args[i], args[i + 1]) != null) {
                throw new UsageException(args[i] + " was given twice");
            }
        }
        boolean trains = options.containsKey("--train");
        for (String option : options.keySet()) {
            // Whether options fit the method is only known once it is clear whether the run exists.
            if (!trains && !EVALUATE_OPTIONS.contains(option) || trains && option.equals("--evaluate")) {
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

    private Optional<Method> method() {
        String value = options.get("--method");
        if (value == null) {
            return Optional.empty();
        }
        return Optional.of(Stream.of(Method.values()).filter(method -> method.label().equals(value)).findFirst()
                .orElseThrow(() -> new UsageException("--method must be neat or ppo: " + value)));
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
                () -> PlayerRecord.champion(players.generations()).orElseThrow().generation());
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
                    && List.of(run, RunFiles.folderName(run)).contains(folder.toString())) {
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
        List<RunSummary> runs = Run.list(root);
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
        Path folder = root.resolve(RunFiles.folderName(name));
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
        Optional<Path> existing = find(root, name);
        Optional<Method> asked = method();
        Method method = existing.isPresent() ? Run.method(existing.get()) : asked.orElse(Method.NEAT);
        if (asked.isPresent() && asked.get() != method) {
            err.println("This run trains with " + method.label() + ", which can't be changed: " + existing.get());
            return WRONG_ARGUMENTS;
        }
        for (String option : options.keySet()) {
            if ((method == Method.PPO ? NEAT_OPTIONS : PPO_OPTIONS).contains(option)) {
                throw new UsageException(option + " can't be used with --method " + method.label());
            }
        }
        return switch (method) {
            case NEAT -> trainNeat(root, name, existing);
            case PPO -> trainPpo(root, name, existing);
        };
    }

    private int threads() {
        return number("--threads", 1, 1_000).orElse((long) Run.defaultThreads()).intValue();
    }

    private TrainingLimit limit(String units) {
        return new TrainingLimit(
                number(units, 1, Integer.MAX_VALUE).stream().mapToInt(Long::intValue).findFirst(),
                number("--minutes", 1, 1_000_000).map(Duration::ofMinutes));
    }

    private int trainPpo(Path root, String name, Optional<Path> existing) throws IOException {
        TrainingLimit limit = limit("--rounds");
        int threads = threads();
        PpoRun run;
        if (existing.isPresent()) {
            run = PpoRun.open(existing.get(), threads);
            PpoRunSettings saved = run.settings();
            boolean same;
            try {
                same = asAsked(saved).equals(saved);
            } catch (UsageException e) {
                run.close();
                throw e;
            }
            if (!same) {
                run.close();
                err.println("This run was started with other settings, which can't be changed: " + describe(saved));
                return WRONG_ARGUMENTS;
            }
            out.println("Continuing after " + (run.next() - 1) + " rounds: " + run.folder());
        } else {
            GameMode mode = mode().orElse(GameMode.LEVELS);
            run = PpoRun.create(root, asAsked(PpoRunSettings.usual(name, ThreadLocalRandom.current().nextLong(), mode)),
                    threads);
            out.println("New run: " + run.folder());
        }
        out.println(describe(run.settings()) + ", " + threads + " threads");
        warn(run);
        return train(run, limit, new PlayerPrinter(run));
    }

    /** Returns the settings with everything that the options ask for. */
    private PpoRunSettings asAsked(PpoRunSettings settings) {
        PpoLearning learning = settings.learning();
        Penalties penalties = settings.penalties();
        try {
            return new PpoRunSettings(settings.name(),
                    number("--seed", Long.MIN_VALUE, Long.MAX_VALUE).orElse(settings.seed()),
                    inputs().orElse(settings.inputs()), mode().orElse(settings.mode()),
                    whole("--game-minutes", settings.gameMinutes()),
                    whole("--steps-per-decision", settings.stepsPerDecision()),
                    whole("--rounds-between-saves", settings.roundsBetweenSaves()),
                    new PpoLearning(whole("--worlds", learning.worlds()),
                            whole("--steps-per-round", learning.stepsPerRound()),
                            Optional.ofNullable(options.get("--layers")).map(PpoLearning::layers)
                                    .orElse(learning.layers()),
                            decimal("--learning-rate", 1).orElse(learning.learningRate()),
                            whole("--planned-rounds", learning.plannedRounds()),
                            decimal("--discount", 1).orElse(learning.discount()),
                            decimal("--advantage-decay", 1).orElse(learning.advantageDecay()),
                            decimal("--entropy", 1).orElse(learning.entropyBonus()),
                            whole("--epochs", learning.epochs()), whole("--minibatches", learning.minibatches())),
                    new Penalties(whole("--ship-loss-penalty", penalties.shipLost()),
                            whole("--turn-change-penalty", penalties.turnChange()),
                            whole("--closeness-penalty", penalties.closeness()),
                            whole("--closeness-distance", penalties.closeness() == 0
                                    ? Penalties.USUAL_DISTANCE : penalties.closenessDistance()),
                            whole("--penalties-from-round", penalties.equals(Penalties.NONE)
                                    ? Penalties.USUAL_AFTER_ROUND : penalties.afterRound())),
                    settings.rulesVersion(), settings.rules(), settings.created());
        } catch (IllegalArgumentException e) {
            throw new UsageException(e.getMessage());
        }
    }

    /** Reads a number whose limits the settings know. */
    private int whole(String option, int usual) {
        return number(option, 0, Integer.MAX_VALUE).map(Long::intValue).orElse(usual);
    }

    private int trainNeat(Path root, String name, Optional<Path> existing) throws IOException {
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
        TrainingLimit limit = limit("--generations");
        int threads = threads();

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
        warn(run);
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
        return train(run, limit, new GenerationPrinter(rising));
    }

    private void warn(Run run) {
        run.warnings().forEach(warning -> err.println("Warning: " + warning));
        warnAboutRules(run.settings().rulesChanged());
        if (run.settings().balanceChanged()) {
            out.println("This run keeps the balance values it was started with. They differ from balance.json.");
        }
    }

    private int train(Run run, TrainingLimit limit, Printer printer) {
        Method method = run.settings().method();
        TrainingService service = new TrainingService(run, printer, clock);
        Thread stopper = new Thread(() -> {
            // Ctrl+C. The process ends as soon as this thread does.
            service.close();
            if (printer.saveFailure == null) {
                out.println("Stopped. The run can be continued: " + finished(run) + ".");
            } else {
                err.println(describe(printer.saveFailure, method));
            }
            out.flush();
        }, "stop-training");
        Runtime.getRuntime().addShutdownHook(stopper);
        service.start(limit);
        printer.stopped.acquireUninterruptibly();
        if (run instanceof PpoRun ppo && run.unsaved() > 0 && run.lastSaveFailure().isEmpty()
                && printer.failure == null) {
            out.println("Training goes on to round " + (run.next() - 1 + ppo.roundsUntilSave())
                    + ", which is saved, so that nothing is lost.");
            service.start(new TrainingLimit(OptionalInt.of(ppo.roundsUntilSave()), Optional.empty()));
            printer.stopped.acquireUninterruptibly();
        }
        service.close();
        try {
            Runtime.getRuntime().removeShutdownHook(stopper);
        } catch (IllegalStateException e) {
            return DONE; // Ctrl+C was pressed, so the process is about to end.
        }
        if (printer.saveFailure != null) {
            err.println(describe(printer.saveFailure, method));
            return FAILED;
        }
        if (printer.failure != null) {
            err.println("Training failed: " + printer.failure);
            return FAILED;
        }
        boolean rising = run.settings() instanceof RunSettings neat && neat.risingStartLevels();
        PlayerRecord.champion(run.history()).ifPresent(champion -> out.println(format(
                "Best player so far%s: %s %d, test score %.1f", rising ? " in games from level 1" : "", method.unit(),
                champion.number(), champion.testScore())));
        return DONE;
    }

    private static String finished(Run run) {
        return switch (run) {
            case TrainingRun neat -> neat.nextGeneration() + " generations are finished";
            case PpoRun ppo -> ppo.next() - 1 - ppo.unsaved() + " rounds are saved"
                    + (ppo.unsaved() == 0 ? "" : ". The " + ppo.unsaved() + " after them are played again, with the"
                    + " same results");
        };
    }

    /** Prints what the training does. */
    private abstract class Printer implements TrainingListener {
        /** Gets a permit whenever the training stops. */
        final Semaphore stopped = new Semaphore(0);
        volatile Throwable failure;
        /** Why the end of the training could not be saved, known once the service is closed. */
        volatile Throwable saveFailure;
        private long lineStart = System.nanoTime();

        /** Returns the seconds since the last line. */
        final double seconds() {
            long now = System.nanoTime();
            double seconds = (now - lineStart) / 1e9;
            lineStart = now;
            return seconds;
        }

        final void warnAboutSave(IOException failure) {
            err.println("This could not be saved yet. Training goes on, and the next save tries again: " + failure);
        }

        @Override
        public void stateChanged(TrainingService.State state, Throwable failure) {
            if (state == TrainingService.State.CLOSED) {
                saveFailure = failure;
            } else if (failure != null) {
                this.failure = failure;
            }
            if (state != TrainingService.State.RUNNING) {
                stopped.release();
            }
        }
    }

    /** Prints a line for each generation. */
    private final class GenerationPrinter extends Printer {
        private final boolean rising;

        /** @param rising whether to print the start levels too */
        GenerationPrinter(boolean rising) {
            this.rising = rising;
        }

        @Override
        public void progressed(int next, Optional<PlayerRecord> player, Optional<IOException> saveFailure) {
            if (player.orElse(null) instanceof GenerationRecord record) {
                out.println(format("%11d  %12.1f  %15.1f  %10.1f  %7d  %7.1f", record.generation(),
                        record.bestFitness(), record.averageFitness(), record.testScore(), record.species(), seconds())
                        + (rising ? format("  %11d  %16.1f", record.startLevel(), record.startLevelScore()) : ""));
            }
            saveFailure.ifPresent(this::warnAboutSave);
        }
    }

    /** Prints a line for each player that is kept, and for each save. */
    private final class PlayerPrinter extends Printer {
        private final PpoRun run;
        private int unsaved;

        PlayerPrinter(PpoRun run) {
            this.run = run;
            out.println("The test score is the average of " + run.settings().testGames() + " games in which the network"
                    + " always does what it finds best. Points per minute are those of training, where it also tries"
                    + " things out.");
            out.println("    round  test score  points/min  hours played  seconds");
        }

        @Override
        public void progressed(int next, Optional<PlayerRecord> player, Optional<IOException> saveFailure) {
            player.ifPresent(record -> out.println(format("%9d  %10.1f  %10s  %12.1f  %7.1f", record.number(),
                    record.testScore(),
                    Double.isNaN(record.trainingAverage()) ? "-" : format("%.1f", record.trainingAverage()),
                    run.settings().minutesPlayed(record.number()) / 60, seconds())));
            if (unsaved > 0 && run.unsaved() == 0) {
                out.println(format("%9d  saved", next - 1));
            }
            unsaved = run.unsaved();
            saveFailure.ifPresent(this::warnAboutSave);
        }
    }

    private int evaluate() throws IOException {
        String name = options.get("--evaluate");
        Path root = root();
        Path folder = find(root, name).orElseThrow(() -> new IOException("there is no run named " + name + " in "
                + root));
        Optional<? extends PlayerRecord> champion;
        TrainingSettings settings;
        List<String> warnings;
        switch (Run.method(folder)) {
            case NEAT -> {
                try (RunFolder run = RunFolder.open(folder)) {
                    champion = PlayerRecord.champion(run.history());
                    settings = run.settings();
                    warnings = run.warnings();
                }
            }
            case PPO -> {
                try (PpoFolder run = PpoFolder.open(folder, new FileOperations())) {
                    champion = PlayerRecord.champion(run.records());
                    settings = run.settings();
                    warnings = run.warnings();
                }
            }
            default -> throw new AssertionError();
        }
        warnings.forEach(warning -> err.println("Warning: " + warning));
        String unit = settings.method().unit();
        if (champion.isEmpty()) {
            err.println((settings.method() == Method.PPO ? "This run has no player with test games yet: "
                    : "This run has no finished generation yet: ") + folder);
            return FAILED;
        }
        warnAboutRules(settings.rulesChanged());
        Evaluation evaluation = Evaluation.of(champion.get(), settings, game -> { }, () -> false);
        out.println("Average of " + Seeds.EVALUATION_GAMES + " games that training has never used");
        for (Evaluation.Comparison games : evaluation.comparisons()) {
            out.println();
            out.println("Games of at most " + games.minutes() + (games.minutes() == 1 ? " minute" : " minutes")
                    + (games.isCommon() ? ", to compare players of all runs with the same mode" : ", as in this run"));
            out.println(format("%-24s  %8s  %8s  %8s", "", "Score", "Seconds", "Hit rate"));
            print("Best, from " + unit + " " + champion.get().number(), games.player());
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

    private static String describe(Throwable saveFailure, Method method) {
        return "Stopped. The last " + method.units(2) + " could not be saved, and will be trained again when the run"
                + " continues: " + saveFailure;
    }

    private static String describe(PpoRunSettings settings) {
        PpoLearning learning = settings.learning();
        return "method ppo, seed " + settings.seed() + ", mode " + settings.mode().label() + ", minutes of a game "
                + settings.gameMinutes() + ", inputs " + settings.inputs().label() + ", steps per decision "
                + settings.stepsPerDecision() + ", rounds between saves " + settings.roundsBetweenSaves()
                + ", games side by side " + learning.worlds() + ", decisions of each in a round "
                + learning.stepsPerRound() + ", hidden layers " + PpoLearning.text(learning.layers())
                + ", learning rate " + PpoLearning.text(learning.learningRate()) + ", planned rounds " + learning.plannedRounds()
                + ", discount " + learning.discount() + ", advantage decay " + learning.advantageDecay()
                + ", entropy bonus " + learning.entropyBonus() + ", passes over each round " + learning.epochs()
                + ", minibatches " + learning.minibatches() + ", penalties only for learning: for a lost ship "
                + settings.penalties().shipLost() + ", for changing between left and right "
                + settings.penalties().turnChange() + ", for each second touching an asteroid "
                + settings.penalties().closeness() + (settings.penalties().closeness() == 0 ? ""
                        : ", which falls to 0 at a distance of " + settings.penalties().closenessDistance())
                + (settings.penalties().equals(Penalties.NONE) ? ""
                        : ", penalties count after round " + settings.penalties().afterRound());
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
