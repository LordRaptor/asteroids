package lu.unreal.asteroids.training;

import static lu.unreal.asteroids.training.RunFiles.BACKUP;
import static lu.unreal.asteroids.training.RunFiles.NEWER;
import static lu.unreal.asteroids.training.RunFiles.SETTINGS;
import static lu.unreal.asteroids.training.RunFiles.TRAINER;
import static lu.unreal.asteroids.training.RunFiles.closeAfter;
import static lu.unreal.asteroids.training.RunFiles.number;
import static lu.unreal.asteroids.training.RunFiles.readIfThere;
import static lu.unreal.asteroids.training.RunFiles.retry;
import static lu.unreal.asteroids.training.RunFiles.wholeNumber;
import static lu.unreal.asteroids.training.RunFiles.writeSafely;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.ppo.GameTotals;
import lu.unreal.asteroids.ppo.Penalties;
import lu.unreal.asteroids.ppo.PpoLearning;
import lu.unreal.asteroids.ppo.PpoTraining;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.omnius.ppo.LearningReport;
import lu.unreal.omnius.ppo.Policy;

/**
 * The files of one run with PPO. While it is open, no other window or program can open it.
 *
 * <ul>
 * <li>{@code run.json}: the settings, written once
 * <li>{@code trainer.json}: the state of the Omnius trainer at the last save point
 * <li>{@code trainer.json.bak}: the one before
 * <li>{@code snapshots}: the policy after some rounds, each in a file of its own
 * <li>{@code log.csv}: a line for every round, for people who want to know more
 * <li>{@code history.jsonl}: the test scores of the snapshots
 * <li>{@code run.lock}: locked while the run is open
 * </ul>
 *
 * <p>Nothing is written about rounds after the last save point, because they are played again, with the same results. A
 * save writes the trainer last, so after a crash the other files can be ahead of it, and what is ahead is ignored. Test
 * scores can be missing: whoever trains the run then plays the test games again.
 *
 * <p>Runs of the prototype have no name, no history and another format of {@code run.json}. They are used as they are.
 *
 * <p>Only one thread may use it.
 */
final class PpoFolder implements AutoCloseable {
    /**
     * Raise it whenever the files change in a way that this or an earlier version would misread. It is far above that
     * of {@link RunFolder}, so that versions that know nothing of PPO call these runs too new, and not damaged.
     */
    private static final int FORMAT = 103;
    /** Has no penalty for closeness. Runs without it are still written like this. */
    private static final int FORMAT_WITHOUT_CLOSENESS = 102;
    /** Has no penalties. Runs without them are still written like this, so that nothing changes for them. */
    private static final int FORMAT_WITHOUT_PENALTIES = 101;
    private static final int PROTOTYPE_FORMAT = 1;

    private static final String LOG = "log.csv";
    private static final String HISTORY = "history.jsonl";
    private static final String SNAPSHOTS = "snapshots";
    private static final String LOG_HEADER = "round,decisions,games,averagePoints,averageSeconds,shipsLost,"
            + "pointsPerMinute,hitRate,entropy,approximateKl,clipShare,explainedVariance,valueLoss,"
            + "policyGradientNorm,valueGradientNorm";

    private final Path folder;
    private final FileOperations files;
    private final FileChannel lock;
    private final PpoRunSettings settings;
    private final List<String> warnings = new ArrayList<>();
    private final List<RoundRecord> records = new ArrayList<>();
    /** The snapshots without a test score, by their round. */
    private final TreeMap<Integer, Policy> untested = new TreeMap<>();
    private final List<LogLine> log = new ArrayList<>();
    private String openedTrainer;
    private int savedRound;
    /** How much of each file is known to be good. The next save continues there. */
    private long logLength;
    private long historyLength;
    /** Whether {@code trainer.json} is good. If not, it must not replace the backup. */
    private boolean trainerIsGood;

