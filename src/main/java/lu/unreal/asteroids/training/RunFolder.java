package lu.unreal.asteroids.training;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.training.Trainer;

/**
 * The files of one training run. While it is open, no other window or program can open it.
 *
 * <ul>
 * <li>{@code run.json}: the settings, written once
 * <li>{@code history.jsonl}: one line for each generation with its best player
 * <li>{@code trainer.json}: the state of the Omnius trainer after the last generation
 * <li>{@code trainer.json.bak}: the one before
 * <li>{@code run.lock}: locked while the run is open
 * </ul>
 *
 * <p>A save writes the history first, so the history is never behind the trainer. After a crash it can be ahead; those
 * generations are then trained again, with the same results.
 *
 * <p>Another program can lock a file for a moment, so everything is tried several times.
 *
 * <p>Only one thread may use a run folder, except for {@link #settings()} and {@link #history()}, which are safe from
 * any thread.
 */
public final class RunFolder implements AutoCloseable {
    private static final System.Logger LOG = System.getLogger(RunFolder.class.getName());

    private static final String SETTINGS = "run.json";
    private static final String HISTORY = "history.jsonl";
    private static final String TRAINER = "trainer.json";
    private static final String BACKUP = "trainer.json.bak";
    private static final String LOCK = "run.lock";
    private static final String TEMPORARY = ".tmp";

    private static final int FORMAT = 1;
    private static final int TRIES = 10;
    private static final long FIRST_WAIT = 50;
    private static final long LONGEST_WAIT = 1000;
    private static final int LONGEST_NAME = 60;
    private static final Pattern RESERVED = Pattern.compile("(?i)con|prn|aux|nul|com\\d|lpt\\d");

    private final Path folder;
    private final FileOperations files;
    private final FileChannel lock;
    private final RunSettings settings;
    private final CopyOnWriteArrayList<GenerationRecord> records;
    /** The trainer state that was found when the run was opened. */
    private final String openedTrainer;

    /** The length of the part of the history file that is known to be good. The next save continues there. */
    private long historyLength;
    /** Whether {@code trainer.json} is good. If not, it must not replace the backup. */
    private boolean trainerIsGood;
    private int savedRecords;
    /** The newest trainer state, until it is saved. */
    private String unsavedTrainer;
    private boolean closed;

    private RunFolder(Path folder, FileOperations files, FileChannel lock, RunSettings settings, Contents contents) {
        this.folder = folder;
        this.files = files;
        this.lock = lock;
        this.settings = settings;
        records = new CopyOnWriteArrayList<>(contents.records);
        savedRecords = records.size();
        historyLength = contents.historyLength;
        openedTrainer = contents.trainer;
        trainerIsGood = contents.trainerIsGood;
    }

    /** The folder that holds the runs, unless the user chooses another one. */
    public static Path defaultRoot() {
        return Path.of(System.getProperty("user.home"), ".asteroids", "runs");
    }

    /**
     * Lists the runs in a folder, the most recently saved first. Everything that is not a run is left out, and open
     * runs are included.
     */
    public static List<RunSummary> list(Path root) throws IOException {
        List<Path> folders;
        try (Stream<Path> children = Files.list(root)) {
            folders = children.filter(Files::isDirectory).toList();
        } catch (NoSuchFileException e) {
            return List.of();
        }
        FileOperations files = new FileOperations();
        List<RunSummary> runs = new ArrayList<>();
        for (Path folder : folders) {
            if (Files.exists(folder.resolve(SETTINGS))) {
                try {
                    runs.add(summary(folder, files));
                } catch (IOException e) {
                    LOG.log(System.Logger.Level.WARNING, "A run was left out of the list: " + folder, e);
                }
            }
        }
        runs.sort(Comparator.comparing(RunSummary::lastSaved).reversed().thenComparing(RunSummary::folder));
        return List.copyOf(runs);
    }

    private static RunSummary summary(Path folder, FileOperations files) throws IOException {
        // Without the rules, so that a run whose rules can no longer be read is still in the list.
        Path file = folder.resolve(SETTINGS);
        String name;
        Instant created;
        try {
            JsonObject json = parse(readSettingsFile(file, files));
            name = json.get("name").getAsString();
            created = Instant.parse(json.get("created").getAsString());
        } catch (RuntimeException e) {
            throw new IOException(file + " is damaged: " + e.getMessage(), e);
        }
        byte[] history = readIfThere(folder.resolve(HISTORY), files);
        int generations = 0;
        for (byte b : history == null ? new byte[0] : history) {
            generations += b == '\n' ? 1 : 0;
        }
        Instant[] lastSaved = {created};
        for (String trainer : List.of(BACKUP, TRAINER)) {
            retry(files, () -> {
                try {
                    lastSaved[0] = Files.getLastModifiedTime(folder.resolve(trainer)).toInstant();
                } catch (NoSuchFileException e) {
                    // Nothing was saved yet.
                }
            });
        }
        return new RunSummary(folder, name, generations, lastSaved[0]);
    }

