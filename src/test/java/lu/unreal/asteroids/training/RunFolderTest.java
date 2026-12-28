package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.neat.Settings;
import lu.unreal.omnius.training.GenerationReport;
import lu.unreal.omnius.training.Trainer;
import lu.unreal.omnius.training.TrainerSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunFolderTest {
    private static final RunSettings SETTINGS =
            new RunSettings("first try", Long.MIN_VALUE + 1, 4, 3, 3, 7, Worlds.rulesWith("ship.thrust = 123.456"),
                    new Evolution(InputSet.BASIC, 0, 0.123, 0.456, 0.789, new HitRateReward(1.5, 4),
                            new Selection(3, false, 0)),
                    Instant.parse("2026-12-26T10:15:30.123456789Z"));

    private static final RunSettings RISING = new RunSettings("run", Long.MIN_VALUE + 1, 4, 3, 10, GameMode.LEVELS,
            true, 7, Worlds.RULES, new Evolution(InputSet.DANGER, 6, 0.1, 0.2, 0.3, new HitRateReward(2, 7),
            new Selection(2, true, 4)),
            Instant.EPOCH);

    @TempDir
    private Path root;
    private Trainer trainer;
    private final List<GenerationRecord> saved = new ArrayList<>();

    @BeforeEach
    void createTrainer() {
        trainer = Trainer.create(Neat.create(Settings.builder(InputSet.BASIC.count(), 1,
                BrainKind.withoutMemory()).build(),
                SETTINGS.seed()), TrainerSettings.builder().populationSize(4).build());
    }

    @Test
    void keepsEveryGeneration() throws IOException {
        Path folder = createWith(50);
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(SETTINGS, run.settings());
            assertEquals(saved, run.history());
            assertEquals(trainer.toJson(), run.trainer().orElseThrow().toJson());
            assertEquals(50, run.nextGeneration());
            assertEquals(List.of(), run.warnings());
        }
        assertEquals(50, saved.size());
    }

    @Test
    void newRunIsEmpty() throws IOException {
        Path folder = createWith(0);
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(List.of(), run.history());
            assertTrue(run.trainer().isEmpty());
        }
    }

    @Test
    void runsOfOtherVersionsAreRefusedAndNothingChanges() throws IOException {
        Path folder = createWith(3);
        Path file = folder.resolve("run.json");
        String good = Files.readString(file);
        assertTrue(good.startsWith("{\"format\":10,"), good);
        Map<Integer, String> versions = new TreeMap<>(Map.of(1, "an older version", 9, "an older version", 11,
                "a newer version"));
        for (Map.Entry<Integer, String> version : versions.entrySet()) {
            // Such as the first formats, which had fewer values.
            Files.writeString(file, good.replace("\"format\":10", "\"format\":" + version.getKey())
                    .replace(",\"hitRatePower\":1.5,\"extraMisses\":4,"
                            + "\"playersWithExtraGames\":3,\"sameGames\":false,\"survivorsPerSpecies\":0", ""));
            Map<String, String> before = contents(folder);
            String message = assertThrows(RunVersionException.class, () -> RunFolder.open(folder)).getMessage();
            assertTrue(message.contains(version.getValue()) && message.endsWith("format " + version.getKey()), message);
            assertEquals(List.of("first try"), RunFolder.list(root).stream().map(RunSummary::name).toList());
            assertEquals(before, contents(folder));
        }
    }

    @Test
    void playersOfOlderVersionsCanBeRead() throws IOException {
        for (String format : List.of(OldRuns.FORMAT_7, OldRuns.FORMAT_8, OldRuns.FORMAT_9)) {
            Path folder = OldRuns.copy(format, root);
            Map<String, String> before = contents(folder);
            assertThrows(RunVersionException.class, () -> RunFolder.open(folder));
            Files.delete(folder.resolve("run.lock")); // From the attempt to open it.
            SavedPlayers players = RunFolder.players(folder);
            assertEquals(3, players.generations().size());
            assertEquals(format.equals(OldRuns.FORMAT_8) ? InputSet.TOUGHNESS : InputSet.BASIC, players.inputs());
            assertTrue(Files.readString(folder.resolve("run.json")).contains("\"name\":\"" + players.run() + "\""));
            for (GenerationRecord record : players.generations()) {
                Origin origin = players.origin(record.generation()).orElseThrow();
                assertEquals(new Origin(players.run(), record.generation(), players.inputs(), record.best()), origin);
            }
            assertTrue(players.origin(1).isEmpty());
            assertEquals(before, contents(folder));
        }
    }

    @Test
    void playersThatCanNotBeUnderstoodAreRefused() throws IOException {
        Path folder = OldRuns.copy(OldRuns.FORMAT_7, root);
        Path file = folder.resolve("run.json");
        String good = Files.readString(file);
        Map<String, String> wrong = Map.of("\"format\":7", "\"format\":99", "\"inputs\":\"BASIC\"",
                "\"inputs\":\"SMELL\"", "\"evolution\"", "\"growth\"", "\"name\"", "\"title\"", "BASIC", "DANGER");
        for (Map.Entry<String, String> change : wrong.entrySet()) {
            Files.writeString(file, good.replace(change.getKey(), change.getValue()));
            String message = assertThrows(IOException.class, () -> RunFolder.players(folder)).getMessage();
            assertTrue(message.contains(folder.getFileName().toString()), message);
            assertFalse(message.contains("null"), message);
        }
        Files.writeString(file, good);
        Path history = folder.resolve("history.jsonl");
        List<String> lines = Files.readAllLines(history);
        Files.writeString(history, "{\n" + lines.getLast() + "\n" + lines.getFirst().substring(0, 500));
        assertEquals(List.of(400), RunFolder.players(folder).generations().stream().map(GenerationRecord::generation)
                .toList());
        assertTrue(RunFolder.players(folder).warning().orElseThrow().contains("line 1"));
        Files.writeString(history, "{\n");
        assertTrue(assertThrows(IOException.class, () -> RunFolder.players(folder)).getMessage().contains("line 1"));
        Files.delete(history);
        assertTrue(assertThrows(IOException.class, () -> RunFolder.players(folder)).getMessage()
                .contains("no generation is finished"));
        assertThrows(IOException.class, () -> RunFolder.players(root));
    }

    @Test
    void playersCanBeReadWhileTheRunIsOpen() throws IOException {
        Origin player = OldRuns.player(OldRuns.FORMAT_7, 95);
        try (RunFolder run = RunFolder.create(root, SETTINGS)) {
            run.save(new GenerationRecord(0, player.player(), 1, 2, 3, 4), trainer.toJson(), StartLevels.FIRST);
            assertEquals(Optional.of(new Origin("first try", 0, InputSet.BASIC, player.player())),
                    RunFolder.players(run.folder()).origin(0));
            assertEquals(Optional.empty(), RunFolder.players(run.folder()).warning());
        }
    }

    @Test
    void keepsTheOrigin() throws IOException {
        Origin origin = OldRuns.player(OldRuns.FORMAT_7, 95);
        RunSettings settings = OriginTest.settings(InputSet.TOUGHNESS, origin);
        Path folder;
        try (RunFolder run = RunFolder.create(root, settings)) {
            folder = run.folder();
        }
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(settings, run.settings());
            assertEquals(Optional.of(origin), run.settings().origin());
        }
        Path file = folder.resolve("run.json");
        String good = Files.readString(file);
        assertRefused(file, good.replace("\"generation\":95", "\"generation\":-1"), "must not be negative");
        assertRefused(file, good.replace("\"player\":", "\"somebody\":"), "damaged");
    }

    @Test
    void theTrainerUsesTheStoredEvolution() {
        for (int connections : new int[] {0, 6, Evolution.allConnections(InputSet.BASIC)}) {
            Trainer started = NeatDefaults.newTrainer(new RunSettings("run", 1, 10, 1, 3, 1, Worlds.RULES,
                    new Evolution(InputSet.BASIC, connections, 0.123, 0.456, 0.789), Instant.EPOCH));
            for (Genome genome : started.genomes()) {
                assertEquals(connections, genome.connections().size());
            }
            Settings used = started.neat().settings();
            assertEquals(0.123, used.addNodeProbability());
            assertEquals(0.456, used.addConnectionProbability());
            assertEquals(0.789, used.weightNudge());
        }
    }

    @Test
    void asManySurviveAsTheStoredEvolutionSays() {
        // With all connections, the first players are of one species.
        int all = Evolution.allConnections(InputSet.BASIC);
        for (int survivors : new int[] {0, 1, 3}) {
            Trainer started = NeatDefaults.newTrainer(new RunSettings("run", 1, 40, 1, 3, 1, Worlds.RULES,
                    new Evolution(InputSet.BASIC, all, 0.1, 0.2, 0.6).with(new Selection(0, false, survivors)),
                    Instant.EPOCH));
            Trainer opened = Trainer.fromJson(started.toJson());
            List<Genome> best = opened.genomes().reversed();
            GenerationReport report = opened.evolveTogether(
                    (genomes, _) -> IntStream.range(0, genomes.size()).asDoubleStream().toArray());
            assertEquals(1, report.species().size());
            assertEquals(best.subList(0, survivors), opened.genomes().subList(0, survivors));
            assertNotEquals(best.get(survivors), opened.genomes().get(survivors));
        }
    }

    @Test
    void malformedSettingsAreRefusedAndNothingChanges() throws IOException {
        Path file;
        try (RunFolder run = RunFolder.create(root, RISING)) {
            file = run.folder().resolve("run.json");
        }
        String good = Files.readString(file);
        try (RunFolder run = RunFolder.open(file.getParent())) {
            assertEquals(RISING, run.settings());
        }
        assertRefused(file, good.replace("\"format\":10", "\"format\":10.9"), "format must be a whole number");
        String evolution = "\"evolution\":{\"inputs\":\"DANGER\",\"startingConnections\":6,\"addNode\":0.1,"
                + "\"addConnection\":0.2,\"weightNudge\":0.3,\"hitRatePower\":2.0,\"extraMisses\":7,"
                + "\"playersWithExtraGames\":2,\"sameGames\":true,\"survivorsPerSpecies\":4}";
        assertTrue(good.contains(evolution), good);
        assertRefused(file, good.replace(evolution + ",", ""), "evolution is missing");
        assertRefused(file, good.replace(evolution, "\"evolution\":null"), "evolution is missing");
        for (String name : List.of("startingConnections", "addNode", "addConnection", "weightNudge", "gameMinutes",
                "hitRatePower", "extraMisses", "playersWithExtraGames",
                "survivorsPerSpecies")) {
            for (String wrong : List.of("null", "[3]", "{}", "\"ALL\"", "\"3\"")) {
                assertRefused(file, good.replaceFirst("\"" + name + "\":[0-9.]+", "\"" + name + "\":" + wrong),
                        name + " must be a number: " + wrong);
            }
            assertRefused(file, good.replace("\"" + name + "\"", "\"x\""), name + " must be a number: it is missing");
        }
        for (String wrong : List.of("3.7", "4294967299")) {
            assertRefused(file, good.replace("Connections\":6", "Connections\":" + wrong),
                    "startingConnections must be a whole number in the usual range: " + wrong);
        }
        assertRefused(file, good.replace("Power\":2.0", "Power\":4"), "Must be from 0 to 3.0: 4.0");
        assertRefused(file, good.replace("Misses\":7", "Misses\":0"), "extra misses must be from 1 to 1000: 0");
        for (int wrong : new int[] {0, 61}) {
            assertRefused(file, good.replace("\"gameMinutes\":10", "\"gameMinutes\":" + wrong), "from 1 to 60: " + wrong);
        }
        String inputs = "\"inputs\":\"DANGER\",";
        assertRefused(file, good.replace(inputs, ""), "inputs must be one of [BASIC, DANGER, TOUGHNESS]: it is missing");
        for (String wrong : List.of("31", "null", "[\"DANGER\"]")) {
            assertRefused(file, good.replace(inputs, "\"inputs\":" + wrong + ","),
                    "inputs must be one of [BASIC, DANGER, TOUGHNESS]: " + wrong);
        }
        Files.writeString(file, good.replace(inputs, "\"inputs\":\"RADAR\","));
        String unknown = assertThrows(RunVersionException.class, () -> RunFolder.open(file.getParent())).getMessage();
        assertTrue(unknown.contains("doesn't know the inputs \"RADAR\""), unknown);
        assertRefused(file, good.replace("\"mode\":\"LEVELS\",", ""),
                "mode must be one of [LEVELS, SURVIVAL]: it is missing");
        assertRefused(file, good.replace("\"mode\":\"LEVELS\"", "\"mode\":\"SURVIVAL\""),
                "Survival games have no levels");
        for (String name : List.of("risingStartLevels", "sameGames")) {
            assertRefused(file, good.replace("\"" + name + "\"", "\"x\""),
                    name + " must be true or false: it is missing");
            for (String wrong : List.of("\"true\"", "1", "null")) {
                assertRefused(file, good.replace("\"" + name + "\":true", "\"" + name + "\":" + wrong),
                        name + " must be true or false: " + wrong);
            }
        }
        assertRefused(file, good.replace("PerSpecies\":4", "PerSpecies\":11"), "Must be from 0 to 10: 11");
        for (int wrong : new int[] {1, 5}) {
            assertRefused(file, good.replace("ExtraGames\":2", "ExtraGames\":" + wrong), "from 2 to ");
        }
        assertRefused(file, good.replace("\"gamesPerPlayer\":3", "\"gamesPerPlayer\":1"), "at least 2 to also start at later levels");
    }

    @Test
    void startLevelsAreKeptWithTheTrainer() throws IOException {
        List<StartLevels> next = List.of(new StartLevels(1), new StartLevels(2), new StartLevels(3));
        trainer = NeatDefaults.newTrainer(RISING);
        Path folder;
        try (RunFolder run = RunFolder.create(root, RISING)) {
            folder = run.folder();
            assertEquals(StartLevels.FIRST, run.startLevels());
            for (StartLevels levels : next) {
                GenerationReport report = trainer.evolve((_, random) -> random.nextDouble());
                boolean later = saved.size() == 2;
                saved.add(new GenerationRecord(report.generation(), report.best(), 3, 2, 1, 4, later ? 2 : 1,
                        later ? 0.5 : 1));
                run.save(saved.getLast(), trainer.toJson(), levels);
            }
        }
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved, run.history());
            assertEquals(trainer.toJson(), run.trainer().orElseThrow().toJson());
            assertEquals(next.getLast(), run.startLevels());
            assertEquals(List.of(), run.warnings());
        }
        assertEquals(3, RunFolder.list(root).getFirst().generations());
        List<String> history = Files.readAllLines(folder.resolve("history.jsonl"));
        assertTrue(history.get(1).contains("\"startLevel\":1,\"startLevelScore\":1.0"), history.get(1));
        assertTrue(history.get(2).contains("\"startLevel\":2,\"startLevelScore\":0.5"), history.get(2));

        // Also without the history.
        Files.delete(folder.resolve("history.jsonl"));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(next.getLast(), run.startLevels());
        }
        Path file = folder.resolve("trainer.json");
        String good = Files.readString(file);
        for (String damaged : List.of(good.substring(0, good.length() / 2), trainer.toJson(),
                good.replace("\"highestStartLevel\":3", "\"highestStartLevel\":0"),
                good.replaceFirst("\"generation\":3", "\"generation\":4"), good.replace("\"highestStartLevel\"", "\"x\""))) {
            assertNotEquals(good, damaged);
            Files.writeString(file, damaged);
            try (RunFolder run = RunFolder.open(folder)) {
                assertEquals(2, run.nextGeneration());
                assertEquals(next.get(1), run.startLevels());
            }
        }
    }

    @Test
    void trainerWithOtherInputsIsNotUsed() throws IOException {
        Path folder = createWith(5);
        Path file = folder.resolve("run.json");
        Files.writeString(file, Files.readString(file).replace("\"inputs\":\"BASIC\"", "\"inputs\":\"DANGER\""));
        assertOpenFailsWithoutChanges(folder, "belongs to another run", "5 generations");
    }

    private static void assertRefused(Path file, String content, String reason) throws IOException {
        Files.writeString(file, content);
        String message = assertThrows(IOException.class, () -> RunFolder.open(file.getParent())).getMessage();
        assertTrue(message.contains("is damaged") && message.contains(reason), message);
        assertEquals(content, Files.readString(file));
    }

    @Test
    void damagedTrainerFallsBackToBackup() throws IOException {
        Path folder = createWith(5);
        String backup = Files.readString(folder.resolve("trainer.json.bak"));
        cutInHalf(folder.resolve("trainer.json"));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved.subList(0, 4), run.history());
            assertEquals(trainerIn(backup), run.trainer().orElseThrow().toJson());
            assertTrue(run.warnings().getFirst().contains("trainer.json"), run.warnings().toString());
            trainer = Trainer.fromJson(trainerIn(backup));
            saved.removeLast();
            saveNext(run);
            // The damaged file must not replace the good backup.
            assertEquals(backup, Files.readString(folder.resolve("trainer.json.bak")));
            saveNext(run);
        }
        assertReopensWithEverything(folder, 6);
    }

    private static String trainerIn(String file) {
        return JsonParser.parseString(file).getAsJsonObject().get("trainer").toString();
    }

    @Test
    void missingTrainerFallsBackToBackup() throws IOException {
        Path folder = createWith(3);
        Files.delete(folder.resolve("trainer.json"));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved.subList(0, 2), run.history());
        }
    }

    @Test
    void trainerOfAnotherRunCountsAsDamaged() throws IOException {
        Path folder = createWith(3);
        Trainer other = Trainer.create(Neat.create(Settings.builder(2, 1, BrainKind.withoutMemory()).build(), 99),
                TrainerSettings.builder().populationSize(4).build());
        Path file = folder.resolve("trainer.json");
        String content = Files.readString(file);
        Files.writeString(file, content.replace(trainerIn(content), other.toJson()));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved.subList(0, 2), run.history());
        }
    }

    @Test
    void halfWrittenLastLineIsIgnored() throws IOException {
        Path folder = createWith(3);
        Path history = folder.resolve("history.jsonl");
        String complete = Files.readString(history);
        String line = complete.lines().findFirst().orElseThrow();
        Files.writeString(history, complete + line.substring(0, line.length() / 2));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved, run.history());
            saveNext(run);
        }
        assertReopensWithEverything(folder, 4);
    }

    @Test
    void recordsNewerThanTheTrainerAreRepeated() throws IOException {
        Path folder = createWith(3);
        Path file = folder.resolve("trainer.json");
        String earlier = Files.readString(file);
        Trainer continued = trainer;
        try (RunFolder run = RunFolder.open(folder)) {
            saveNext(run);
        }
        Files.writeString(file, earlier);
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved.subList(0, 3), run.history());
            run.save(saved.get(3), continued.toJson(), StartLevels.FIRST);
        }
        assertReopensWithEverything(folder, 4);
    }

    @Test
    void lostLastRecordFallsBackToBackup() throws IOException {
        Path folder = createWith(4);
        Path history = folder.resolve("history.jsonl");
        byte[] content = Files.readAllBytes(history);
        Files.write(history, Arrays.copyOf(content, content.length - 20));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved.subList(0, 3), run.history());
        }
    }

    @Test
    void theBackupHasItsOwnStartLevel() throws IOException {
        trainer = NeatDefaults.newTrainer(RISING);
        Path folder;
        try (RunFolder run = RunFolder.create(root, RISING)) {
            folder = run.folder();
            for (int highest : new int[] {1, 2}) { // It rises after the last generation.
                saveNext(run, new StartLevels(highest));
            }
        }
        Path history = folder.resolve("history.jsonl");
        Files.writeString(history, Files.readAllLines(history).getFirst() + "\n");
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(1, run.nextGeneration());
            assertEquals(new StartLevels(1), run.startLevels());
        }
    }

    @Test
    void crashDuringTheFirstSaveStartsAgain() throws IOException {
        Path folder = createWith(1);
        Files.delete(folder.resolve("trainer.json"));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(List.of(), run.history());
            createTrainer();
            saved.clear();
            saveNext(run);
        }
        assertReopensWithEverything(folder, 1);
    }

    @Test
    void failedSaveIsMadeUpForLater() throws IOException {
        TestFiles files = new TestFiles();
        Path folder;
        try (RunFolder run = RunFolder.create(root, SETTINGS, files)) {
            folder = onlyFolder();
            saveNext(run);
            files.failures = Integer.MAX_VALUE;
            assertThrows(IOException.class, () -> saveNext(run));
            assertEquals(2, run.history().size());
            files.failures = 0;
            saveNext(run);
            assertEquals(saved, run.history());
        }
        assertReopensWithEverything(folder, 3);
    }

    @Test
    void eachStepOfASaveCanFail() throws IOException {
        // Write the history, write the new trainer, move the old one, move the new one.
        for (int step = 0; step < 4; step++) {
            createTrainer();
            saved.clear();
            TestFiles files = new TestFiles();
            Path folder;
            try (RunFolder run = RunFolder.create(root, SETTINGS, files)) {
                folder = RunFolder.list(root).getFirst().folder();
                saveNext(run);
                saveNext(run);
                files.successesBeforeFailures = step;
                files.failures = Integer.MAX_VALUE;
                assertThrows(IOException.class, () -> saveNext(run));
                // As it would be found after a crash now.
                Path copy = copy(folder, "crash" + step);
                try (RunFolder crashed = RunFolder.open(copy)) {
                    assertTrue(crashed.history().size() >= 1, "step " + step);
                    assertEquals(saved.subList(0, crashed.history().size()), crashed.history());
                }
                files.failures = 0;
                saveNext(run);
            }
            assertReopensWithEverything(folder, 4);
            deleteRecursively(folder);
            deleteRecursively(root.resolve("crash" + step));
        }
    }

    @Test
    void savesAgainAfterSomebodyDeletedTheTrainer() throws IOException {
        try (RunFolder run = RunFolder.create(root, SETTINGS, new TestFiles())) {
            saveNext(run);
            Files.delete(onlyFolder().resolve("trainer.json"));
            saveNext(run);
        }
        assertReopensWithEverything(onlyFolder(), 2);
    }

    @Test
    void closingTriesAgainToSave() throws IOException {
        TestFiles files = new TestFiles();
        RunFolder run = RunFolder.create(root, SETTINGS, files);
        files.failures = Integer.MAX_VALUE;
        assertThrows(IOException.class, () -> saveNext(run));
        files.failures = 0;
        run.close();
        assertReopensWithEverything(onlyFolder(), 1);
    }

    @Test
    void closingReportsWhatCouldNotBeSavedAndReleasesTheLock() throws IOException {
        TestFiles files = new TestFiles();
        RunFolder run = RunFolder.create(root, SETTINGS, files);
        files.failures = Integer.MAX_VALUE;
        assertThrows(IOException.class, () -> saveNext(run));
        assertThrows(IOException.class, run::close);
        RunFolder.open(onlyFolder()).close();
    }

    @Test
    void lockedFileIsRetried() throws IOException {
        TestFiles files = new TestFiles();
        try (RunFolder run = RunFolder.create(root, SETTINGS, files)) {
            files.failures = 3;
            saveNext(run);
        }
        assertEquals(List.of(50L, 100L, 200L), files.waits);
        assertReopensWithEverything(onlyFolder(), 1);
    }

    @Test
    void givesUpAfterTenTries() throws IOException {
        TestFiles files = new TestFiles();
        try (RunFolder run = RunFolder.create(root, SETTINGS, files)) {
            files.failures = 10;
            assertThrows(IOException.class, () -> saveNext(run));
            assertEquals(0, files.failures);
        }
        assertEquals(List.of(50L, 100L, 200L, 400L, 800L, 1000L, 1000L, 1000L, 1000L), files.waits);
    }

    /** Reading the state of a trainer takes long, so it is done only once if all is well. */
    @Test
    void backupIsOnlyReadIfItIsNeeded() throws IOException {
        Path folder = createWith(3);
        TestFiles files = new TestFiles();
        files.unreadable = "trainer.json.bak";
        try (RunFolder run = RunFolder.open(folder, files)) {
            assertEquals(saved, run.history());
            assertEquals(List.of(), run.warnings());
        }
        cutInHalf(folder.resolve("trainer.json"));
        assertThrows(IOException.class, () -> RunFolder.open(folder, files));
    }

    @Test
    void lockedTrainerIsNotTakenForDamaged() throws IOException {
        Path folder = createWith(3);
        TestFiles files = new TestFiles();
        files.unreadable = "trainer.json";
        assertThrows(IOException.class, () -> RunFolder.open(folder, files));
        files.unreadable = null;
        files.failures = 3;
        try (RunFolder run = RunFolder.open(folder, files)) {
            assertEquals(saved, run.history());
        }
    }

    @Test
    void secondOpenIsRefused() throws IOException {
        try (RunFolder run = RunFolder.create(root, SETTINGS)) {
            assertEquals(SETTINGS, run.settings());
            Path folder = onlyFolder();
            RunLockedException e = assertThrows(RunLockedException.class, () -> RunFolder.open(folder));
            assertTrue(e.getMessage().contains("already open"), e.getMessage());
            assertEquals(1, RunFolder.list(root).size());
        }
    }

    @Test
    void closingReleasesTheLock() throws IOException {
        RunFolder run = RunFolder.create(root, SETTINGS);
        run.close();
        run.close();
        RunFolder.open(onlyFolder()).close();
        assertThrows(IllegalStateException.class, () -> saveNext(run));
    }

    @Test
    void namesBecomeSafeFolders() throws IOException {
        assertEquals("a_b_c", folderFor("a/b:c"));
        assertEquals("a_b_c 2", folderFor("a/b:c"));
        assertEquals("a_b_c 3", folderFor("a_b_c"));
        assertEquals("_CON", folderFor("CON"));
        assertEquals("_lpt1", folderFor(" lpt1 "));
        assertEquals("___", folderFor("..."));
        assertEquals("Größe-1_x", folderFor("Größe-1_x"));
        assertEquals("x".repeat(60), folderFor("x".repeat(100)));
        assertEquals("y".repeat(59), folderFor("y".repeat(59) + " z"));
        assertThrows(IllegalArgumentException.class, () -> folderFor(""));
        assertThrows(IllegalArgumentException.class, () -> folderFor("  "));
    }

    @Test
    void deletedOrDamagedHistoryKeepsTheTrainer() throws IOException {
        Path folder = createWith(5);
        Path history = folder.resolve("history.jsonl");
        List<String> lines = Files.readAllLines(history);
        String half = lines.getFirst().substring(0, 40);
        List<GenerationRecord> all = List.copyOf(saved);
        Trainer original = trainer;
        List<String> contents = Arrays.asList(null, "", half, lines.getFirst() + "\n",
                half + "\n" + lines.get(1) + "\n");
        for (String content : contents) {
            Path copy = copy(folder, "copy");
            Path file = copy.resolve("history.jsonl");
            Files.delete(file);
            if (content != null) {
                Files.writeString(file, content);
            }
            Map<String, String> before = contents(copy);
            trainer = Trainer.fromJson(original.toJson());
            List<GenerationRecord> expected;
            try (RunFolder run = RunFolder.open(copy)) {
                assertEquals(5, run.nextGeneration());
                assertEquals(trainer.toJson(), run.trainer().orElseThrow().toJson());
                assertEquals(1, run.warnings().size());
                assertTrue(run.warnings().getFirst().contains("history.jsonl"), run.warnings().toString());
                assertEquals(before, contents(copy));
                expected = new ArrayList<>(run.history());
                assertTrue(all.containsAll(expected));
                saveNext(run);
                expected.add(saved.getLast());
                saveNext(run);
                expected.add(saved.getLast());
                assertEquals(expected, run.history());
            }
            try (RunFolder run = RunFolder.open(copy)) {
                assertEquals(expected, run.history());
                assertEquals(7, run.nextGeneration());
            }
            deleteRecursively(copy);
        }
    }

    @Test
    void damagedLineOnlyLosesItsOwnGeneration() throws IOException {
        Path folder = createWith(5);
        Path history = folder.resolve("history.jsonl");
        List<String> lines = new ArrayList<>(Files.readAllLines(history));
        lines.set(2, lines.get(2).substring(10));
        Files.write(history, lines);
        Map<String, String> before = contents(folder);
        saved.remove(2);
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved, run.history());
            assertTrue(run.warnings().getFirst().contains("line 3"), run.warnings().toString());
            assertEquals(before, contents(folder));
            saveNext(run);
        }
        // The damaged line stays, for somebody who wants to repair it.
        assertEquals(lines, Files.readAllLines(history).subList(0, 5));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved, run.history());
        }
    }

    @Test
    void damagedLinesAreCopiedBeforeTheyAreCutOff() throws IOException {
        Path folder = createWith(5);
        Path history = folder.resolve("history.jsonl");
        String damaged = Files.readString(history).replace("\"generation\"", "\"gen\"");
        Files.writeString(history, damaged);
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(List.of(), run.history());
            saveNext(run);
            saveNext(run);
        }
        assertEquals(damaged, Files.readString(folder.resolve("history.jsonl.old")));
        assertEquals(2, Files.readAllLines(history).size());
    }

    @Test
    void longRestOfTheHistoryIsCutOff() throws IOException {
        Path folder = createWith(2);
        Path history = folder.resolve("history.jsonl");
        String garbage = "x".repeat(100_000);
        Files.writeString(history, Files.readString(history) + garbage);
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(List.of(), run.warnings());
            saveNext(run);
        }
        assertFalse(Files.readString(history).contains("xxx"));
        assertReopensWithEverything(folder, 3);
    }

    @Test
    void deletedHistoryIsWrittenAgainWhileTheRunIsOpen() throws IOException {
        Path history;
        try (RunFolder run = RunFolder.create(root, SETTINGS)) {
            history = onlyFolder().resolve("history.jsonl");
            saveNext(run);
            saveNext(run);
            Files.delete(history);
            saveNext(run);
            Files.writeString(history, "");
            saveNext(run);
            saveNext(run);
        }
        assertReopensWithEverything(onlyFolder(), 5);
    }

    @Test
    void trainerThatWasNeverSavedStartsAgain() throws IOException {
        TestFiles files = new TestFiles();
        Path folder;
        RunFolder run = RunFolder.create(root, SETTINGS, files);
        folder = onlyFolder();
        files.unwritable = "trainer.json.tmp";
        for (int i = 0; i < 3; i++) {
            assertThrows(IOException.class, () -> saveNext(run));
        }
        assertThrows(IOException.class, run::close);
        assertEquals(3, Files.readAllLines(folder.resolve("history.jsonl")).size());
        try (RunFolder again = RunFolder.open(folder)) {
            assertEquals(0, again.nextGeneration());
            assertEquals(1, again.warnings().size());
            createTrainer();
            saved.clear();
            saveNext(again);
        }
        assertReopensWithEverything(folder, 1);
        assertEquals(3, Files.readAllLines(folder.resolve("history.jsonl.old")).size());
    }

    @Test
    void neverStartsAgainOverALongHistory() throws IOException {
        Path folder = createWith(5);
        cutInHalf(folder.resolve("trainer.json"));
        cutInHalf(folder.resolve("trainer.json.bak"));
        assertOpenFailsWithoutChanges(folder, "trainer.json", "5 generations");
    }

    @Test
    void damagedOrNewerSettingsAreReported() throws IOException {
        Path folder = createWith(1);
        Path file = folder.resolve("run.json");
        String good = Files.readString(file);
        Files.writeString(file, good.replaceFirst("\"format\": *\\d+", "\"format\": 99"));
        assertOpenFailsWithoutChanges(folder, "run.json", "newer version");
        assertThrows(RunVersionException.class, () -> RunFolder.open(folder));
        cutInHalf(file);
        assertOpenFailsWithoutChanges(folder, "run.json", "damaged");
        assertFalse(assertThrows(IOException.class, () -> RunFolder.open(folder)) instanceof RunVersionException);
    }

    @Test
    void rulesOfAnotherVersionAreReported() throws IOException {
        Path folder = createWith(1);
        Path file = folder.resolve("run.json");
        String good = Files.readString(file);
        String older = good.replaceFirst("\"thrust\": *123.456,?", "");
        assertFalse(older.equals(good));
        Files.writeString(file, older);
        assertOpenFailsWithoutChanges(folder, "ship.thrust", "another version of the game");
        assertThrows(RunVersionException.class, () -> RunFolder.open(folder));
        Files.writeString(file, good.replace("\"rules\"", "\"other\""));
        assertThrows(RunVersionException.class, () -> RunFolder.open(folder));
        Files.writeString(file, older);
        // It must not disappear from the list.
        assertEquals("first try", RunFolder.list(root).getFirst().name());
    }

    @Test
    void listsRunsNewestFirst() throws IOException {
        assertEquals(List.of(), RunFolder.list(root.resolve("missing")));
        Path older = createWith(2);
        createTrainer();
        saved.clear();
        RunSettings second = new RunSettings("second", 1, 4, 3, 7, Worlds.RULES, Instant.EPOCH);
        try (RunFolder run = RunFolder.create(root, second)) {
            assertEquals(List.of(), run.history());
        }
        Files.createDirectory(root.resolve("no run"));
        Files.writeString(root.resolve("file"), "");
        Path damaged = Files.createDirectory(root.resolve("damaged"));
        Files.writeString(damaged.resolve("run.json"), "{");
        Instant time = Files.getLastModifiedTime(older.resolve("trainer.json")).toInstant();
        assertEquals(List.of(new RunSummary(older, "first try", 2, time),
                new RunSummary(root.resolve("second"), "second", 0, Instant.EPOCH)), RunFolder.list(root));
    }

    @Test
    void listShowsWhereTrainingGoesOn() throws IOException {
        TestFiles files = new TestFiles();
        Path folder;
        try (RunFolder run = RunFolder.create(root, SETTINGS, files)) {
            folder = onlyFolder();
            saveNext(run);
            assertListedAsOpened(folder);
            saveNext(run);
            files.unwritable = "trainer.json.tmp";
            for (int i = 0; i < 3; i++) {
                assertThrows(IOException.class, () -> saveNext(run));
            }
            assertEquals(5, Files.readAllLines(folder.resolve("history.jsonl")).size());
            assertEquals(2, RunFolder.list(root).getFirst().generations());
            files.unwritable = null;
        }
        assertListedAsOpened(folder);
    }

    @Test
    void listShowsWhereADamagedRunGoesOn() throws IOException {
        Path folder = createWith(4);
        Path history = folder.resolve("history.jsonl");
        byte[] complete = Files.readAllBytes(history);
        Files.write(history, Arrays.copyOf(complete, complete.length - 20));
        assertListedAsOpened(folder);
        Files.write(history, complete);
        cutInHalf(folder.resolve("trainer.json"));
        assertListedAsOpened(folder);
        Files.delete(folder.resolve("trainer.json"));
        assertListedAsOpened(folder);
        Files.delete(folder.resolve("trainer.json.bak"));
        assertListedAsOpened(folder);
    }

    @Test
    void runThatCannotBeContinuedStaysInTheList() throws IOException {
        Path folder = createWith(3);
        cutInHalf(folder.resolve("trainer.json"));
        cutInHalf(folder.resolve("trainer.json.bak"));
        assertThrows(IOException.class, () -> RunFolder.open(folder));
        assertEquals(3, RunFolder.list(root).getFirst().generations());
    }

    private void assertListedAsOpened(Path folder) throws IOException {
        // A copy, because the run itself can be open.
        Path copy = copy(folder, "copy");
        try (RunFolder run = RunFolder.open(copy)) {
            for (RunSummary listed : RunFolder.list(root)) {
                assertEquals(run.nextGeneration(), listed.generations(), listed.folder().toString());
            }
        }
        deleteRecursively(copy);
    }

    @Test
    void defaultRootIsInTheHomeDirectory() {
        assertEquals(Path.of(System.getProperty("user.home"), ".asteroids", "runs"), RunFolder.defaultRoot());
    }

    private Path createWith(int generations) throws IOException {
        try (RunFolder run = RunFolder.create(root, SETTINGS)) {
            for (int i = 0; i < generations; i++) {
                saveNext(run);
            }
        }
        return root.resolve("first try");
    }

    private void saveNext(RunFolder run) throws IOException {
        saveNext(run, StartLevels.FIRST);
    }

    private void saveNext(RunFolder run, StartLevels next) throws IOException {
        GenerationReport report = trainer.evolve((genome, random) -> random.nextDouble());
        GenerationRecord record = new GenerationRecord(report.generation(), report.best(), report.bestScore(),
                report.averageScore(), report.bestScore() / 3, report.species().size());
        saved.add(record);
        run.save(record, trainer.toJson(), next);
    }

    private void assertReopensWithEverything(Path folder, int generations) throws IOException {
        assertEquals(generations, saved.size());
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved, run.history());
            assertEquals(generations, run.trainer().orElseThrow().generation());
        }
        assertEquals(generations, Files.readAllLines(folder.resolve("history.jsonl")).size());
    }

    private static void assertOpenFailsWithoutChanges(Path folder, String... parts) throws IOException {
        Map<String, String> before = contents(folder);
        IOException e = assertThrows(IOException.class, () -> RunFolder.open(folder));
        for (String part : parts) {
            assertTrue(e.getMessage().contains(part), e.getMessage());
        }
        assertEquals(before, contents(folder));
        assertFalse(e instanceof RunLockedException);
        // It must not stay locked.
        assertFalse(assertThrows(IOException.class, () -> RunFolder.open(folder)) instanceof RunLockedException);
    }

    private static Map<String, String> contents(Path folder) throws IOException {
        Map<String, String> contents = new TreeMap<>();
        try (Stream<Path> files = Files.list(folder)) {
            // Nobody else can read the lock file while the run is open.
            for (Path file : files.filter(file -> !file.endsWith("run.lock")).toList()) {
                contents.put(file.getFileName().toString(),
                        new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1));
            }
        }
        return contents;
    }

    private String folderFor(String name) throws IOException {
        List<Path> before = folders();
        RunFolder.create(root, new RunSettings(name, 1, 4, 3, 7, Worlds.RULES, Instant.EPOCH)).close();
        List<Path> after = new ArrayList<>(folders());
        after.removeAll(before);
        assertEquals(1, after.size());
        return after.getFirst().getFileName().toString();
    }

    private Path onlyFolder() throws IOException {
        List<Path> folders = folders();
        assertEquals(1, folders.size());
        return folders.getFirst();
    }

    private List<Path> folders() throws IOException {
        try (Stream<Path> files = Files.list(root)) {
            return files.toList();
        }
    }

    private Path copy(Path folder, String name) throws IOException {
        Path copy = Files.createDirectory(root.resolve(name));
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                if (!file.endsWith("run.lock")) {
                    Files.copy(file, copy.resolve(file.getFileName()));
                }
            }
        }
        return copy;
    }

    private static void deleteRecursively(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.toList()) {
                Files.delete(file);
            }
        }
        Files.delete(folder);
    }

    private static void cutInHalf(Path file) throws IOException {
        byte[] content = Files.readAllBytes(file);
        Files.write(file, Arrays.copyOf(content, content.length / 2));
    }
}