    // What is not saved yet
    private final TreeMap<Integer, Policy> newSnapshots = new TreeMap<>();
    private int savedLogLines;
    private int savedRecords;
    private String unsavedTrainer;
    private int unsavedRound;
    private boolean closed;

    private record LogLine(int round, double pointsPerMinute, String text) {
        static LogLine parse(String text) {
            String[] values = text.split(",");
            if (values.length != LOG_HEADER.split(",").length) {
                throw new IllegalArgumentException("it is incomplete");
            }
            return new LogLine(Integer.parseInt(values[0]), Double.parseDouble(values[6]), text);
        }
    }

    private PpoFolder(Path folder, FileOperations files, FileChannel lock, PpoRunSettings settings) {
        this.folder = folder;
        this.files = files;
        this.lock = lock;
        this.settings = settings;
    }

    /** Creates a run in a new folder, whose name is made from the name of the run. */
    static PpoFolder create(Path root, PpoRunSettings settings, FileOperations files) throws IOException {
        Files.createDirectories(root);
        Path folder = RunFiles.createFolder(root, RunFiles.folderName(settings.name()));
        FileChannel lock = RunFiles.lock(folder, files);
        try {
            Files.createDirectory(folder.resolve(SNAPSHOTS));
            writeSafely(folder.resolve(SETTINGS), (toJson(settings) + "\n").getBytes(StandardCharsets.UTF_8), files);
            return new PpoFolder(folder, files, lock, settings);
        } catch (Throwable e) {
            closeAfter(e, lock);
            throw e;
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
    static PpoFolder open(Path folder, FileOperations files) throws IOException {
        FileChannel lock = RunFiles.lock(folder, files);
        try {
            PpoFolder opened = new PpoFolder(folder, files, lock, readSettings(folder, files));
            opened.readTrainer();
            opened.readLog();
            opened.readPlayers();
            return opened;
        } catch (Throwable e) {
            closeAfter(e, lock);
            throw e;
        }
    }

    /** Describes a run in a list, without opening it. */
    static RunSummary summary(Path folder) throws IOException {
        FileOperations files = new FileOperations();
        Path file = folder.resolve(SETTINGS);
        String name;
        Instant created;
        try {
            JsonObject json = RunFiles.parse(RunFiles.readSettingsFile(file, files));
            name = name(json, folder);
            created = created(json, file);
        } catch (RuntimeException e) {
            throw new IOException(file + " is damaged: " + e.getMessage(), e);
        }
        int round = RunFiles.quickNumber(folder.resolve(TRAINER), "round");
        if (round < 0) {
            round = Math.max(0, RunFiles.quickNumber(folder.resolve(BACKUP), "round"));
        }
        return new RunSummary(folder, name, Method.PPO, round, RunFiles.lastSaved(folder, created, files));
    }

    // Settings

    /** Whether the settings are those of the prototype, which said nothing about its method. */
    static boolean isFromPrototype(JsonObject json) {
        return json.has("stepsPerDecision") && json.has("roundsBetweenSaves") && !json.has("name");
    }

    private static String name(JsonObject json, Path folder) {
        return isFromPrototype(json) ? folder.toAbsolutePath().getFileName().toString()
                : json.get("name").getAsString();
    }

    private static Instant created(JsonObject json, Path file) throws IOException {
        return isFromPrototype(json) ? Files.getLastModifiedTime(file).toInstant()
                : Instant.parse(json.get("created").getAsString());
    }

    private static JsonObject toJson(PpoRunSettings settings) {
        JsonObject json = new JsonObject();
        boolean penalised = !settings.penalties().equals(Penalties.NONE);
        boolean closenessCosts = settings.penalties().closeness() > 0;
        json.addProperty("format", closenessCosts ? FORMAT
                : penalised ? FORMAT_WITHOUT_CLOSENESS : FORMAT_WITHOUT_PENALTIES);
        json.addProperty("method", Method.PPO.name());
        json.addProperty("name", settings.name());
        json.addProperty("seed", Long.toString(settings.seed())); // Many JSON tools round large numbers.
        json.addProperty("inputs", settings.inputs().name());
        json.addProperty("mode", settings.mode().name());
        json.addProperty("gameMinutes", settings.gameMinutes());
        json.addProperty("stepsPerDecision", settings.stepsPerDecision());
        json.addProperty("roundsBetweenSaves", settings.roundsBetweenSaves());
        PpoLearning learning = settings.learning();
        JsonObject learns = new JsonObject();
        learns.addProperty("worlds", learning.worlds());
        learns.addProperty("stepsPerRound", learning.stepsPerRound());
        JsonArray layers = new JsonArray();
        learning.layers().forEach(layers::add);
        learns.add("layers", layers);
        learns.addProperty("learningRate", learning.learningRate());
        learns.addProperty("plannedRounds", learning.plannedRounds());
        learns.addProperty("discount", learning.discount());
        learns.addProperty("advantageDecay", learning.advantageDecay());
        learns.addProperty("entropyBonus", learning.entropyBonus());
        learns.addProperty("epochs", learning.epochs());
        learns.addProperty("minibatches", learning.minibatches());
        json.add("learning", learns);
        if (penalised) {
            JsonObject penalties = new JsonObject();
            penalties.addProperty("shipLost", settings.penalties().shipLost());
            penalties.addProperty("turnChange", settings.penalties().turnChange());
            if (closenessCosts) {
                penalties.addProperty("closeness", settings.penalties().closeness());
                penalties.addProperty("closenessDistance", settings.penalties().closenessDistance());
            }
            penalties.addProperty("afterRound", settings.penalties().afterRound());
            json.add("penalties", penalties);
        }
        json.addProperty("rulesVersion", settings.rulesVersion());
        json.addProperty("created", settings.created().toString());
        json.add("rules", JsonParser.parseString(settings.rules().toJson()));
        return json;
    }

    private static PpoRunSettings readSettings(Path folder, FileOperations files) throws IOException {
        Path file = folder.resolve(SETTINGS);
        byte[] content = RunFiles.readSettingsFile(file, files);
        int format;
        try {
            JsonObject json = RunFiles.parse(content);
            if (RunFiles.method(json, file) != Method.PPO) {
                throw new IOException(file + " belongs to a run that was not trained with PPO");
            }
            format = wholeNumber(json, "format");
            if (isFromPrototype(json) && format == PROTOTYPE_FORMAT) {
                return readPrototype(json, folder, files);
            }
            if (format >= FORMAT_WITHOUT_PENALTIES && format <= FORMAT) {
                return new PpoRunSettings(name(json, folder), Long.parseLong(json.get("seed").getAsString()),
                        RunFiles.readInputs(json, file), RunFiles.readMode(json), wholeNumber(json, "gameMinutes"),
                        wholeNumber(json, "stepsPerDecision"), wholeNumber(json, "roundsBetweenSaves"),
                        readLearning(json.getAsJsonObject("learning")),
                        format == FORMAT_WITHOUT_PENALTIES ? Penalties.NONE
                                : readPenalties(json.getAsJsonObject("penalties"), format),
                        wholeNumber(json, "rulesVersion"), RunFiles.readRules(json.getAsJsonObject("rules"), file),
                        created(json, file));
            }
        } catch (RuntimeException e) {
            throw new IOException(file + " is damaged: " + e.getMessage(), e);
        }
        throw new RunVersionException(file + (format > FORMAT ? NEWER
                : " was written by an older version of the game, and this one can't read it") + ": format " + format,
                false, null);
    }

    private static Penalties readPenalties(JsonObject json, int format) {
        // The trainings that compared the first penalties don't have it, because theirs always counted.
        boolean closenessCosts = format > FORMAT_WITHOUT_CLOSENESS;
        int afterRound = closenessCosts || json.has("afterRound") ? wholeNumber(json, "afterRound") : 0;
        return new Penalties(wholeNumber(json, "shipLost"), wholeNumber(json, "turnChange"),
                closenessCosts ? wholeNumber(json, "closeness") : 0,
                closenessCosts ? wholeNumber(json, "closenessDistance") : 0, afterRound);
    }

    private static PpoLearning readLearning(JsonObject json) {
        List<Integer> layers = new ArrayList<>();
        for (JsonElement size : json.getAsJsonArray("layers")) {
            layers.add(size.getAsBigDecimal().intValueExact());
        }
        return new PpoLearning(wholeNumber(json, "worlds"), wholeNumber(json, "stepsPerRound"), layers,
                number(json, "learningRate").doubleValue(), wholeNumber(json, "plannedRounds"),
                number(json, "discount").doubleValue(), number(json, "advantageDecay").doubleValue(),
                number(json, "entropyBonus").doubleValue(), wholeNumber(json, "epochs"),
                wholeNumber(json, "minibatches"));
    }

    /** The prototype always had games with levels and the basic inputs, and only its trainer knew how it learns. */
    private static PpoRunSettings readPrototype(JsonObject json, Path folder, FileOperations files)
            throws IOException {
        Path file = folder.resolve(SETTINGS);
        int seconds = wholeNumber(json, "gameSeconds");
        if (seconds % 60 != 0) {
            throw new RunVersionException("Games of " + seconds + " seconds, as in " + file
                    + ", were only possible in the prototype", false, null);
        }
        PpoLearning learning = readPrototypeLearning(folder, files);
        return new PpoRunSettings(name(json, folder), Long.parseLong(json.get("seed").getAsString()), InputSet.BASIC,
                GameMode.LEVELS, seconds / 60, wholeNumber(json, "stepsPerDecision"),
                wholeNumber(json, "roundsBetweenSaves"), learning, Penalties.NONE,
                wholeNumber(json, "rulesVersion"), RunFiles.readRules(json.getAsJsonObject("rules"), file),
                created(json, file));
    }

    private static PpoLearning readPrototypeLearning(Path folder, FileOperations files) throws IOException {
        List<String> problems = new ArrayList<>();
        for (String name : List.of(TRAINER, BACKUP)) {
            byte[] content = readIfThere(folder.resolve(name), files);
            if (content == null) {
                problems.add(name + " is missing");
                continue;
            }
            try {
                return PpoTraining.learning(new String(content, StandardCharsets.UTF_8));
            } catch (RuntimeException e) {
                problems.add(name + " is damaged: " + e.getMessage()); // The usual warning follows in readTrainer.
            }
        }
        throw new IOException("This run can't be continued, and nothing was changed. " + folder + ": "
                + String.join("; ", problems) + ". Without these files, nobody knows how it learned");
    }

    // Opening

    private void readTrainer() throws IOException {
        List<String> problems = new ArrayList<>();
        boolean damaged = false;
        for (String name : List.of(TRAINER, BACKUP)) {
            byte[] content = readIfThere(folder.resolve(name), files);
            if (content == null) {
                problems.add(name + " is missing");
                continue;
            }
            try {
                String json = new String(content, StandardCharsets.UTF_8);
                PpoTraining training = PpoTraining.resume(settings.setup(settings.maxSteps()), json);
                if (!training.learning().equals(settings.learning())) {
                    throw new IllegalArgumentException("it belongs to another run");
                }
                openedTrainer = json;
                savedRound = training.round();
                trainerIsGood = name.equals(TRAINER);
                if (!trainerIsGood) {
                    warnings.add("The last save is damaged, so training goes on from the one before, after "
                            + savedRound + " rounds. " + String.join("; ", problems));
                }
                return;
            } catch (RuntimeException e) {
                damaged = true;
                problems.add(name + " is damaged: " + e.getMessage());
            }
        }
        if (damaged) {
            throw new IOException("This run can't be continued, and nothing was changed. " + folder + ": "
                    + String.join("; ", problems) + ". To train it again from the start, move " + TRAINER + " and "
                    + BACKUP + " away");
        }
        byte[] rounds = readIfThere(folder.resolve(LOG), files);
        if (rounds != null) {
            warnings.add("The state of the training was never saved, or was deleted. The run starts again from the first"
                    + " round, with the same results.");
        }
    }

    private void readLog() throws IOException {
        byte[] content = readIfThere(folder.resolve(LOG), files);
        int end = lineEnd(content, 0);
        if (end < 0 || !text(content, 0, end).equals(LOG_HEADER)) {
            if (savedRound > 0) {
                warnings.add(LOG + " is missing or damaged. Only the points of earlier training games are lost.");
            }
            return;
        }
        logLength = end + 1;
        for (int start = end + 1; (end = lineEnd(content, start)) >= 0; start = end + 1) {
            LogLine line;
            try {
                line = LogLine.parse(text(content, start, end));
            } catch (RuntimeException e) {
                break;
            }
            if (line.round > savedRound || !log.isEmpty() && line.round <= log.getLast().round) {
                break;
            }
            log.add(line);
            logLength = end + 1;
        }
        savedLogLines = log.size();
        if (savedRound > 0 && (log.isEmpty() || log.getLast().round < savedRound)) {
            warnings.add(LOG + " is damaged after round " + (log.isEmpty() ? 0 : log.getLast().round)
                    + ". Only the points of later training games are lost.");
        }
    }

    /** Returns where a line ends, or -1 if there is no complete one. */
    private static int lineEnd(byte[] content, int start) {
        for (int i = start; content != null && i < content.length; i++) {
            if (content[i] == '\n') {
                return i;
            }
        }
        return -1;
    }

    private static String text(byte[] content, int start, int end) {
        return new String(content, start, end - start, StandardCharsets.UTF_8);
    }

    private void readPlayers() throws IOException {
        TreeMap<Integer, Policy> snapshots = readSnapshots();
        // Only the lines before the first snapshot without a score count, so that the file stays in order.
        byte[] content = readIfThere(folder.resolve(HISTORY), files);
        Map<Integer, RoundRecord> tested = new HashMap<>();
        Map<Integer, Integer> ends = new HashMap<>();
        int last = -1;
        int end;
        for (int start = 0; (end = lineEnd(content, start)) >= 0; start = end + 1) {
            try {
                JsonObject json = JsonParser.parseString(text(content, start, end)).getAsJsonObject();
                int round = wholeNumber(json, "round");
                if (round <= last || round > savedRound
                        || wholeNumber(json, "testGames") != settings.testGames()) {
                    break;
                }
                last = round;
                Policy policy = snapshots.get(round);
                if (policy != null) {
                    double training = json.has("pointsPerMinute") ? number(json, "pointsPerMinute").doubleValue()
                            : Double.NaN;
                    tested.put(round, new RoundRecord(round, policy, number(json, "testScore").doubleValue(),
                            training));
                    ends.put(round, end + 1);
                }
            } catch (RuntimeException e) {
                break; // The test games are played again.
            }
        }
        for (Map.Entry<Integer, Policy> snapshot : snapshots.entrySet()) {
            RoundRecord record = untested.isEmpty() ? tested.get(snapshot.getKey()) : null;
            if (record == null) {
                untested.put(snapshot.getKey(), snapshot.getValue());
            } else {
                records.add(record);
                historyLength = ends.get(record.round());
            }
        }
        savedRecords = records.size();
    }

    private TreeMap<Integer, Policy> readSnapshots() throws IOException {
        TreeMap<Integer, Policy> snapshots = new TreeMap<>();
        List<String> lost = new ArrayList<>();
        List<Path> found;
        try (Stream<Path> children = Files.list(folder.resolve(SNAPSHOTS))) {
            found = children.toList();
        } catch (NoSuchFileException e) {
            found = List.of();
        }
        for (Path file : found) {
            String name = file.getFileName().toString();
            if (!name.matches("round-\\d{7}\\.json") || Integer.parseInt(name.substring(6, 13)) > savedRound) {
                continue;
            }
            byte[] content = readIfThere(file, files);
            try {
                Policy policy = Policy.fromJson(new String(content, StandardCharsets.UTF_8));
                int round = Integer.parseInt(name.substring(6, 13));
                new RoundRecord(round, policy, 0, 0).newPlayer(settings); // Fails if it can't play here.
                snapshots.put(round, policy);
            } catch (RuntimeException e) {
                lost.add(name);
            }
        }
        if (savedRound > 0 && (snapshots.isEmpty() || !lost.isEmpty())) {
            warnings.add((lost.isEmpty() ? "All earlier players are lost, because their files are missing in " + SNAPSHOTS
                    : "Some earlier players are lost, because their files are damaged: "
                    + String.join(", ", lost.stream().sorted().toList())) + ". Training goes on exactly as before.");
        }
        return snapshots;
    }

    Path folder() {
        return folder;
    }

    PpoRunSettings settings() {
        return settings;
    }

    List<String> warnings() {
        return List.copyOf(warnings);
    }

    /** The players with a test score, in the order of their rounds. */
    List<RoundRecord> records() {
        return List.copyOf(records);
    }

    /** The players that were found without a test score, by their round. */
    TreeMap<Integer, Policy> untested() {
        return new TreeMap<>(untested);
    }

    /** The state of the training when the run was opened, or {@code null} if it was never saved. */
    String openedTrainer() {
        return openedTrainer;
    }

    /** The number of rounds that are safe. */
    int savedRound() {
        return savedRound;
    }

    // Saving

    /** Remembers a round for the next save. */
    void addRound(PpoTraining.Round round) {
        LearningReport report = round.report();
        GameTotals games = round.games();
        // Read again at once, so that rounded numbers are the same whether or not the run was closed since.
        log.add(LogLine.parse(String.format(Locale.ROOT,
                "%d,%d,%d,%.1f,%.1f,%d,%.1f,%.4f,%.4f,%.5f,%.4f,%.4f,%.4f,%.4f,%.4f",
                report.round() + 1, report.totalSteps(), games.finished(),
                (double) games.finishedPoints() / games.finished(), games.finishedSteps() / 60.0 / games.finished(),
                games.shipsLost(), games.points() * 3600.0 / games.steps(),
                (double) games.shotsHit() / games.shotsFired(), report.entropy(), report.approximateKl(),
                report.clipShare(), report.explainedVariance(), report.valueLoss(), report.policyGradientNorm(),
                report.valueGradientNorm())));
    }

    /**
     * The points per minute of play in some rounds, or NaN if the log doesn't have them. All rounds are equally long.
     *
     * @param after the last round that does not count
     * @param last the last one that does
     */
    double pointsPerMinute(int after, int last) {
        double sum = 0;
        int rounds = 0;
        for (int i = log.size() - 1; i >= 0 && log.get(i).round > after; i--) {
            if (log.get(i).round <= last) {
                sum += log.get(i).pointsPerMinute;
                rounds++;
            }
        }
        return sum / rounds;
    }

    /** Remembers a snapshot for the next save. */
    void addSnapshot(int round, Policy policy) {
        newSnapshots.put(round, policy);
    }

    /**
     * Saves the test score of a snapshot, or remembers it for the next save if its round is not saved yet.
     *
     * @throws IOException if that failed several times; the next save tries again
     */
    void addRecord(RoundRecord record) throws IOException {
        records.add(record);
        saveOpenChanges();
    }

    /**
     * Saves everything up to a save point.
     *
     * @param trainer the state of the training after this round
     * @throws IOException if that failed several times; the next save tries again
     */
    void save(int round, String trainer) throws IOException {
        unsavedTrainer = trainer;
        unsavedRound = round;
        saveOpenChanges();
    }

    /** Every step can fail and be repeated later, and the files can be opened after each of them. */
    private void saveOpenChanges() throws IOException {
        if (closed) {
            throw new IllegalStateException("the run is closed: " + folder);
        }
        int round = unsavedTrainer == null ? savedRound : unsavedRound;
        while (!newSnapshots.isEmpty() && newSnapshots.firstKey() <= round) {
            Map.Entry<Integer, Policy> snapshot = newSnapshots.firstEntry();
            Files.createDirectories(folder.resolve(SNAPSHOTS));
            writeSafely(folder.resolve(SNAPSHOTS)
                            .resolve(String.format(Locale.ROOT, "round-%07d.json", snapshot.getKey())),
                    snapshot.getValue().toJson().getBytes(StandardCharsets.UTF_8), files);
            newSnapshots.remove(snapshot.getKey());
        }
        if (unsavedTrainer != null) {
            saveLog(round);
            RunFiles.replaceTrainer(folder, unsavedTrainer.getBytes(StandardCharsets.UTF_8), trainerIsGood,
                    () -> trainerIsGood = false, files);
            trainerIsGood = true;
            savedRound = round;
            unsavedTrainer = null;
        }
        saveHistory();
    }

    private void saveLog(int round) throws IOException {
        int until = savedLogLines;
        while (until < log.size() && log.get(until).round <= round) {
            until++;
        }
        List<String> all = log.subList(0, until).stream().map(LogLine::text).toList();
        logLength = append(LOG, LOG_HEADER + "\n", all, savedLogLines, logLength);
        savedLogLines = until;
    }

    private void saveHistory() throws IOException {
        int until = savedRecords;
        while (until < records.size() && records.get(until).round() <= savedRound) {
            until++;
        }
        if (until > savedRecords) {
            List<String> all = records.subList(0, until).stream().map(this::toLine).toList();
            historyLength = append(HISTORY, "", all, savedRecords, historyLength);
            savedRecords = until;
        }
    }

    private String toLine(RoundRecord record) {
        JsonObject json = new JsonObject();
        json.addProperty("round", record.round());
        json.addProperty("testScore", record.testScore());
        json.addProperty("testGames", settings.testGames());
        if (!Double.isNaN(record.pointsPerMinute())) {
            json.addProperty("pointsPerMinute", record.pointsPerMinute());
        }
        return json.toString();
    }

    /**
     * Writes the lines that a file doesn't have yet, and cuts off what was ignored or written only in part.
     *
     * @param all the lines that the file has then
     * @param saved how many of them it has already
     * @param length how much of the file is good
     * @return how much of it is good now
     */
    private long append(String name, String header, List<String> all, int saved, long length) throws IOException {
        Path file = folder.resolve(name);
        long[] result = new long[1];
        retry(files, () -> {
            // Somebody can have deleted or emptied it while the run was open.
            boolean anew = length == 0 || files.size(file) < length;
            StringBuilder text = new StringBuilder(anew ? header : "");
            all.subList(anew ? 0 : saved, all.size()).forEach(line -> text.append(line).append('\n'));
            byte[] content = text.toString().getBytes(StandardCharsets.UTF_8);
            files.writeFrom(file, anew ? 0 : length, content);
            result[0] = (anew ? 0 : length) + content.length;
        });
        return result[0];
    }

    /**
     * Saves what could not be saved before, and lets others open the run.
     *
     * @throws IOException if saving failed again; the run is closed anyway, and the lost rounds are played again when it
     *         continues
     */
    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        try (lock) {
            saveOpenChanges();
        } finally {
            closed = true;
        }
    }
}