    /** Creates a run in a new folder, whose name is made from the name of the run. */
    public static RunFolder create(Path root, RunSettings settings) throws IOException {
        return create(root, settings, new FileOperations());
    }

    static RunFolder create(Path root, RunSettings settings, FileOperations files) throws IOException {
        Files.createDirectories(root);
        Path folder = createFolder(root, folderName(settings.name()));
        FileChannel lock = lock(folder, files);
        try {
            JsonObject json = new JsonObject();
            json.addProperty("format", FORMAT);
            json.addProperty("name", settings.name());
            json.addProperty("seed", Long.toString(settings.seed())); // Many JSON tools round large numbers.
            json.addProperty("population", settings.population());
            json.addProperty("gamesPerPlayer", settings.gamesPerPlayer());
            json.addProperty("rulesVersion", settings.rulesVersion());
            json.addProperty("created", settings.created().toString());
            json.add("rules", JsonParser.parseString(settings.rules().toJson()));
            byte[] content = (json + "\n").getBytes(StandardCharsets.UTF_8);
            Path temporary = folder.resolve(SETTINGS + TEMPORARY);
            retry(files, () -> files.write(temporary, content));
            retry(files, () -> files.replace(temporary, folder.resolve(SETTINGS)));
            return new RunFolder(folder, files, lock, settings, new Contents(List.of(), 0, null, false));
        } catch (Throwable e) {
            closeAfter(e, lock);
            throw e;
        }
    }

    /** Makes a name that is allowed for a folder on Windows and Linux. */
    static String folderName(String name) {
        String safe = name.strip().codePoints().limit(LONGEST_NAME)
                .map(c -> Character.isLetterOrDigit(c) || c == ' ' || c == '-' ? c : '_')
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString().strip();
        return RESERVED.matcher(safe).matches() ? "_" + safe : safe;
    }

    private static Path createFolder(Path root, String name) throws IOException {
        for (int number = 1; ; number++) {
            try {
                return Files.createDirectory(root.resolve(number == 1 ? name : name + " " + number));
            } catch (FileAlreadyExistsException e) {
                // Try the next number.
            }
        }
    }

    /**
     * Opens a run. If the last save is damaged, the one before is used, and the next save repairs the files. Opening
     * itself changes nothing.
     *
     * @throws RunLockedException if the run is already open
     * @throws IOException if files can't be read, or are too damaged to continue; the message says what is wrong
     */
    public static RunFolder open(Path folder) throws IOException {
        return open(folder, new FileOperations());
    }

    static RunFolder open(Path folder, FileOperations files) throws IOException {
        if (!Files.isDirectory(folder)) {
            throw new NoSuchFileException(folder.toString(), null, "there is no such run");
        }
        FileChannel lock = lock(folder, files);
        try {
            RunSettings settings = readSettings(folder, files);
            return new RunFolder(folder, files, lock, settings, readContents(folder, settings, files));
        } catch (Throwable e) {
            closeAfter(e, lock);
            throw e;
        }
    }

    private static FileChannel lock(Path folder, FileOperations files) throws IOException {
        List<FileChannel> opened = new ArrayList<>();
        retry(files, () -> opened.add(
                FileChannel.open(folder.resolve(LOCK), StandardOpenOption.CREATE, StandardOpenOption.WRITE)));
        FileChannel channel = opened.getFirst();
        try {
            FileLock lock = channel.tryLock();
            if (lock != null) {
                return channel;
            }
        } catch (OverlappingFileLockException e) {
            // Open in this program.
        } catch (Throwable e) {
            closeAfter(e, channel);
            throw e;
        }
        channel.close();
        throw new RunLockedException(folder);
    }

