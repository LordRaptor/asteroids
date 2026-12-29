package lu.unreal.asteroids.training;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import lu.unreal.asteroids.ppo.PpoTraining;
import lu.unreal.omnius.ppo.Policy;

/**
 * A run in which one network learns with PPO, round after round. Its players are snapshots of this network, many in the
 * first rounds and fewer later. The results depend only on the settings: not on the number of threads, nor on when it
 * was paused, or closed and opened again.
 *
 * <p>Running games can't be saved, so the run is saved only after every {@link PpoRunSettings#roundsBetweenSaves}
 * rounds, and closing it loses the rounds since then. They are played again when it continues, with the same results. A
 * pause loses nothing.
 */
public final class PpoRun implements Run {
    private static final int LARGEST_GAP = 250;

    private final PpoFolder folder;
    private final PpoTraining training;
    private final int maxSteps;
    private final ForkJoinPool pool;
    private final CopyOnWriteArrayList<RoundRecord> records;
    /** The players whose test games are not finished, by their round. */
    private final TreeMap<Integer, Policy> untested;
    /** The running test games, or {@code null}. */
    private volatile TestGames testGames;
    /** How many decisions of the running round are made in every game. */
    private volatile int decisions;
    private volatile int finishedRounds;
    private volatile int savedRounds;
    private volatile IOException lastSaveFailure;
    /** Why the training can't go on, or {@code null}. After an error, the state in memory can't be trusted. */
    private RuntimeException failure;

    /**
     * One attempt to play the test games of a player. After a pause, some games of it can still go on while the next
     * attempt runs, so each has its own counter.
     */
    private record TestGames(int round, AtomicInteger finished) {
    }

    private PpoRun(PpoFolder folder, int threads, int maxSteps) {
        this.folder = folder;
        this.maxSteps = maxSteps;
        PpoRunSettings settings = folder.settings();
        training = folder.openedTrainer() == null
                ? PpoTraining.create(settings.setup(maxSteps), settings.learning())
                : PpoTraining.resume(settings.setup(maxSteps), folder.openedTrainer());
        records = new CopyOnWriteArrayList<>(folder.records());
        untested = folder.untested();
        if (training.round() == 0 && records.isEmpty() && untested.isEmpty()) {
            keepPlayer();
        }
        finishedRounds = training.round();
        savedRounds = finishedRounds;
        AtomicInteger number = new AtomicInteger();
        pool = new ForkJoinPool(threads, of -> {
            ForkJoinWorkerThread thread = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(of);
            thread.setName("training-" + number.incrementAndGet() + " of " + settings.name());
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            return thread;
        }, null, false);
    }

    /**
     * Creates a run in a new folder.
     *
     * @param threads how many threads play games and learn at the same time
     */
    public static PpoRun create(Path root, PpoRunSettings settings, int threads) throws IOException {
        return create(root, settings, threads, settings.maxSteps(), new FileOperations());
    }

    /** @param maxSteps the length of the games, instead of that in the settings, so that tests are quick */
    static PpoRun create(Path root, PpoRunSettings settings, int threads, int maxSteps, FileOperations files)
            throws IOException {
        checkThreads(threads);
        return start(PpoFolder.create(root, settings, files), threads, maxSteps);
    }

    /** Opens a saved run, see {@link Run#open}. */
    static PpoRun open(Path folder, int threads) throws IOException {
        checkThreads(threads);
        PpoFolder opened = PpoFolder.open(folder, new FileOperations());
        return start(opened, threads, opened.settings().maxSteps());
    }

    static PpoRun open(Path folder, int threads, int maxSteps, FileOperations files) throws IOException {
        checkThreads(threads);
        return start(PpoFolder.open(folder, files), threads, maxSteps);
    }

    private static void checkThreads(int threads) {
        if (threads < 1) {
            throw new IllegalArgumentException("threads must be at least 1: " + threads);
        }
    }

    private static PpoRun start(PpoFolder folder, int threads, int maxSteps) throws IOException {
        try {
            return new PpoRun(folder, threads, maxSteps);
        } catch (Throwable e) {
            folder.close();
            throw e;
        }
    }

    /** Whether a player is kept after this many rounds: every time at first, later after a tenth more, at most 250. */
    static boolean isPlayerDue(int round) {
        int due = 0;
        while (due < round) {
            due += Math.clamp(due / 10, 1, LARGEST_GAP);
        }
        return due == round;
    }

    @Override
    public PpoRunSettings settings() {
        return folder.settings();
    }

    @Override
    public Path folder() {
        return folder.folder();
    }

