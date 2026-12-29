package lu.unreal.asteroids.ppo;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import lu.unreal.omnius.ppo.LearningReport;
import lu.unreal.omnius.ppo.Policy;

/**
 * The files of a training:
 * <ul>
 * <li>{@code run.json}: the {@link PpoSetup}
 * <li>{@code trainer.json}: everything needed to go on from the last save point
 * <li>{@code log.csv}: a line for every round
 * <li>{@code snapshots}: what the policy was like after some rounds
 * </ul>
 * After a crash, the log and the snapshots can be ahead of the saved training. Going on writes the same ones again.
 */
final class PpoFolder {
    private static final int MOST_TRIES = 20;
    private static final String LOG_HEADER = "round,decisions,games,averagePoints,averageSeconds,shipsLost,"
            + "pointsPerMinute,hitRate,entropy,approximateKl,clipShare,explainedVariance,valueLoss,"
            + "policyGradientNorm,valueGradientNorm";

    private final Path folder;

    PpoFolder(Path folder) {
        this.folder = folder;
    }

    boolean exists() {
        return Files.exists(file("run.json"));
    }

    void create(PpoSetup setup) throws IOException {
        Files.createDirectories(file("snapshots"));
        replace(file("log.csv"), LOG_HEADER + "\n");
        // Last, because the run exists from then on.
        replace(file("run.json"), setup.toJson());
    }

    /** Keeps other programs from training in this folder until the channel is closed. */
    FileChannel lock() throws IOException {
        FileChannel channel = FileChannel.open(file("run.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock lock = null;
        try {
            lock = channel.tryLock();
        } catch (OverlappingFileLockException e) {
            // Another training of this program has it.
        }
        if (lock == null) {
            channel.close();
            throw new IOException("Another program is training in " + folder);
        }
        return channel;
    }

    PpoSetup setup() throws IOException {
        return PpoSetup.fromJson(Files.readString(file("run.json")));
    }

    void saveTraining(String json) throws IOException {
        replace(file("trainer.json"), json);
    }

    String savedTraining() throws IOException {
        return Files.readString(file("trainer.json"));
    }

    void saveSnapshot(int round, Policy policy) throws IOException {
        replace(snapshot(round), policy.toJson());
    }

    Policy policy(int round) throws IOException {
        return Policy.fromJson(Files.readString(snapshot(round)));
    }

    /** After how many rounds there are snapshots, in ascending order. */
    List<Integer> snapshots() throws IOException {
        try (Stream<Path> files = Files.list(file("snapshots"))) {
            return files.map(path -> path.getFileName().toString())
                    .filter(name -> name.matches("round-\\d{7}\\.json"))
                    .map(name -> Integer.valueOf(name.substring(6, 13))).sorted().toList();
        }
    }

    private Path snapshot(int round) {
        return file("snapshots").resolve(String.format(Locale.ROOT, "round-%07d.json", round));
    }

    /** Whether a snapshot is due after this many rounds: every time at first, later after a tenth more, at most 250. */
    static boolean isSnapshotDue(int round) {
        int due = 0;
        while (due < round) {
            due += Math.clamp(due / 10, 1, 250);
        }
        return due == round;
    }

    void log(PpoTraining.Round round) throws IOException {
        LearningReport report = round.report();
        SideBySideGames.Tally games = round.games();
        String line = String.format(Locale.ROOT, "%d,%d,%d,%.1f,%.1f,%d,%.1f,%.4f,%.4f,%.5f,%.4f,%.4f,%.4f,%.4f,%.4f\n",
                report.round() + 1, report.totalSteps(), games.finished,
                (double) games.finishedPoints / games.finished, games.finishedSteps / 60.0 / games.finished,
                games.shipsLost, games.points * 3600.0 / games.steps, (double) games.shotsHit / games.shotsFired,
                report.entropy(), report.approximateKl(), report.clipShare(), report.explainedVariance(),
                report.valueLoss(), report.policyGradientNorm(), report.valueGradientNorm());
        retry(() -> Files.writeString(file("log.csv"), line, StandardOpenOption.APPEND));
    }

    /** Forgets the rounds after the last save point. They will be played again. */
    void shortenLog(int rounds) throws IOException {
        List<String> lines = Files.readAllLines(file("log.csv"));
        if (lines.size() > rounds + 1) {
            replace(file("log.csv"), String.join("\n", lines.subList(0, rounds + 1))
                    + "\n");
        }
    }

    /**
     * The average points of the games that finished in some rounds before a snapshot, or {@code NaN} if there were none.
     *
     * @param rounds how many rounds to look back
     */
    double averagePoints(int round, int rounds) throws IOException {
        double points = 0;
        int games = 0;
        List<String> lines = Files.readAllLines(file("log.csv"));
        for (int i = Math.max(1, round - rounds + 1); i <= round && i < lines.size(); i++) {
            String[] values = lines.get(i).split(",");
            int finished = Integer.parseInt(values[2]);
            if (finished > 0) {
                points += Double.parseDouble(values[3]) * finished;
                games += finished;
            }
        }
        return points / games;
    }

    private Path file(String name) {
        return folder.resolve(name);
    }

    /** Never leaves a file that is written only halfway. */
    private static void replace(Path file, String text) throws IOException {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        retry(() -> {
            Files.writeString(temporary, text);
            return Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
        });
    }

    private interface Write {
        Path run() throws IOException;
    }

    /** Tries again if another program, such as one that makes copies, holds the file for a moment. */
    private static void retry(Write write) throws IOException {
        for (int tries = 1; ; tries++) {
            try {
                write.run();
                return;
            } catch (FileSystemException e) {
                if (tries == MOST_TRIES) {
                    throw e;
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }
}