    private static void closeAfter(Throwable failure, FileChannel channel) {
        try {
            channel.close();
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
    }

    private static byte[] readSettingsFile(Path file, FileOperations files) throws IOException {
        byte[] content = readIfThere(file, files);
        if (content == null) {
            throw new NoSuchFileException(file.toString(), null, "this folder is not a training run");
        }
        return content;
    }

    private static RunSettings readSettings(Path folder, FileOperations files) throws IOException {
        Path file = folder.resolve(SETTINGS);
        byte[] content = readSettingsFile(file, files);
        int format;
        try {
            JsonObject json = parse(content);
            format = json.get("format").getAsInt();
            if (format == FORMAT) {
                return new RunSettings(json.get("name").getAsString(), Long.parseLong(json.get("seed").getAsString()),
                        json.get("population").getAsInt(), json.get("gamesPerPlayer").getAsInt(),
                        json.get("rulesVersion").getAsInt(), readRules(json.getAsJsonObject("rules"), file),
                        Instant.parse(json.get("created").getAsString()));
            }
        } catch (RuntimeException e) {
            throw new IOException(file + " is damaged: " + e.getMessage(), e);
        }
        throw new IOException(file + " was written by a newer version of the game: format " + format);
    }

    private static Rules readRules(JsonObject rules, Path file) throws IOException {
        if (rules == null) {
            throw new IOException(file + " has no rules. It was written by another version of the game");
        }
        try {
            return Rules.fromJson(rules.toString());
        } catch (IllegalArgumentException e) {
            throw new IOException("This version of the game can't read the rules in " + file + ". The run was started "
                    + "with another version of the game and can only be continued there: " + e.getMessage(), e);
        }
    }

    /**
     * What the files of a run say.
     *
     * @param trainer the state of the trainer, or {@code null} at the start
     * @param trainerIsGood whether it comes from {@code trainer.json} and not from the backup
     */
    private record Contents(List<GenerationRecord> records, long historyLength, String trainer,
                            boolean trainerIsGood) {
    }

    private static Contents readContents(Path folder, RunSettings settings, FileOperations files)
            throws IOException {
        History history = History.read(readIfThere(folder.resolve(HISTORY), files));
        List<String> problems = new ArrayList<>();
        for (String name : List.of(TRAINER, BACKUP)) {
            Path file = folder.resolve(name);
            byte[] content = readIfThere(file, files);
            if (content == null) {
                problems.add(file + " is missing");
                continue;
            }
            String json = new String(content, StandardCharsets.UTF_8);
            int generations;
            try {
                generations = finishedGenerations(json, settings);
            } catch (RuntimeException e) {
                problems.add(file + " is damaged: " + e.getMessage());
                continue;
            }
            if (generations <= history.records.size()) {
                if (!problems.isEmpty()) {
                    LOG.log(System.Logger.Level.WARNING, "Using the backup, which has " + generations
                            + " generations: " + problems);
                }
                return new Contents(history.records.subList(0, generations), history.lengthOf(generations), json,
                        name.equals(TRAINER));
            }
            problems.add(folder.resolve(HISTORY) + ", " + history.problem);
        }
        if (history.lines <= 1) {
            // The very first save was not finished.
            return new Contents(List.of(), 0, null, false);
        }
        if (history.records.size() == history.lines) {
            problems.add("The history is complete, with " + history.lines + " generations. To train them again from"
                    + " the start, move " + HISTORY + ", " + TRAINER + " and " + BACKUP + " away");
        }
        throw new IOException("This run can't be continued, and nothing was changed. " + String.join("; ", problems));
    }

    /** Returns the number of generations in the state of a trainer, after checking all of it. */
    private static int finishedGenerations(String json, RunSettings settings) {
        Trainer trainer = Trainer.fromJson(json);
        if (trainer.neat().seed() != settings.seed() || trainer.genomes().size() != settings.population()) {
            throw new IllegalArgumentException("it belongs to another run");
        }
        return trainer.generation();
    }

    /**
     * The usable start of the history file.
     *
     * @param ends where the line of each record ends
     * @param lines the number of all lines, including unusable ones
     * @param problem why the records end where they do
     */
    private record History(List<GenerationRecord> records, List<Integer> ends, int lines, String problem) {
        static History read(byte[] content) {
            if (content == null) {
                return new History(List.of(), List.of(), 0, "the file is missing");
            }
            List<GenerationRecord> records = new ArrayList<>();
            List<Integer> ends = new ArrayList<>();
            String problem = null;
            int lines = 0;
            for (int start = 0; start < content.length; ) {
                int end = start;
                while (end < content.length && content[end] != '\n') {
                    end++;
                }
                lines++;
                if (problem == null && end == content.length) {
                    problem = "line " + lines + " is incomplete";
                } else if (problem == null) {
                    try {
                        GenerationRecord record =
                                toRecord(new String(content, start, end - start, StandardCharsets.UTF_8));
                        if (record.generation() == records.size()) {
                            records.add(record);
                            ends.add(end + 1);
                        } else {
                            problem = "line " + lines + " has generation " + record.generation() + " instead of "
                                    + records.size();
                        }
                    } catch (RuntimeException e) {
                        problem = "line " + lines + " is damaged: " + e.getMessage();
                    }
                }
                start = end + 1;
            }
            return new History(records, ends, lines,
                    problem == null ? "line " + (lines + 1) + " is missing" : problem);
        }

        long lengthOf(int generations) {
            return generations == 0 ? 0 : ends.get(generations - 1);
        }
    }

    private static GenerationRecord toRecord(String line) {
        JsonObject json = JsonParser.parseString(line).getAsJsonObject();
        return new GenerationRecord(json.get("generation").getAsInt(), Genome.fromJson(json.get("best").toString()),
                json.get("bestFitness").getAsDouble(), json.get("averageFitness").getAsDouble(),
                json.get("testScore").getAsDouble(), json.get("species").getAsInt());
    }

    private static String toLine(GenerationRecord record) {
        JsonObject json = new JsonObject();
        json.addProperty("generation", record.generation());
        json.addProperty("bestFitness", record.bestFitness());
        json.addProperty("averageFitness", record.averageFitness());
        json.addProperty("testScore", record.testScore());
        json.addProperty("species", record.species());
        json.add("best", JsonParser.parseString(record.best().toJson()));
        return json + "\n";
    }

    private static JsonObject parse(byte[] content) {
        return JsonParser.parseString(new String(content, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    /** The folder with the files. */
    public Path folder() {
        return folder;
    }

    public RunSettings settings() {
        return settings;
    }

    /** All generations so far, also those that could not be saved yet. The list never changes. */
    public List<GenerationRecord> history() {
        return List.copyOf(records);
    }

    /** The state of the trainer when the run was opened, or nothing if no generation was finished. */
    Optional<String> trainerJson() {
        return Optional.ofNullable(openedTrainer);
    }

    /**
     * Saves a generation, together with earlier ones that could not be saved.
     *
     * @param trainerJson the state of the trainer after this generation
     * @throws IOException if that failed several times; the record is kept, and the next save writes it too
     */
    void save(GenerationRecord record, String trainerJson) throws IOException {
        if (closed) {
            throw new IllegalStateException("the run is closed: " + folder);
        }
        if (record.generation() != records.size()) {
            throw new IllegalArgumentException("expected generation " + records.size() + ": " + record.generation());
        }
        records.add(record);
        unsavedTrainer = trainerJson;
        saveOpenChanges();
    }

    /** Every step can fail and be repeated later, and the files can be opened after each of them. */
    private void saveOpenChanges() throws IOException {
        if (savedRecords < records.size()) {
            int count = records.size();
            ByteArrayOutputStream lines = new ByteArrayOutputStream();
            for (GenerationRecord record : records.subList(savedRecords, count)) {
                lines.writeBytes(toLine(record).getBytes(StandardCharsets.UTF_8));
            }
            // Also cuts off lines that were ignored, or written only in part.
            retry(files, () -> files.writeFrom(folder.resolve(HISTORY), historyLength, lines.toByteArray()));
            historyLength += lines.size();
            savedRecords = count;
        }
        if (unsavedTrainer != null) {
            byte[] content = unsavedTrainer.getBytes(StandardCharsets.UTF_8);
            Path current = folder.resolve(TRAINER);
            Path temporary = folder.resolve(TRAINER + TEMPORARY);
            retry(files, () -> files.write(temporary, content));
            if (trainerIsGood) {
                retry(files, () -> {
                    try {
                        files.replace(current, folder.resolve(BACKUP));
                    } catch (NoSuchFileException e) {
                        // Somebody deleted it, so there is nothing to keep.
                    }
                });
                trainerIsGood = false;
            }
            retry(files, () -> files.replace(temporary, current));
            trainerIsGood = true;
            unsavedTrainer = null;
        }
    }

    /**
     * Saves what could not be saved before, and lets others open the run.
     *
     * @throws IOException if saving failed again; the run is closed anyway, and the lost generations are trained again
     *         when it continues
     */
    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        try (lock) {
            saveOpenChanges();
        }
    }

    private static byte[] readIfThere(Path file, FileOperations files) throws IOException {
        byte[][] content = new byte[1][];
        retry(files, () -> {
            try {
                content[0] = files.read(file);
            } catch (NoSuchFileException e) {
                content[0] = null;
            }
        });
        return content[0];
    }

    private interface Action {
        void run() throws IOException;
    }

    private static void retry(FileOperations files, Action action) throws IOException {
        long wait = FIRST_WAIT;
        for (int attempt = 1; ; attempt++) {
            try {
                action.run();
                return;
            } catch (IOException e) {
                if (attempt == TRIES) {
                    throw e;
                }
            }
            try {
                files.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while waiting for a locked file", e);
            }
            wait = Math.min(2 * wait, LONGEST_WAIT);
        }
    }
}