    @Override
    public List<String> warnings() {
        return folder.warnings();
    }

    @Override
    public List<RoundRecord> history() {
        return List.copyOf(records);
    }

    @Override
    public int next() {
        return finishedRounds + 1;
    }

    /** How many rounds are played until the next save. */
    int roundsUntilSave() {
        int between = settings().roundsBetweenSaves();
        return between - finishedRounds % between;
    }

    @Override
    public Optional<PlayerRecord> train(BooleanSupplier closing, BooleanSupplier pausing) {
        if (failure != null) {
            throw failure;
        }
        BooleanSupplier stop = () -> closing.getAsBoolean() || pausing.getAsBoolean();
        try {
            // Parallel streams use the pool that they are started in.
            return pool.submit(() -> trainHere(stop)).get();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Error error) {
                failure = new IllegalStateException(error);
                throw error;
            }
            failure = e.getCause() instanceof RuntimeException cause ? cause : new IllegalStateException(e.getCause());
            throw failure;
        } catch (InterruptedException e) {
            // Nobody interrupts the training thread. The pool would go on with the round.
            failure = new IllegalStateException(e);
            throw failure;
        }
    }

    private Optional<PlayerRecord> trainHere(BooleanSupplier stop) {
        if (!untested.isEmpty()) {
            return testPlayer(stop);
        }
        Optional<PpoTraining.Round> round = training.playRound(() -> {
            if (stop.getAsBoolean()) {
                return true;
            }
            decisions++;
            return false;
        });
        if (round.isEmpty()) {
            return Optional.empty();
        }
        folder.addRound(round.get());
        if (isPlayerDue(training.round())) {
            keepPlayer();
        }
        decisions = 0;
        finishedRounds = training.round();
        if (training.atSavePoint()) {
            save(() -> folder.save(training.round(), training.toJson()));
        }
        return untested.isEmpty() ? Optional.empty() : testPlayer(stop);
    }

    private void keepPlayer() {
        untested.put(training.round(), training.policy());
        folder.addSnapshot(training.round(), training.policy());
    }

    private interface Save {
        void run() throws IOException;
    }

    private void save(Save save) {
        try {
            save.run();
            lastSaveFailure = null;
        } catch (IOException e) {
            lastSaveFailure = e;
        }
        savedRounds = folder.savedRound();
    }

    /** Lets the earliest player without a score play its test games. After a stop, they start again next time. */
    private Optional<PlayerRecord> testPlayer(BooleanSupplier stop) {
        int round = untested.firstKey();
        Policy policy = untested.get(round);
        AtomicInteger finished = new AtomicInteger();
        testGames = new TestGames(round, finished);
        try {
            // Adds up whole numbers, so their order does not matter.
            long points = IntStream.range(0, settings().testGames()).parallel().mapToLong(game -> {
                RoundRecord player = new RoundRecord(round, policy, 0, 0);
                int score = new TrainingGame(Seeds.test(game), settings(), player.newPlayer(settings()), maxSteps)
                        .play(stop).score();
                finished.incrementAndGet();
                return score;
            }).sum();
            int before = records.isEmpty() ? 0 : records.getLast().round();
            RoundRecord record = new RoundRecord(round, policy, (double) points / settings().testGames(),
                    folder.pointsPerMinute(before, round));
            untested.remove(round);
            records.add(record);
            save(() -> folder.addRecord(record));
            return Optional.of(record);
        } catch (CancellationException e) {
            return Optional.empty();
        } finally {
            testGames = null;
        }
    }

    /** Between saves, the part grows from one to the next. */
    @Override
    public Progress progress() {
        int all = settings().learning().stepsPerRound();
        int done = Math.min(decisions, all);
        int between = settings().roundsBetweenSaves();
        double part = (finishedRounds % between + (double) done / all) / between;
        TestGames test = testGames;
        return test == null ? new Progress(part, done, all, OptionalInt.empty())
                : new Progress(part, test.finished.get(), settings().testGames(), OptionalInt.of(test.round));
    }

    @Override
    public int unsaved() {
        return finishedRounds - savedRounds;
    }

    @Override
    public int threads() {
        return pool.getParallelism();
    }

    @Override
    public void setThreads(int threads) {
        checkThreads(threads);
        pool.setParallelism(threads);
    }

    @Override
    public Optional<IOException> lastSaveFailure() {
        return Optional.ofNullable(lastSaveFailure);
    }

    @Override
    public void close() throws IOException {
        pool.shutdown();
        folder.close();
    }
}
