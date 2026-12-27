package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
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
import java.util.TreeMap;
import java.util.stream.Stream;
import lu.unreal.asteroids.player.InputSet;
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
                    new Evolution(InputSet.BASIC, 0, 0.123, 0.456, 0.789), Instant.parse("2026-12-26T10:15:30.123456789Z"));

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
            assertEquals(trainer.toJson(), run.trainerJson().orElseThrow());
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
            assertTrue(run.trainerJson().isEmpty());
        }
    }

    @Test
    void runsWithoutStoredEvolutionKeepTheOldOne() throws IOException {
        Path folder = createWith(0);
        Path file = folder.resolve("run.json");
        JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        json.remove("evolution");
        json.addProperty("format", 1);
        Files.writeString(file, json.toString());
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(Evolution.BEFORE_STORED, run.settings().evolution());
        }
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
    void onlyNewSettingsNeedANewFormat() throws IOException {
        assertStored("{\"format\":1,", "\"startingConnections\":\"ALL\"", Evolution.allConnections(InputSet.BASIC), 0.3, 3);
        assertStored("{\"format\":1,", "\"startingConnections\":\"NONE\"", 0, 0.3, 3);
        assertStored("{\"format\":2,", "\"startingConnections\":6", 6, 0.3, 3);
        assertStored("{\"format\":3,", "\"startingConnections\":6", 6, 0.6, 3);
        assertStored("{\"format\":3,", "\"startingConnections\":\"ALL\"", Evolution.allConnections(InputSet.BASIC), 0.6, 3);
        assertStored("{\"format\":3,", "\"weightNudge\":0.6", 0, 0.6, 3);
        assertStored("{\"format\":4,", "\"gameMinutes\":10", 6, 0.6, 10);
        assertStored("{\"format\":4,", "\"startingConnections\":\"ALL\"", Evolution.allConnections(InputSet.BASIC), 0.3, 2);
        assertStored("{\"format\":5,", "\"inputs\":\"DANGER\"", new Evolution(InputSet.DANGER, 6, 0.1, 0.2, 0.6), 3);
        assertStored("{\"format\":5,", "\"startingConnections\":\"ALL\"",
                new Evolution(InputSet.DANGER, Evolution.allConnections(InputSet.DANGER), 0.1, 0.2, 0.3), 10);
    }

    @Test
    void malformedEvolutionIsRefusedAndNothingChanges() throws IOException {
        String evolution = "\"evolution\":{\"startingConnections\":6,\"addNode\":0.1,\"addConnection\":0.2}";
        Path file;
        try (RunFolder run = RunFolder.create(root, new RunSettings("run", 1, 4, 3, 3, 7, Worlds.RULES,
                new Evolution(InputSet.BASIC, 6, 0.1, 0.2, 0.3), Instant.EPOCH))) {
            file = run.folder().resolve("run.json");
        }
        String good = Files.readString(file);
        assertTrue(good.contains(evolution + ",") && good.contains("\"format\":2,"), good);
        assertRefused(file, good.replace(evolution + ",", ""), "evolution is missing");
        assertRefused(file, good.replace(evolution, "\"evolution\":null"), "evolution is missing");
        for (String format : List.of("0", "-1")) {
            assertRefused(file, good.replace("\"format\":2", "\"format\":" + format), "no format " + format);
        }
        assertRefused(file, good.replace("\"format\":2", "\"format\":2.9"), "format must be a whole number");
        assertRefused(file, good.replace("\"format\":2", "\"format\":1"), "ALL or NONE, or a number from format 2 on: 6");
        assertRefused(file, good.replace("\"format\":2", "\"format\":3"), "weightNudge must be a number");
        assertRefused(file, good.replace("\"startingConnections\":6,", ""), "startingConnections must be a number");
        for (String value : List.of("null", "[3]", "{}", "\"ALL\"", "\"3\"")) {
            assertRefused(file, good.replace("Connections\":6", "Connections\":" + value),
                    "startingConnections must be a number: " + value);
        }
        for (String value : List.of("3.7", "4294967299")) {
            assertRefused(file, good.replace("Connections\":6", "Connections\":" + value),
                    "startingConnections must be a whole number in the usual range: " + value);
        }
        assertRefused(file, good.replace("\"addNode\":0.1,", ""), "addNode must be a number");
    }

    @Test
    void malformedLengthOfGamesIsRefusedAndNothingChanges() throws IOException {
        Path file;
        try (RunFolder run = RunFolder.create(root, new RunSettings("run", 1, 4, 3, 10, 7, Worlds.RULES,
                new Evolution(InputSet.BASIC, 6, 0.1, 0.2, 0.6), Instant.EPOCH))) {
            file = run.folder().resolve("run.json");
        }
        String good = Files.readString(file);
        String minutes = "\"gameMinutes\":10,";
        assertTrue(good.contains(minutes) && good.contains("\"format\":4,"), good);
        assertRefused(file, good.replace(minutes, ""), "gameMinutes must be a number: it is missing");
        assertRefused(file, good.replace(minutes, "\"gameMinutes\":\"10\","), "gameMinutes must be a number");
        assertRefused(file, good.replace(minutes, "\"gameMinutes\":2.5,"), "gameMinutes must be a whole number");
        for (int wrong : new int[] {0, 61}) {
            assertRefused(file, good.replace(minutes, "\"gameMinutes\":" + wrong + ","), "from 1 to 60: " + wrong);
        }
        assertRefused(file, good.replace("\"format\":4", "\"format\":3"), "gameMinutes needs format 4");
    }

    @Test
    void malformedInputsAreRefusedAndNothingChanges() throws IOException {
        Path file;
        try (RunFolder run = RunFolder.create(root, new RunSettings("run", 1, 4, 3, 3, 7, Worlds.RULES,
                new Evolution(InputSet.DANGER, 6, 0.1, 0.2, 0.6), Instant.EPOCH))) {
            file = run.folder().resolve("run.json");
        }
        String good = Files.readString(file);
        String inputs = "\"inputs\":\"DANGER\",";
        assertTrue(good.contains(inputs) && good.contains("\"format\":5,"), good);
        assertRefused(file, good.replace(inputs, ""), "inputs must be one of [BASIC, DANGER]: it is missing");
        for (String wrong : List.of("\"danger\"", "31", "null", "[\"DANGER\"]")) {
            assertRefused(file, good.replace(inputs, "\"inputs\":" + wrong + ","),
                    "inputs must be one of [BASIC, DANGER]: " + wrong);
        }
        assertRefused(file, good.replace("\"format\":5", "\"format\":4"), "inputs needs format 5");
    }

    @Test
    void trainerWithOtherInputsIsNotUsed() throws IOException {
        Path folder = createWith(5);
        Path file = folder.resolve("run.json");
        Files.writeString(file, Files.readString(file).replaceFirst("\"format\":\\d", "\"format\":5")
                .replace("\"gamesPerPlayer\"", "\"gameMinutes\":3,\"gamesPerPlayer\"")
                .replace("\"startingConnections\"", "\"inputs\":\"DANGER\",\"startingConnections\""));
        assertOpenFailsWithoutChanges(folder, "belongs to another run", "5 generations");
    }

    private static void assertRefused(Path file, String content, String reason) throws IOException {
        Files.writeString(file, content);
        String message = assertThrows(IOException.class, () -> RunFolder.open(file.getParent())).getMessage();
        assertTrue(message.contains("is damaged") && message.contains(reason), message);
        assertEquals(content, Files.readString(file));
    }

    private void assertStored(String start, String part, int connections, double nudge, int minutes)
            throws IOException {
        assertStored(start, part, new Evolution(InputSet.BASIC, connections, 0.1, 0.2, nudge), minutes);
    }

    private void assertStored(String start, String part, Evolution evolution, int minutes) throws IOException {
        Path folder;
        try (RunFolder run = RunFolder.create(root,
                new RunSettings("run", 1, 4, 3, minutes, 7, Worlds.RULES, evolution, Instant.EPOCH))) {
            folder = run.folder();
        }
        String json = Files.readString(folder.resolve("run.json"));
        assertTrue(json.startsWith(start) && json.contains(part), json);
        assertEquals(minutes != 3 || evolution.inputs() != InputSet.BASIC, json.contains("gameMinutes"), json);
        assertEquals(evolution.inputs() != InputSet.BASIC, json.contains("\"inputs\""), json);
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(evolution, run.settings().evolution());
            assertEquals(minutes, run.settings().gameMinutes());
        }
    }

    @Test
    void damagedTrainerFallsBackToBackup() throws IOException {
        Path folder = createWith(5);
        String backup = Files.readString(folder.resolve("trainer.json.bak"));
        cutInHalf(folder.resolve("trainer.json"));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved.subList(0, 4), run.history());
            assertEquals(backup, run.trainerJson().orElseThrow());
            assertTrue(run.warnings().getFirst().contains("trainer.json"), run.warnings().toString());
            trainer = Trainer.fromJson(backup);
            saved.removeLast();
            saveNext(run);
            // The damaged file must not replace the good backup.
            assertEquals(backup, Files.readString(folder.resolve("trainer.json.bak")));
            saveNext(run);
        }
        assertReopensWithEverything(folder, 6);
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
        Files.writeString(folder.resolve("trainer.json"), other.toJson());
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
            run.save(saved.get(3), continued.toJson());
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
                assertEquals(trainer.toJson(), run.trainerJson().orElseThrow());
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
        GenerationReport report = trainer.evolve((genome, random) -> random.nextDouble());
        GenerationRecord record = new GenerationRecord(report.generation(), report.best(), report.bestScore(),
                report.averageScore(), report.bestScore() / 3, report.species().size());
        saved.add(record);
        run.save(record, trainer.toJson());
    }

    private void assertReopensWithEverything(Path folder, int generations) throws IOException {
        assertEquals(generations, saved.size());
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved, run.history());
            assertEquals(generations, Trainer.fromJson(run.trainerJson().orElseThrow()).generation());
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
