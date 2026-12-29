package lu.unreal.asteroids.training;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

/**
 * An open run, whatever its method is. A {@link TrainingService} trains it in the background, one generation or round
 * after the other.
 *
 * <p>Only one thread at a time may train or close it. The other methods are safe from any thread.
 */
public sealed interface Run extends AutoCloseable permits TrainingRun, PpoRun {
    TrainingSettings settings();

    /** The folder with the files of this run. */
    Path folder();

    /** What was wrong with the files when the run was opened, in sentences for the user. Usually empty. */
    List<String> warnings();

    /**
     * The players so far in the order of their numbers, as a list that never changes. If files were damaged, some can
     * be missing, so a position in the list need not be the number of a player.
     */
    List<? extends PlayerRecord> history();

    /** The number of the generation or round that comes next or is running. */
    int next();

    /**
     * Trains one generation or round. If saving fails, the training can go on, see {@link #lastSaveFailure()}.
     *
     * @param closing whether to give up, because the run will be closed; asked often and from several threads
     * @param pausing whether to stop as soon as possible without losing anything; asked in the same way. The next call
     *        then goes on from there
     * @return the player that was kept, if there is one
     * @throws java.util.concurrent.CancellationException if it had to give up
     */
    Optional<PlayerRecord> train(BooleanSupplier closing, BooleanSupplier pausing);

    /** What the run is doing. */
    Progress progress();

    /** How many finished generations or rounds are lost if the run is closed now, not counting failed saves. */
    int unsaved();

    /** How many threads play games at the same time. */
    int threads();

    /**
     * Changes how many threads play games, also while the run trains. That does not change the results. Threads that
     * are no longer wanted finish their work first.
     */
    void setThreads(int threads);

    /** Why the last save failed, or nothing if it did not. */
    Optional<IOException> lastSaveFailure();

    /**
     * Lets others open the run, after another attempt to save what could not be saved before.
     *
     * @throws IOException if saving failed again; the run is closed anyway
     */
    @Override
    void close() throws IOException;

    /** The number of threads that leaves one core free for the display. */
    static int defaultThreads() {
        return Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
    }

    /**
     * Opens a saved run.
     *
     * @param threads how many threads play games at the same time
     * @throws RunLockedException if it is already open
     * @throws RunVersionException if another version of the game made it, and this one can't read it
     * @throws IOException if it can't be read, or is too damaged to continue
     */
    static Run open(Path folder, int threads) throws IOException {
        return switch (method(folder)) {
            case NEAT -> TrainingRun.open(folder, threads);
            case PPO -> PpoRun.open(folder, threads);
        };
    }

    /**
     * Says how a saved run trains.
     *
     * @throws RunVersionException if this version of the game doesn't know the method
     */
    static Method method(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            throw new NoSuchFileException(folder.toString(), null, "there is no such run");
        }
        Path file = folder.resolve(RunFiles.SETTINGS);
        byte[] content = RunFiles.readSettingsFile(file, new FileOperations());
        JsonObject json;
        try {
            json = RunFiles.parse(content);
        } catch (RuntimeException e) {
            throw new IOException(file + " is damaged: " + e.getMessage(), e);
        }
        return RunFiles.method(json, file);
    }

    /**
     * Lists the runs in a folder, the most recently saved first. Everything that is not a run is left out, and open
     * runs are included.
     */
    static List<RunSummary> list(Path root) throws IOException {
        List<Path> folders;
        try (Stream<Path> children = Files.list(root)) {
            folders = children.filter(Files::isDirectory).toList();
        } catch (NoSuchFileException e) {
            return List.of();
        }
        List<RunSummary> runs = new ArrayList<>();
        for (Path folder : folders) {
            if (Files.exists(folder.resolve(RunFiles.SETTINGS))) {
                try {
                    runs.add(switch (method(folder)) {
                        case NEAT -> RunFolder.summary(folder);
                        case PPO -> PpoFolder.summary(folder);
                    });
                } catch (IOException e) {
                    System.getLogger(Run.class.getName()).log(System.Logger.Level.WARNING,
                            "A run was left out of the list: " + folder, e);
                }
            }
        }
        runs.sort(Comparator.comparing(RunSummary::lastSaved).reversed().thenComparing(RunSummary::folder));
        return List.copyOf(runs);
    }
}
