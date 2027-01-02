package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.ppo.Penalties;
import lu.unreal.asteroids.ppo.PpoLearning;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PpoRunTest {
    /** Games are short, so that some end in every round. */
    private static final int MAX_STEPS = 240;
    private static final int BETWEEN_SAVES = 3;

    @TempDir
    private Path root;

    private static PpoRunSettings settings(String name) {
        return settings(name, InputSet.BASIC);
    }

    private static PpoRunSettings settings(String name, InputSet inputs) {
        return new PpoRunSettings(name, -7, inputs, GameMode.LEVELS, 2, 4, BETWEEN_SAVES,
                new PpoLearning(8, 16, List.of(8, 4), 1e-3, 10, 0.99, 0.9, 0.02, 2, 4), Penalties.NONE,
                World.RULES_VERSION, Worlds.RULES, Instant.EPOCH);
    }

    private PpoRun create(String name, int threads) throws IOException {
        return PpoRun.create(root, settings(name), threads, MAX_STEPS, new FileOperations());
    }

    private PpoRun open(String name, int threads) throws IOException {
        return PpoRun.open(root.resolve(name), threads, MAX_STEPS, new FileOperations());
    }

    /** Trains until so many rounds are finished. */
    private static List<PlayerRecord> train(PpoRun run, int rounds) {
        List<PlayerRecord> players = new ArrayList<>();
        while (run.next() <= rounds) {
            run.train(() -> false, () -> false).ifPresent(players::add);
        }
        return players;
    }

    /** The content of all files that say how the training went, except the settings. */
    private Map<String, String> files(String name) throws IOException {
        Map<String, String> files = new TreeMap<>();
        try (Stream<Path> found = Files.walk(root.resolve(name))) {
            for (Path file : found.filter(Files::isRegularFile).toList()) {
                String path = root.resolve(name).relativize(file).toString();
                if (!path.equals("run.lock") && !path.equals("run.json") && !path.endsWith(".bak")) {
                    files.put(path, Files.readString(file));
                }
            }
        }
        return files;
    }

    @Test
    void theResultDependsNeitherOnThreadsNorOnPausesNorOnClosing() throws IOException {
        try (PpoRun run = create("whole", 1)) {
            List<PlayerRecord> players = train(run, 7);
            assertEquals(IntStream.rangeClosed(0, 7).boxed().toList(),
                    players.stream().map(PlayerRecord::number).toList());
            assertEquals(players, run.history());
            assertEquals(1, run.unsaved());
        }
        try (PpoRun run = create("parts", 4)) {
            int[] asked = {0};
            // Stops again and again, within rounds and test games.
            while (run.next() <= 4) {
                run.train(() -> false, () -> asked[0]++ % 9 == 8 && asked[0] < 400);
            }
        }
        // As after a crash: a line and a player that are not part of the saved training.
        Files.writeString(root.resolve("parts/log.csv"), "4,lost\n", StandardOpenOption.APPEND);
        Files.writeString(root.resolve("parts/snapshots/round-0000004.json"), "lost");
        try (PpoRun run = open("parts", 2)) {
            assertEquals(4, run.next());
            assertEquals(List.of(), run.warnings());
            assertEquals(List.of(0, 1, 2, 3), run.history().stream().map(RoundRecord::round).toList());
            run.setThreads(1);
            train(run, 7);
        }
        assertEquals(files("whole"), files("parts"));
        assertEquals(7, Files.readAllLines(root.resolve("whole/log.csv")).size());
        assertEquals(7, Files.readAllLines(root.resolve("whole/history.jsonl")).size());
    }

    @Test
    void testScoresAreThoseOfTheTestGames() throws IOException {
        try (PpoRun run = create("run", 2)) {
            RoundRecord record = (RoundRecord) train(run, 2).getLast();
            double points = 0;
            for (int game = 0; game < 100; game++) {
                points += new TrainingGame(Seeds.test(game), run.settings(), record.newPlayer(run.settings()), MAX_STEPS)
                        .play(() -> false).score();
            }
            assertEquals(points / 100, record.testScore());
            assertEquals(100, run.settings().testGames());
        }
    }

    @Test
    void settingsSurvive() throws IOException {
        create("run", 1).close();
        assertEquals(Method.PPO, Run.method(root.resolve("run")));
        try (Run run = Run.open(root.resolve("run"), 1)) {
            assertEquals(settings("run"), run.settings());
            assertThrows(RunLockedException.class, () -> open("run", 1));
        }
        RunSummary summary = Run.list(root).getFirst();
        assertEquals(new RunSummary(root.resolve("run"), "run", Method.PPO, 0, Instant.EPOCH), summary);
    }

    @Test
    void theListShowsTheSavedRounds() throws IOException {
        try (PpoRun run = create("run", 1)) {
            train(run, 5);
            assertEquals(2, run.unsaved());
            assertEquals(3, Run.list(root).getFirst().finished());
        }
        assertEquals(3, Run.list(root).getFirst().finished());
    }

    @Test
    void missingTestScoresAreMadeUpForInOrder() throws IOException {
        List<RoundRecord> before;
        try (PpoRun run = create("run", 1)) {
            train(run, 6);
            before = run.history();
        }
        Path history = root.resolve("run/history.jsonl");
        List<String> lines = Files.readAllLines(history);
        Files.write(history, List.of(lines.get(0), lines.get(1), "damaged", lines.get(3)));
        try (PpoRun run = open("run", 2)) {
            assertEquals(2, run.history().size());
            for (int player = 2; player < 7; player++) {
                assertEquals(7, run.next());
                assertEquals(player, run.train(() -> false, () -> false).orElseThrow().number());
            }
            assertScores(before, run.history());
        }
        assertEquals(lines, Files.readAllLines(history));
    }

    private static void assertScores(List<RoundRecord> expected, List<RoundRecord> found) {
        assertEquals(expected.stream().map(r -> List.of(r.round(), r.testScore(), r.pointsPerMinute())).toList(),
                found.stream().map(r -> List.of(r.round(), r.testScore(), r.pointsPerMinute())).toList());
    }

    @Test
    void aDamagedSaveIsReplacedByTheOneBefore() throws IOException {
        Map<String, String> files;
        try (PpoRun run = create("run", 1)) {
            train(run, 6);
        }
        files = files("run");
        Path trainer = root.resolve("run/trainer.json");
        Files.writeString(trainer, files.get("trainer.json").substring(0, 500));
        assertEquals(3, Run.list(root).getFirst().finished());
        try (PpoRun run = open("run", 1)) {
            assertEquals(4, run.next());
            assertTrue(run.warnings().getFirst().contains("the one before, after 3 rounds"), run.warnings().toString());
            train(run, 6);
        }
        assertEquals(files, files("run"));
        Files.writeString(trainer, "x");
        Files.writeString(root.resolve("run/trainer.json.bak"), "x");
        IOException e = assertThrows(IOException.class, () -> open("run", 1));
        assertTrue(e.getMessage().contains("nothing was changed"), e.getMessage());
    }

    @Test
    void lostPlayersAndLogsDoNotStopTheTraining() throws IOException {
        try (PpoRun run = create("run", 1)) {
            train(run, 3);
        }
        String trainer = Files.readString(root.resolve("run/trainer.json"));
        Files.delete(root.resolve("run/log.csv"));
        Files.writeString(root.resolve("run/snapshots/round-0000002.json"), "{}");
        try (PpoRun run = open("run", 1)) {
            assertEquals(2, run.warnings().size(), run.warnings().toString());
            assertEquals(List.of(0, 1, 3), run.history().stream().map(RoundRecord::round).toList());
            train(run, 6);
        }
        try (PpoRun run = create("same", 1)) {
            train(run, 6);
        }
        assertNotEquals(trainer, files("run").get("trainer.json"));
        assertEquals(files("same").get("trainer.json"), files("run").get("trainer.json"));
    }

    @Test
    void savingCanFailAndIsTriedAgain() throws IOException {
        TestFiles files = new TestFiles();
        try (PpoRun run = PpoRun.create(root, settings("run"), 1, MAX_STEPS, files)) {
            files.unwritable = "trainer.json.tmp";
            train(run, 3);
            assertTrue(run.lastSaveFailure().isPresent());
            assertEquals(3, run.unsaved());
            train(run, 5);
            files.unwritable = null;
            train(run, 6);
            assertTrue(run.lastSaveFailure().isEmpty());
            assertEquals(0, run.unsaved());
        }
        create("same", 1).close();
        try (PpoRun run = open("same", 1)) {
            train(run, 6);
        }
        assertEquals(files("same"), files("run"));
    }

    @Test
    void everyInterruptedSaveCanBeOpened() throws IOException {
        Map<String, String> whole;
        try (PpoRun run = create("whole", 1)) {
            train(run, 6);
        }
        whole = files("whole");
        for (int steps = 0; steps < 12; steps++) {
            String name = "run" + steps;
            TestFiles files = new TestFiles();
            PpoRun run = PpoRun.create(root, settings(name), 1, MAX_STEPS, files);
            train(run, 3);
            files.successesBeforeFailures = steps;
            files.failures = Integer.MAX_VALUE;
            train(run, 6);
            assertThrows(IOException.class, run::close, name);
            try (PpoRun again = open(name, 1)) {
                assertTrue(List.of(4, 7).contains(again.next()), name);
                train(again, 6);
                while (again.history().size() < 7) {
                    again.train(() -> false, () -> false);
                }
            }
            assertEquals(whole, files(name), name);
        }
    }

    @Test
    void theTwoMethodsAreKeptApart() throws IOException {
        create("run", 1).close();
        Path folder = root.resolve("run");
        IOException opened = assertThrows(IOException.class, () -> RunFolder.open(folder));
        assertTrue(opened.getMessage().contains("PPO"), opened.getMessage());
        IOException players = assertThrows(IOException.class, () -> RunFolder.players(folder));
        assertTrue(players.getMessage().contains("PPO"), players.getMessage());
        Path settings = folder.resolve("run.json");
        Files.writeString(settings, Files.readString(settings).replace("\"PPO\"", "\"DREAMS\""));
        assertThrows(RunVersionException.class, () -> Run.open(folder, 1));
        assertEquals(List.of(), Run.list(root));
    }

    @Test
    void newerFormatsAreRefused() throws IOException {
        create("run", 1).close();
        Path settings = root.resolve("run/run.json");
        Files.writeString(settings, Files.readString(settings).replace("\"format\":101", "\"format\":104"));
        RunVersionException e = assertThrows(RunVersionException.class, () -> Run.open(root.resolve("run"), 1));
        assertTrue(e.getMessage().contains("newer version"), e.getMessage());
    }

    /** The prototype had no name, no history and fewer settings. */
    @Test
    void runsOfThePrototypeGoOn() throws IOException {
        List<RoundRecord> before;
        try (PpoRun run = create("run", 1)) {
            train(run, 6);
            before = run.history();
        }
        makePrototype();
        assertEquals("old one", Run.list(root).getFirst().name());
        assertEquals(6, Run.list(root).getFirst().finished());
        try (PpoRun run = open("old one", 2)) {
            assertEquals(settings("old one").learning(), run.settings().learning());
            assertEquals(2, run.settings().gameMinutes());
            assertEquals(List.of(), run.history());
            assertEquals(7, run.next());
            train(run, 7);
            assertScores(before, run.history().subList(0, 7));
        }
    }

    @Test
    void aDamagedSaveOfThePrototypeIsReplacedByTheOneBefore() throws IOException {
        try (PpoRun run = create("run", 1)) {
            train(run, 6);
        }
        makePrototype();
        Path trainer = root.resolve("old one/trainer.json");
        Files.writeString(trainer, Files.readString(trainer).substring(0, 500));
        try (PpoRun run = open("old one", 1)) {
            assertEquals(4, run.next());
            assertEquals(settings("old one").learning(), run.settings().learning());
            assertTrue(run.warnings().getFirst().contains("the one before, after 3 rounds"), run.warnings().toString());
        }
        Files.writeString(root.resolve("old one/trainer.json.bak"), "x");
        IOException e = assertThrows(IOException.class, () -> open("old one", 1));
        assertTrue(e.getMessage().contains("trainer.json is damaged"), e.getMessage());
        assertTrue(e.getMessage().contains("trainer.json.bak is damaged"), e.getMessage());
        assertFalse(e.getMessage().contains("run.json"), e.getMessage());
    }

    @Test
    void aTrainingWithHealthGoesOnAfterClosing() throws IOException {
        try (PpoRun run = PpoRun.create(root, settings("whole", InputSet.HEALTH), 1, MAX_STEPS, new FileOperations())) {
            train(run, 6);
        }
        try (PpoRun run = PpoRun.create(root, settings("parts", InputSet.HEALTH), 1, MAX_STEPS, new FileOperations())) {
            train(run, 3);
        }
        try (PpoRun run = open("parts", 2)) {
            assertEquals(InputSet.HEALTH, run.settings().inputs());
            train(run, 6);
        }
        assertEquals(files("whole"), files("parts"));
        assertEquals(101, runJson("parts").get("format").getAsInt(), "older versions name the unknown inputs");
    }

    @Test
    void penaltiesAreStoredAndOnlyChangeLearning() throws IOException {
        List<PlayerRecord> free;
        try (PpoRun run = create("run", 1)) {
            free = train(run, 6);
        }
        JsonObject json = JsonParser.parseString(Files.readString(root.resolve("run/run.json"))).getAsJsonObject();
        assertFalse(json.has("penalties"), "without penalties, the files are as before");
        assertEquals(101, json.get("format").getAsInt());

        PpoRunSettings costly = settings("costly").withPenalties(new Penalties(500, 20, 0));
        String unbroken;
        try (PpoRun run = PpoRun.create(root, costly, 1, MAX_STEPS, new FileOperations())) {
            train(run, 6);
            unbroken = Files.readString(root.resolve("costly/trainer.json"));
        }
        assertNotEquals(Files.readString(root.resolve("run/trainer.json")), unbroken);
        try (PpoRun run = open("costly", 1)) {
            assertEquals(costly.penalties(), run.settings().penalties());
            assertEquals(free.getFirst().testScore(), run.history().getFirst().testScore());
            assertEquals(free.get(1).trainingAverage(), run.history().get(1).trainingAverage(),
                    "the first round plays the same and shows plain points");
        }
        PpoRunSettings again = costly.withName("again");
        try (PpoRun run = PpoRun.create(root, again, 2, MAX_STEPS, new FileOperations())) {
            train(run, 3);
        }
        try (PpoRun run = open("again", 2)) {
            train(run, 6);
        }
        assertEquals(unbroken, Files.readString(root.resolve("again/trainer.json")));
    }

    @Test
    void penaltiesThatBeginLaterAreStored() throws IOException {
        PpoRunSettings later = settings("later").withPenalties(new Penalties(500, 20, 4));
        try (PpoRun run = PpoRun.create(root, later, 1, MAX_STEPS, new FileOperations())) {
            train(run, 6);
        }
        PpoRunSettings again = later.withName("again");
        try (PpoRun run = PpoRun.create(root, again, 1, MAX_STEPS, new FileOperations())) {
            train(run, 3);
        }
        try (PpoRun run = open("again", 1)) {
            assertEquals(again.penalties(), run.settings().penalties());
            train(run, 6);
        }
        assertEquals(Files.readString(root.resolve("later/trainer.json")),
                Files.readString(root.resolve("again/trainer.json")));

        // The first comparison was trained before they could begin later.
        Path file = root.resolve("again/run.json");
        JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        json.getAsJsonObject("penalties").remove("afterRound");
        Files.writeString(file, json.toString());
        try (PpoRun run = open("again", 1)) {
            assertEquals(new Penalties(500, 20, 0), run.settings().penalties());
        }
    }

    private JsonObject runJson(String name) throws IOException {
        return JsonParser.parseString(Files.readString(root.resolve(name + "/run.json"))).getAsJsonObject();
    }

    @Test
    void thePenaltyForClosenessIsStored() throws IOException {
        PpoRunSettings close = settings("close").withPenalties(new Penalties(0, 0, 500, 150, 2));
        try (PpoRun run = PpoRun.create(root, close, 1, MAX_STEPS, new FileOperations())) {
            train(run, 6);
        }
        assertEquals(103, runJson("close").get("format").getAsInt(), "older versions must refuse it");
        try (PpoRun run = create("free", 1)) {
            train(run, 6);
        }
        assertNotEquals(Files.readString(root.resolve("free/trainer.json")),
                Files.readString(root.resolve("close/trainer.json")));

        PpoRunSettings again = close.withName("again");
        try (PpoRun run = PpoRun.create(root, again, 3, MAX_STEPS, new FileOperations())) {
            train(run, 3);
        }
        try (PpoRun run = open("again", 2)) {
            assertEquals(again.penalties(), run.settings().penalties());
            train(run, 6);
        }
        assertEquals(files("close"), files("again"));

        // Only the first comparison, in an older format, was trained without this value.
        JsonObject json = runJson("again");
        json.getAsJsonObject("penalties").remove("afterRound");
        Files.writeString(root.resolve("again/run.json"), json.toString());
        assertTrue(assertThrows(IOException.class, () -> open("again", 1)).getMessage().contains("damaged"));
    }

    @Test
    void withoutThePenaltyForClosenessFilesAreAsBefore() throws IOException {
        PpoRunSettings costly = settings("costly").withPenalties(new Penalties(500, 20, 4));
        PpoRun.create(root, costly, 1, MAX_STEPS, new FileOperations()).close();
        JsonObject json = runJson("costly");
        assertEquals(102, json.get("format").getAsInt());
        assertEquals("{\"shipLost\":500,\"turnChange\":20,\"afterRound\":4}", json.get("penalties").toString());
    }

    /** Turns the run into one of the prototype, in the folder "old one". */
    private void makePrototype() throws IOException {
        Path folder = root.resolve("run");
        JsonObject old = new JsonObject();
        old.addProperty("format", 1);
        old.addProperty("seed", "-7");
        old.addProperty("stepsPerDecision", 4);
        old.addProperty("gameSeconds", 120);
        old.addProperty("roundsBetweenSaves", BETWEEN_SAVES);
        old.addProperty("rulesVersion", World.RULES_VERSION);
        old.add("rules", JsonParser.parseString(Worlds.RULES.toJson()));
        Files.writeString(folder.resolve("run.json"), old.toString());
        Files.delete(folder.resolve("history.jsonl"));
        Files.move(folder, root.resolve("old one"), StandardCopyOption.ATOMIC_MOVE);
    }

    @Test
    void progressTellsWhatHappens() throws IOException {
        try (PpoRun run = create("run", 1)) {
            boolean[] tested = {false};
            run.train(() -> false, () -> {
                tested[0] |= run.progress().tested().isPresent() && run.progress().all() == 100;
                return false;
            });
            assertTrue(tested[0]);
            assertEquals(1, run.next(), "the untrained network is tested first");
            int[] asked = {0};
            assertEquals(Optional.empty(), run.train(() -> false, () -> asked[0]++ == 8));
            assertEquals(new Progress(0.5 / BETWEEN_SAVES, 8, 16, OptionalInt.empty()), run.progress());
            train(run, 1);
            assertEquals(1.0 / BETWEEN_SAVES, run.progress().part(), 1e-12);
        }
    }

    /** Games of an attempt that was paused can still go on when the next one begins. */
    @Test
    void onlyTestGamesOfThisAttemptCount() throws IOException {
        AtomicReference<Thread> slow = new AtomicReference<>();
        CountDownLatch oldGameRuns = new CountDownLatch(1);
        CountDownLatch oldGameGoesOn = new CountDownLatch(1);
        CountDownLatch oldGamesEnded = new CountDownLatch(1);
        try (PpoRun run = create("run", 2)) {
            assertEquals(Optional.empty(), run.train(() -> false, () -> {
                if (waitsForTestGames()) {
                    await(oldGameRuns);
                    return true;
                }
                if (!slow.compareAndSet(null, Thread.currentThread()) && slow.get() != Thread.currentThread()) {
                    return true;
                }
                oldGameRuns.countDown();
                await(oldGameGoesOn);
                return false;
            }));
            int[] done = {-1};
            assertTrue(run.train(() -> false, () -> {
                if (waitsForTestGames()) {
                    oldGameGoesOn.countDown();
                    await(oldGamesEnded);
                } else if (oldGamesEnded.getCount() > 0) {
                    // The slow thread is done with old games, and no new one has ended yet.
                    done[0] = run.progress().done();
                    oldGamesEnded.countDown();
                }
                return false;
            }).isPresent());
            assertEquals(0, done[0]);
        } finally {
            oldGameGoesOn.countDown();
        }
    }

    /** Whether this is the thread that waits for all test games, and not one that only helps. */
    private static boolean waitsForTestGames() {
        return StackWalker.getInstance().walk(frames -> frames.anyMatch(f -> f.getMethodName().equals("testPlayer")));
    }

    private static void await(CountDownLatch latch) {
        try {
            assertTrue(latch.await(30, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void playersAreFrequentAtFirst() {
        List<Integer> due = IntStream.rangeClosed(0, 5000).filter(PpoRun::isPlayerDue).boxed().toList();
        assertEquals(List.of(0, 1, 2, 3), due.subList(0, 4));
        for (int i = 2; i < due.size(); i++) {
            int gap = due.get(i) - due.get(i - 1);
            assertTrue(gap >= due.get(i - 1) - due.get(i - 2) && gap <= 250);
        }
    }

    @Test
    void settingsAreChecked() {
        PpoRunSettings usual = PpoRunSettings.usual("run", 1, GameMode.SURVIVAL);
        assertEquals(RunSettings.defaultGameMinutes(GameMode.SURVIVAL), usual.gameMinutes());
        assertFalse(usual.balanceChanged() || usual.rulesChanged());
        assertThrows(IllegalArgumentException.class, () -> usual.withName(" "));
        assertThrows(IllegalArgumentException.class, () -> usual.withTimes(61, 4, 50));
        assertThrows(IllegalArgumentException.class, () -> usual.withTimes(3, 0, 50));
        assertThrows(IllegalArgumentException.class, () -> usual.withTimes(3, 4, 0));
    }

    @Test
    void theServiceTrainsAndPausesWithinARound() throws Exception {
        List<Integer> players = new CopyOnWriteArrayList<>();
        Semaphore paused = new Semaphore(0);
        PpoRun run = create("run", 2);
        TrainingService service = new TrainingService(run, new TrainingListener() {
            @Override
            public void progressed(int next, Optional<PlayerRecord> player, Optional<IOException> saveFailure) {
                player.ifPresent(record -> players.add(record.number()));
            }

            @Override
            public void stateChanged(TrainingService.State state, Throwable failure) {
                if (state == TrainingService.State.PAUSED) {
                    paused.release();
                }
            }
        });
        try (service) {
            service.start(new TrainingLimit(OptionalInt.of(4), Optional.empty()));
            assertTrue(paused.tryAcquire(60, TimeUnit.SECONDS));
            assertEquals(List.of(0, 1, 2, 3, 4), players);
            assertEquals(5, run.next());
            service.start();
            service.pause();
            assertTrue(paused.tryAcquire(60, TimeUnit.SECONDS));
        }
        try (PpoRun again = open("run", 1)) {
            assertTrue(again.next() >= 4);
        }
    }

    @Test
    void theHistoryFileSaysWhatItsNumbersMean() throws IOException {
        try (PpoRun run = create("run", 1)) {
            train(run, 3);
        }
        String line = new String(Files.readAllBytes(root.resolve("run/history.jsonl")), StandardCharsets.UTF_8).lines()
                .toList().getLast();
        assertTrue(line.contains("\"testGames\":100"), line);
    }
}
