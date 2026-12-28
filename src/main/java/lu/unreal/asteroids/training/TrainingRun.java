package lu.unreal.asteroids.training;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.IntToLongFunction;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.training.GenerationReport;
import lu.unreal.omnius.training.Trainer;

/**
 * A training run that is saved after every generation. The results depend only on its settings: not on the number of
 * threads, nor on how often it was closed and opened again.
 *
 * <p>Only one thread at a time may train or close it. The other methods are safe from any thread.
 */
public final class TrainingRun implements AutoCloseable {
    private final RunFolder folder;
    private final Trainer trainer;
    private final int maxSteps;
    private final ThreadPoolExecutor pool;
    private final AtomicInteger finishedGames = new AtomicInteger();
    /** The start levels of the next generation. */
    private volatile StartLevels startLevels;
    private volatile IOException lastSaveFailure;

    private TrainingRun(RunFolder folder, int threads, int maxSteps) {
        this.folder = folder;
        this.maxSteps = maxSteps;
        startLevels = folder.startLevels();
        trainer = folder.trainer().orElseGet(() -> NeatDefaults.newTrainer(folder.settings()));
        AtomicInteger number = new AtomicInteger();
        pool = new ThreadPoolExecutor(threads, threads, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), task -> {
            Thread thread = new Thread(task, "training-game-" + number.incrementAndGet() + " of "
                    + folder.settings().name());
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            return thread;
        });
    }

    /** The number of threads that leaves one core free for the display. */
    public static int defaultThreads() {
        return Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
    }

    /**
     * Creates a run in a new folder.
     *
     * @param threads how many games are played at the same time
     */
    public static TrainingRun create(Path root, RunSettings settings, int threads) throws IOException {
        return create(root, settings, threads, settings.maxSteps(), new FileOperations());
    }

    /** @param maxSteps the length of the games, instead of that in the settings, so that tests are quick */
    static TrainingRun create(Path root, RunSettings settings, int threads, int maxSteps, FileOperations files)
            throws IOException {
        checkThreads(threads);
        return start(RunFolder.create(root, settings, files), threads, maxSteps);
    }

    /**
     * Opens a saved run.
     *
     * @throws RunLockedException if it is already open
     * @throws RunVersionException if another version of the game made it, and this one can't read it
     * @throws IOException if it can't be read, or is too damaged to continue
     */
    public static TrainingRun open(Path folder, int threads) throws IOException {
        checkThreads(threads);
        RunFolder opened = RunFolder.open(folder);
        return start(opened, threads, opened.settings().maxSteps());
    }

    static TrainingRun open(Path folder, int threads, int maxSteps, FileOperations files) throws IOException {
        checkThreads(threads);
        return start(RunFolder.open(folder, files), threads, maxSteps);
    }

    private static void checkThreads(int threads) {
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be at least 1: " + threads);
        }
    }

    private static TrainingRun start(RunFolder folder, int threads, int maxSteps) throws IOException {
        try {
            return new TrainingRun(folder, threads, maxSteps);
        } catch (Throwable e) {
            folder.close();
            throw e;
        }
    }

    public RunSettings settings() {
        return folder.settings();
    }

    /** The folder with the files of this run. */
    public Path folder() {
        return folder.folder();
    }

    /**
     * Whether the balance in {@code balance.json} is another one than that of this run. The run keeps its own, so
     * this is no problem, but its players learn another game than the one that is played from the menu.
     */
    public boolean balanceChanged() {
        return !settings().rules().equals(Rules.standard());
    }

    /**
     * Whether the run was started by a version of the game that plays differently, so that replays of old players can
     * differ from their games.
     */
    public boolean rulesChanged() {
        return settings().rulesVersion() != World.RULES_VERSION;
    }

    /** What was wrong with the files when the run was opened, in sentences for the user. Usually empty. */
    public List<String> warnings() {
        return folder.warnings();
    }

    /** The number of the next generation, which is also the number of finished ones. */
    public int nextGeneration() {
        return folder.nextGeneration();
    }

    /**
     * The finished generations in their order, as a list that never changes. If the history file was damaged, some
     * can be missing, so a position in the list need not be the number of a generation.
     */
    public List<GenerationRecord> history() {
        return folder.history();
    }

    /** At which levels the training games of the next generation start. */
    public StartLevels startLevels() {
        return startLevels;
    }

    /** The generation with the best player so far, by test score. */
    public Optional<GenerationRecord> champion() {
        return GenerationRecord.champion(history());
    }

    /**
     * Trains one generation and saves it. If saving fails, the training can go on, see {@link #lastSaveFailure()}.
     *
     * @param cancelled asked often and from several threads
     * @throws CancellationException if it was cancelled; the generation can then be trained again
     */
    public GenerationRecord trainGeneration(BooleanSupplier cancelled) {
        StartLevels levels = startLevels;
        Scores[] scores = new Scores[1];
        double[] testScore = new double[1];
        double[] startLevelScore = new double[1];
        StartLevels[] next = {levels};
        try {
            // The trainer moves on as soon as it has the scores. So the test games are played before that, and
            // cancelling them leaves it unchanged as well.
            GenerationReport report = trainer.evolveTogether((genomes, random) -> {
                scores[0] = playTrainingGames(genomes, levels, cancelled);
                Genome best = genomes.get(scores[0].best);
                testScore[0] = average(playTestGames(best, cancelled), GameResult::score);
                startLevelScore[0] = testScore[0];
                if (settings().risingStartLevels()) {
                    List<GameResult> results = playStartLevelGames(best, levels.highest(), cancelled);
                    startLevelScore[0] = average(results, GameResult::score);
                    next[0] = levels.after((int) results.stream().filter(GameResult::mastered).count());
                }
                return scores[0].fitness;
            });
            GenerationRecord record = new GenerationRecord(report.generation(), report.best(), report.bestScore(),
                    scores[0].averageFitness, testScore[0], report.species().size(), levels.highest(),
                    startLevelScore[0]);
            startLevels = next[0];
            save(record);
            return record;
        } finally {
            finishedGames.set(0);
        }
    }

    private void save(GenerationRecord record) {
        try {
            folder.save(record, trainer.toJson(), startLevels);
            lastSaveFailure = null;
        } catch (IOException e) {
            lastSaveFailure = e;
        }
    }

    /**
     * What the training games of a generation say.
     *
     * @param fitness what the trainer gets for each player
     * @param best the position of the best player
     * @param averageFitness the average of all players in the games that all of them play
     */
    private record Scores(double[] fitness, int best, double averageFitness) {
    }

    private Scores playTrainingGames(List<Genome> genomes, StartLevels levels, BooleanSupplier cancelled) {
        HitRateReward reward = settings().evolution().hitRateReward();
        Selection selection = settings().evolution().selection();
        List<List<GameResult>> results = playEach(genomes, settings().gamesPerPlayer(),
                game -> settings().trainingSeed(trainer.generation(), game), levels, cancelled);
        double[] fitness = results.stream().mapToDouble(reward::fitness).toArray();
        double average = average(fitness);
        if (selection.hasExtraGames()) {
            playExtraGames(genomes, results, fitness, levels, cancelled);
        }
        return new Scores(fitness, indexOfHighest(fitness), average);
    }

    /** Lets the best players play more games, and changes the fitness as {@link Selection#useAllGames} says. */
    private void playExtraGames(List<Genome> genomes, List<List<GameResult>> results, double[] fitness,
                                StartLevels levels, BooleanSupplier cancelled) {
        Selection selection = settings().evolution().selection();
        List<Integer> chosen = Selection.best(fitness, selection.playersWithExtraGames());
        List<List<GameResult>> extra = playEach(chosen.stream().map(genomes::get).toList(), Selection.EXTRA_GAMES,
                game -> settings().extraSeed(trainer.generation(), game), levels, cancelled);
        double[] allGames = new double[chosen.size()];
        for (int i = 0; i < allGames.length; i++) {
            List<GameResult> all = new ArrayList<>(results.get(chosen.get(i)));
            all.addAll(extra.get(i));
            allGames[i] = settings().evolution().hitRateReward().fitness(all);
        }
        Selection.useAllGames(fitness, chosen, allGames);
    }

    /** Lets every player play the same training games, spread over the start levels. Returns the results of each. */
    private List<List<GameResult>> playEach(List<Genome> players, int games, IntToLongFunction seeds,
                                            StartLevels levels, BooleanSupplier cancelled) {
        List<Game> all = new ArrayList<>();
        for (Genome player : players) {
            for (int game = 0; game < games; game++) {
                all.add(new Game(player, seeds.applyAsLong(game), levels.of(game, games)));
            }
        }
        List<GameResult> results = play(all, cancelled, finishedGames);
        return IntStream.range(0, players.size()).mapToObj(i -> results.subList(i * games, (i + 1) * games)).toList();
    }

    private List<GameResult> playTestGames(Genome genome, BooleanSupplier cancelled) {
        List<Game> games = new ArrayList<>();
        for (int game = 0; game < Seeds.TEST_GAMES; game++) {
            games.add(new Game(genome, Seeds.test(game), 1));
        }
        return play(games, cancelled, new AtomicInteger());
    }

    private List<GameResult> playStartLevelGames(Genome genome, int level, BooleanSupplier cancelled) {
        List<Game> games = new ArrayList<>();
        for (int game = 0; game < StartLevels.GAMES; game++) {
            games.add(new Game(genome, Seeds.startLevel(settings().seed(), trainer.generation(), game), level));
        }
        return play(games, cancelled, new AtomicInteger());
    }

    /** Adds the values in the order of the games, because another order could be rounded differently. */
    private static double average(List<GameResult> results, ToDoubleFunction<GameResult> value) {
        double sum = 0;
        for (GameResult result : results) {
            sum += value.applyAsDouble(result);
        }
        return sum / results.size();
    }

    private static double average(double[] values) {
        double sum = 0;
        for (double value : values) {
            sum += value;
        }
        return sum / values.length;
    }

    /** Returns the first of the highest values, which is also what the trainer calls the best. */
    private static int indexOfHighest(double[] values) {
        int highest = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i] > values[highest]) {
                highest = i;
            }
        }
        return highest;
    }

    private record Game(Genome genome, long seed, int startLevel) {
    }

    /** Plays games on all threads, and returns the results in the same order once no game is running any more. */
    private List<GameResult> play(List<Game> games, BooleanSupplier cancelled, AtomicInteger finished) {
        AtomicBoolean stop = new AtomicBoolean();
        BooleanSupplier stopped = () -> stop.get() || cancelled.getAsBoolean();
        List<Future<GameResult>> futures = new ArrayList<>();
        for (Game game : games) {
            futures.add(pool.submit(() -> {
                try {
                    if (stopped.getAsBoolean()) {
                        // Building the worlds and networks of all games that wait would take long.
                        throw new CancellationException("the game was cancelled");
                    }
                    GameResult result = new TrainingGame(game.seed, settings(),
                            new BrainPlayer(game.genome, settings().evolution().inputs()), maxSteps,
                            game.startLevel).play(stopped);
                    finished.incrementAndGet();
                    return result;
                } catch (Throwable e) {
                    stop.set(true);
                    throw e;
                }
            }));
        }
        List<GameResult> results = new ArrayList<>();
        Throwable failure = null;
        boolean interrupted = false;
        for (Future<GameResult> future : futures) {
            while (true) {
                try {
                    results.add(future.get());
                    break;
                } catch (ExecutionException e) {
                    // The other games only stopped because of the one that failed.
                    if (failure == null || failure instanceof CancellationException) {
                        failure = e.getCause();
                    }
                    break;
                } catch (InterruptedException e) {
                    interrupted = true;
                    stop.set(true);
                }
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
        switch (failure) {
            case null -> {
                return results;
            }
            case RuntimeException e -> throw e;
            case Error e -> throw e;
            default -> throw new IllegalStateException(failure);
        }
    }

    /** How many games are played at the same time. */
    public int threads() {
        return pool.getCorePoolSize();
    }

    /**
     * Changes how many games are played at the same time, also during a generation. That does not change the results.
     * Threads that are no longer wanted finish their game first. Safe from any thread.
     */
    public synchronized void setThreads(int threads) {
        checkThreads(threads);
        // The core size must never be above the maximum.
        if (threads > pool.getMaximumPoolSize()) {
            pool.setMaximumPoolSize(threads);
            pool.setCorePoolSize(threads);
        } else {
            pool.setCorePoolSize(threads);
            pool.setMaximumPoolSize(threads);
        }
    }

    /** The training games of the current generation that are finished. */
    int finishedGames() {
        return finishedGames.get();
    }

    /** The training games of a generation, with the extra ones of the best players. The few test games are not counted. */
    int gamesPerGeneration() {
        return settings().population() * settings().gamesPerPlayer()
                + settings().evolution().selection().playersWithExtraGames() * Selection.EXTRA_GAMES;
    }

    /** Why the last generation could not be saved, or nothing if everything is saved. */
    public Optional<IOException> lastSaveFailure() {
        return Optional.ofNullable(lastSaveFailure);
    }

    /**
     * Lets others open the run, after another attempt to save what could not be saved before.
     *
     * @throws IOException if saving failed again; the run is closed anyway
     */
    @Override
    public void close() throws IOException {
        pool.shutdown();
        folder.close();
    }
}
