package lu.unreal.asteroids.training;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.channels.SeekableByteChannel;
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
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.training.Trainer;

/**
 * The files of one training run. While it is open, no other window or program can open it.
 *
 * <ul>
 * <li>{@code run.json}: the settings, written once, with the {@link Origin} if there is one
 * <li>{@code history.jsonl}: one line for each generation with its best player
 * <li>{@code history.jsonl.old}: a damaged history, copied before the damaged part was cut off
 * <li>{@code trainer.json}: the state of the Omnius trainer after the last generation, with the number of generations
 *     and the {@link StartLevels} of the next one. Training could not go on without these, while the history may be
 *     lost.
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

    /**
     * Raise it whenever the files change in a way that this or an earlier version would misread. Only runs with this
     * format can be opened.
     */
    private static final int FORMAT = 10;
    /** The oldest format whose players can be read, that of version 1.13. */
    private static final int OLDEST_WITH_PLAYERS = 6;
    private static final String NEWER = " was written by a newer version of the game";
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
    /** The trainer that was found when the run was opened, or {@code null}. */
    private final Trainer openedTrainer;
    private final StartLevels openedStartLevels;
    private final List<String> warnings;
    private volatile int nextGeneration;

    /** The length of the part of the history file that is known to be good. The next save continues there. */
    private long historyLength;
    /** The content of a damaged history file, until it is copied. */
    private byte[] oldHistory;
    /** Whether {@code trainer.json} is good. If not, it must not replace the backup. */
    private boolean trainerIsGood;
    private int savedRecords;
    /** What {@code trainer.json} should contain, until it is saved. */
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
        openedStartLevels = contents.startLevels;
        trainerIsGood = contents.trainerIsGood;
        nextGeneration = contents.nextGeneration;
        oldHistory = contents.oldHistory;
        warnings = List.copyOf(contents.warnings);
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
        return new RunSummary(folder, name, generationsToContinue(folder, files), lastSaved[0]);
    }

    /** Returns after how many generations {@link #open} would go on, without reading everything if all is well. */
    private static int generationsToContinue(Path folder, FileOperations files) throws IOException {
        byte[] history = readIfThere(folder.resolve(HISTORY), files);
        int lines = 0;
        for (byte b : history == null ? new byte[0] : history) {
            lines += b == '\n' ? 1 : 0;
        }
        if (lines == 0 && !Files.exists(folder.resolve(TRAINER)) && !Files.exists(folder.resolve(BACKUP))
                || lines == quickGeneration(folder.resolve(TRAINER))) {
            return lines;
        }
        try {
            return readContents(folder, readSettings(folder, files), files).nextGeneration;
        } catch (IOException e) {
            return lines; // It can't be continued. Opening it says why.
        }
    }

    /**
     * Reads only the beginning of the state of a trainer, which can have many megabytes.
     *
     * @return the number of finished generations, or -1 if the file is missing, incomplete or can't be read now
     */
    private static int quickGeneration(Path trainer) {
        try (SeekableByteChannel channel = Files.newByteChannel(trainer)) {
            ByteBuffer last = ByteBuffer.allocate(1);
            channel.position(Math.max(0, channel.size() - 1));
            if (channel.read(last) != 1 || last.get(0) != '}') {
                return -1;
            }
            channel.position(0);
            JsonReader json = new JsonReader(new InputStreamReader(Channels.newInputStream(channel),
                    StandardCharsets.UTF_8));
            json.beginObject();
            while (json.hasNext()) {
                if (json.nextName().equals("generation")) {
                    return json.nextInt();
                }
                json.skipValue();
            }
        } catch (IOException | RuntimeException e) {
            // Whoever needs the number reads the files completely.
        }
        return -1;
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
            json.addProperty("gameMinutes", settings.gameMinutes());
            json.addProperty("mode", settings.mode().name());
            json.addProperty("risingStartLevels", settings.risingStartLevels());
            json.addProperty("rulesVersion", settings.rulesVersion());
            json.addProperty("created", settings.created().toString());
            JsonObject evolution = new JsonObject();
            evolution.addProperty("inputs", settings.evolution().inputs().name());
            evolution.addProperty("startingConnections", settings.evolution().startingConnections());
            evolution.addProperty("addNode", settings.evolution().addNode());
            evolution.addProperty("addConnection", settings.evolution().addConnection());
            evolution.addProperty("weightNudge", settings.evolution().weightNudge());
            evolution.addProperty("hitRatePower", settings.evolution().hitRateReward().power());
            evolution.addProperty("extraMisses", settings.evolution().hitRateReward().extraMisses());
            evolution.addProperty("playersWithExtraGames",
                    settings.evolution().selection().playersWithExtraGames());
            evolution.addProperty("sameGames", settings.evolution().selection().sameGames());
            evolution.addProperty("survivorsPerSpecies", settings.evolution().selection().survivorsPerSpecies());
            json.add("evolution", evolution);
            settings.origin().ifPresent(origin -> {
                JsonObject from = new JsonObject();
                from.addProperty("run", origin.run());
                from.addProperty("generation", origin.generation());
                from.addProperty("inputs", origin.inputs().name());
                from.add("player", JsonParser.parseString(origin.player().toJson()));
                json.add("origin", from);
            });
            json.add("rules", JsonParser.parseString(settings.rules().toJson()));
            byte[] content = (json + "\n").getBytes(StandardCharsets.UTF_8);
            Path temporary = folder.resolve(SETTINGS + TEMPORARY);
            retry(files, () -> files.write(temporary, content));
            retry(files, () -> files.replace(temporary, folder.resolve(SETTINGS)));
            return new RunFolder(folder, files, lock, settings, Contents.EMPTY);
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
     * Opens a run. If files are damaged, it opens with everything that can still be used, see {@link #warnings()}.
     * Opening itself changes nothing.
     *
     * @throws RunLockedException if the run is already open
     * @throws RunVersionException if another version of the game made it, and this one can't read it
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

    /**
     * Reads the best players of a run, and nothing else. So this also works while a run is open, and for runs of older
     * versions of the game since 1.13, which {@link #open} refuses. It changes nothing.
     *
     * @throws RunVersionException if a newer version of the game made the run
     * @throws IOException if there are no players, or they can't be read; the message says what is wrong
     */
    public static SavedPlayers players(Path folder) throws IOException {
        FileOperations files = new FileOperations();
        Path file = folder.resolve(SETTINGS);
        byte[] content = readSettingsFile(file, files);
        History history = History.read(readIfThere(folder.resolve(HISTORY), files));
        try {
            JsonObject json = parse(content);
            int format = wholeNumber(json, "format");
            if (format > FORMAT) {
                throw new RunVersionException(file + NEWER + ": format " + format, false, null);
            }
            if (!(json.get("evolution") instanceof JsonObject evolution)) {
                throw new IllegalArgumentException("it doesn't say what the players sense");
            }
            if (history.records.isEmpty()) {
                throw new IOException(folder + " has no players that can be read: " + (history.lines == 0
                        ? "no generation is finished" : HISTORY + ", " + history.problem()));
            }
            if (!(json.get("name") instanceof JsonPrimitive name)) {
                throw new IllegalArgumentException(SETTINGS + " doesn't say the name of the run");
            }
            boolean complete = history.damage == null && history.isComplete(history.records.getLast().generation() + 1);
            return new SavedPlayers(name.getAsString(), readInputs(evolution, file), history.records,
                    complete ? Optional.empty() : Optional.of("Some players of this run can't be read, maybe also the best"
                            + " one. " + HISTORY + " is damaged: " + history.problem()));
        } catch (RuntimeException e) {
            throw new IOException("The players in " + folder + " can't be used: " + e.getMessage(), e);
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
            format = wholeNumber(json, "format");
            if (format == FORMAT) {
                return new RunSettings(json.get("name").getAsString(), Long.parseLong(json.get("seed").getAsString()),
                        json.get("population").getAsInt(), json.get("gamesPerPlayer").getAsInt(),
                        wholeNumber(json, "gameMinutes"), readMode(json), trueOrFalse(json, "risingStartLevels"),
                        json.get("rulesVersion").getAsInt(), readRules(json.getAsJsonObject("rules"), file),
                        readEvolution(json, file), Instant.parse(json.get("created").getAsString()),
                        json.has("origin") ? Optional.of(readOrigin(json.getAsJsonObject("origin"), file))
                                : Optional.empty());
            }
        } catch (RuntimeException e) {
            throw new IOException(file + " is damaged: " + e.getMessage(), e);
        }
        throw new RunVersionException(file + (format > FORMAT ? NEWER
                : " was written by an older version of the game, and this one can't read it") + ": format " + format,
                format >= OLDEST_WITH_PLAYERS && format < FORMAT, null);
    }

    private static GameMode readMode(JsonObject run) {
        JsonElement name = run.get("mode");
        for (GameMode mode : GameMode.values()) {
            if (new JsonPrimitive(mode.name()).equals(name)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("mode must be one of " + List.of(GameMode.values()) + ": "
                + (name == null ? "it is missing" : name));
    }

    private static boolean trueOrFalse(JsonObject json, String name) {
        JsonElement value = json.get(name);
        if (value instanceof JsonPrimitive primitive && primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        throw new IllegalArgumentException(name + " must be true or false: "
                + (value == null ? "it is missing" : value));
    }

    private static Evolution readEvolution(JsonObject run, Path file) throws RunVersionException {
        if (!(run.get("evolution") instanceof JsonObject evolution)) {
            throw new IllegalArgumentException("evolution is missing or no object");
        }
        return new Evolution(readInputs(evolution, file), wholeNumber(evolution, "startingConnections"),
                number(evolution, "addNode").doubleValue(), number(evolution, "addConnection").doubleValue(),
                number(evolution, "weightNudge").doubleValue(),
                new HitRateReward(number(evolution, "hitRatePower").doubleValue(),
                        wholeNumber(evolution, "extraMisses")),
                new Selection(wholeNumber(evolution, "playersWithExtraGames"), trueOrFalse(evolution, "sameGames"),
                        wholeNumber(evolution, "survivorsPerSpecies")));
    }

    private static Origin readOrigin(JsonObject origin, Path file) throws RunVersionException {
        return new Origin(origin.get("run").getAsString(), wholeNumber(origin, "generation"),
                readInputs(origin, file), Genome.fromJson(origin.get("player").toString()));
    }

    private static InputSet readInputs(JsonObject json, Path file) throws RunVersionException {
        JsonElement name = json.get("inputs");
        for (InputSet set : InputSet.values()) {
            if (new JsonPrimitive(set.name()).equals(name)) {
                return set;
            }
        }
        if (name instanceof JsonPrimitive primitive && primitive.isString()) {
            throw new RunVersionException("This version of the game doesn't know the inputs " + name + " in " + file
                    + ". Use a version that does", false, null);
        }
        throw new IllegalArgumentException("inputs must be one of " + List.of(InputSet.values()) + ": "
                + (name == null ? "it is missing" : name));
    }

    /** Reads a number without rounding it or cutting anything off. */
    private static int wholeNumber(JsonObject json, String name) {
        BigDecimal number = number(json, name);
        try {
            return number.intValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(name + " must be a whole number in the usual range: " + number, e);
        }
    }

    private static BigDecimal number(JsonObject json, String name) {
        JsonElement value = json.get(name);
        if (value instanceof JsonPrimitive primitive && primitive.isNumber()) {
            try {
                return new BigDecimal(primitive.getAsString());
            } catch (NumberFormatException e) {
                // Such as NaN. Same message as for anything else that is no number.
            }
        }
        throw new IllegalArgumentException(name + " must be a number: " + (value == null ? "it is missing" : value));
    }

    private static Rules readRules(JsonObject rules, Path file) throws IOException {
        if (rules == null) {
            throw new RunVersionException(file + " has no rules. It was written by another version of the game", true,
                    null);
        }
        try {
            return Rules.fromJson(rules.toString());
        } catch (IllegalArgumentException e) {
            throw new RunVersionException("This version of the game can't read the rules in " + file + ". The run was "
                    + "started with another version of the game and can only be continued there: " + e.getMessage(), true, e);
        }
    }

    /**
     * What the files of a run say.
     *
     * @param nextGeneration the number of finished generations according to the trainer
     * @param historyLength how much of the history file is kept by the next save
     * @param oldHistory the whole history file, if the next save cuts off something that can't be made again
     * @param trainer the trainer, or {@code null} at the start
     * @param startLevels those of the next generation
     * @param trainerIsGood whether it comes from {@code trainer.json} and not from the backup
     */
    private record Contents(List<GenerationRecord> records, int nextGeneration, long historyLength,
                            byte[] oldHistory, Trainer trainer, StartLevels startLevels,
                            boolean trainerIsGood, List<String> warnings) {
        static final Contents EMPTY =
                new Contents(List.of(), 0, 0, null, null, StartLevels.FIRST, false, List.of());
    }

    /** A trainer that was read without problems. */
    private record SavedTrainer(Trainer trainer, StartLevels startLevels, boolean current) {
        int generations() {
            return trainer.generation();
        }
    }

    private static Contents readContents(Path folder, RunSettings settings, FileOperations files)
            throws IOException {
        byte[] content = readIfThere(folder.resolve(HISTORY), files);
        History history = History.read(content);
        List<String> problems = new ArrayList<>();
        List<SavedTrainer> trainers = new ArrayList<>();
        boolean damaged = false;
        for (String name : List.of(TRAINER, BACKUP)) {
            if (!trainers.isEmpty() && history.isComplete(trainers.getFirst().generations())) {
                break; // Reading the backup as well would take as long again.
            }
            byte[] trainer = readIfThere(folder.resolve(name), files);
            if (trainer == null) {
                problems.add(name + " is missing");
                continue;
            }
            try {
                trainers.add(readTrainer(new String(trainer, StandardCharsets.UTF_8), settings,
                        name.equals(TRAINER)));
            } catch (RuntimeException e) {
                damaged = true;
                problems.add(name + " is damaged: " + e.getMessage());
            }
        }
        if (trainers.isEmpty()) {
            return startAgain(folder, content, history, damaged, problems);
        }
        // The backup is better if only the last record is lost, because training makes it again.
        SavedTrainer trainer = trainers.stream().filter(one -> history.isComplete(one.generations())).findFirst()
                .orElse(trainers.getFirst());
        List<String> warnings = new ArrayList<>();
        if (!trainer.current) {
            warnings.add("The last save is damaged, so training goes on from the one before, after "
                    + trainer.generations() + " generations. " + (problems.isEmpty() ? HISTORY + ": " + history.problem()
                            : String.join("; ", problems)));
        }
        List<GenerationRecord> records = history.before(trainer.generations());
        int lost = trainer.generations() - records.size();
        if (lost > 0) {
            warnings.add("The best players of " + lost + " generations are lost, because " + HISTORY + " is damaged: "
                    + history.problem() + ". Training goes on exactly as before.");
        }
        int length = history.lengthOf(records.size());
        boolean cutsDamagedLines = lost > 0 && content != null && content.length > length;
        return new Contents(records, trainer.generations(), length, cutsDamagedLines ? content : null, trainer.trainer,
                trainer.startLevels, trainer.current, warnings);
    }

    private static Contents startAgain(Path folder, byte[] content, History history, boolean damaged,
                                       List<String> problems) throws IOException {
        if (history.lines <= 1) {
            return Contents.EMPTY; // The very first save was not finished.
        }
        if (damaged) {
            throw new IOException("This run can't be continued, and nothing was changed. " + folder + ": "
                    + String.join("; ", problems) + ". The history has " + history.lines + " generations. To "
                    + "train them again from the start, move " + TRAINER + " and " + BACKUP + " away");
        }
        return new Contents(List.of(), 0, 0, content, null, StartLevels.FIRST, false,
                List.of("The state of the training was never saved, or was deleted. The run starts again from generation 0, with the same results. The " + history.lines
                + " generations of the old history will be kept in another file."));
    }

    private static SavedTrainer readTrainer(String content, RunSettings settings, boolean current) {
        JsonObject state = JsonParser.parseString(content).getAsJsonObject();
        Trainer trainer = Trainer.fromJson(state.getAsJsonObject("trainer").toString());
        if (trainer.neat().seed() != settings.seed() || trainer.genomes().size() != settings.population()
                || trainer.neat().settings().inputs() != settings.evolution().inputs().count()) {
            throw new IllegalArgumentException("it belongs to another run");
        }
        if (wholeNumber(state, "generation") != trainer.generation()) {
            throw new IllegalArgumentException("generation must be " + trainer.generation() + ", as in the trainer");
        }
        return new SavedTrainer(trainer, new StartLevels(wholeNumber(state, "highestStartLevel")), current);
    }

    /** The content of the file with the trainer. The number of generations is first, so that it can be found quickly. */
    private String trainerFile(String trainer, StartLevels startLevels) {
        return "{\"generation\":" + nextGeneration + ",\"highestStartLevel\":" + startLevels.highest()
                + ",\"trainer\":" + trainer + "}";
    }

    /**
     * The readable lines of the history file.
     *
     * @param records in the order of their generations; some can be missing
     * @param ends where the line of each record ends
     * @param lines the number of all lines, including unreadable ones
     * @param damage what is wrong with the first unreadable line, or {@code null}
     */
    private record History(List<GenerationRecord> records, List<Integer> ends, int lines, String damage) {
        static History read(byte[] content) {
            if (content == null) {
                return new History(List.of(), List.of(), 0, "the file is missing");
            }
            List<GenerationRecord> records = new ArrayList<>();
            List<Integer> ends = new ArrayList<>();
            String damage = null;
            int lines = 0;
            for (int start = 0; start < content.length; ) {
                int end = start;
                while (end < content.length && content[end] != '\n') {
                    end++;
                }
                lines++;
                try {
                    if (end == content.length) {
                        throw new IllegalArgumentException("it is incomplete");
                    }
                    GenerationRecord record = toRecord(new String(content, start, end - start, StandardCharsets.UTF_8));
                    if (!records.isEmpty() && record.generation() <= records.getLast().generation()) {
                        throw new IllegalArgumentException("generation " + record.generation()
                                + " comes after generation " + records.getLast().generation());
                    }
                    records.add(record);
                    ends.add(end + 1);
                } catch (RuntimeException e) {
                    if (damage == null) {
                        damage = "line " + lines + ": " + e.getMessage();
                    }
                }
                start = end + 1;
            }
            return new History(records, ends, lines, damage);
        }

        String problem() {
            return damage == null ? "lines are missing" : damage;
        }

        List<GenerationRecord> before(int generation) {
            return records.stream().filter(record -> record.generation() < generation).toList();
        }

        boolean isComplete(int generations) {
            return before(generations).size() == generations;
        }

        /** Returns where the line of the last of the given number of records ends. */
        int lengthOf(int count) {
            return count == 0 ? 0 : ends.get(count - 1);
        }
    }


    private static GenerationRecord toRecord(String line) {
        JsonObject json = JsonParser.parseString(line).getAsJsonObject();
        return new GenerationRecord(json.get("generation").getAsInt(), Genome.fromJson(json.get("best").toString()),
                json.get("bestFitness").getAsDouble(), json.get("averageFitness").getAsDouble(),
                json.get("testScore").getAsDouble(), json.get("species").getAsInt(), wholeNumber(json, "startLevel"),
                json.get("startLevelScore").getAsDouble());
    }

    private static String toLine(GenerationRecord record) {
        JsonObject json = new JsonObject();
        json.addProperty("generation", record.generation());
        json.addProperty("bestFitness", record.bestFitness());
        json.addProperty("averageFitness", record.averageFitness());
        json.addProperty("testScore", record.testScore());
        json.addProperty("species", record.species());
        json.addProperty("startLevel", record.startLevel());
        json.addProperty("startLevelScore", record.startLevelScore());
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

    /** What was wrong with the files when the run was opened, in sentences for the user. Usually empty. */
    public List<String> warnings() {
        return warnings;
    }

    /** The number of the next generation, which is also the number of finished ones. */
    public int nextGeneration() {
        return nextGeneration;
    }

    /**
     * All generations so far, also those that could not be saved yet. The list never changes. If the history file was
     * damaged, generations can be missing, so a position in the list need not be the number of a generation.
     */
    public List<GenerationRecord> history() {
        return List.copyOf(records);
    }

    /** The trainer as it was saved, for whoever trains the run, or nothing if no generation was finished. */
    Optional<Trainer> trainer() {
        return Optional.ofNullable(openedTrainer);
    }

    /** The start levels of the next generation when the run was opened. */
    StartLevels startLevels() {
        return openedStartLevels;
    }

    /**
     * Saves a generation, together with earlier ones that could not be saved.
     *
     * @param trainerJson the state of the trainer after this generation
     * @param startLevels those of the next generation
     * @throws IOException if that failed several times; the record is kept, and the next save writes it too
     */
    void save(GenerationRecord record, String trainerJson, StartLevels startLevels) throws IOException {
        if (closed) {
            throw new IllegalStateException("the run is closed: " + folder);
        }
        if (record.generation() != nextGeneration) {
            throw new IllegalArgumentException("expected generation " + nextGeneration + ": " + record.generation());
        }
        records.add(record);
        nextGeneration++;
        unsavedTrainer = trainerFile(trainerJson, startLevels);
        saveOpenChanges();
    }

    private void saveHistory() throws IOException {
        Path file = folder.resolve(HISTORY);
        if (oldHistory != null) {
            Path copy = folder.resolve(HISTORY + ".old");
            for (int number = 2; Files.exists(copy); number++) {
                copy = folder.resolve(HISTORY + ".old" + number);
            }
            Path target = copy;
            retry(files, () -> files.write(target, oldHistory));
            oldHistory = null;
        }
        int count = records.size();
        long[] length = new long[1];
        retry(files, () -> {
            if (files.size(file) < historyLength) {
                // Somebody deleted or emptied it while the run was open.
                byte[] everything = toLines(records.subList(0, count));
                Path temporary = folder.resolve(HISTORY + TEMPORARY);
                files.write(temporary, everything);
                files.replace(temporary, file);
                length[0] = everything.length;
            } else {
                byte[] lines = toLines(records.subList(savedRecords, count));
                // Also cuts off lines that were ignored, or written only in part.
                files.writeFrom(file, historyLength, lines);
                length[0] = historyLength + lines.length;
            }
        });
        historyLength = length[0];
        savedRecords = count;
    }

    private static byte[] toLines(List<GenerationRecord> records) {
        ByteArrayOutputStream lines = new ByteArrayOutputStream();
        for (GenerationRecord record : records) {
            lines.writeBytes(toLine(record).getBytes(StandardCharsets.UTF_8));
        }
        return lines.toByteArray();
    }

    /** Every step can fail and be repeated later, and the files can be opened after each of them. */
    private void saveOpenChanges() throws IOException {
        if (savedRecords < records.size()) {
            saveHistory();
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
