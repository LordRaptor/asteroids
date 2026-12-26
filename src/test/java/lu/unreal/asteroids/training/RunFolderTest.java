package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.BrainKind;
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
            new RunSettings("first try", Long.MIN_VALUE + 1, 4, 3, 7, Worlds.rulesWith("ship.thrust = 123.456"),
                    Instant.parse("2026-12-26T10:15:30.123456789Z"));

    @TempDir
    private Path root;
    private Trainer trainer;
    private final List<GenerationRecord> saved = new ArrayList<>();

    @BeforeEach
    void createTrainer() {
        trainer = Trainer.create(Neat.create(Settings.builder(2, 1, BrainKind.withoutMemory()).build(),
                SETTINGS.seed()), TrainerSettings.builder().populationSize(4).build());
    }

    @Test
    void keepsEveryGeneration() throws IOException {
        Path folder = createWith(50);
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(SETTINGS, run.settings());
            assertEquals(saved, run.history());
            assertEquals(trainer.toJson(), run.trainerJson().orElseThrow());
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
    void damagedTrainerFallsBackToBackup() throws IOException {
        Path folder = createWith(5);
        String backup = Files.readString(folder.resolve("trainer.json.bak"));
        cutInHalf(folder.resolve("trainer.json"));
        try (RunFolder run = RunFolder.open(folder)) {
            assertEquals(saved.subList(0, 4), run.history());
            assertEquals(backup, run.trainerJson().orElseThrow());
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
    void damagedHistoryIsReportedNotRepaired() throws IOException {
        Path folder = createWith(5);
        Path history = folder.resolve("history.jsonl");
        List<String> lines = new ArrayList<>(Files.readAllLines(history));
        lines.set(2, lines.get(2).substring(10));
        Files.write(history, lines);
        assertOpenFailsWithoutChanges(folder, "history.jsonl", "line 3");
    }

    @Test
    void missingRecordIsReported() throws IOException {
        Path folder = createWith(5);
        Path history = folder.resolve("history.jsonl");
        List<String> lines = new ArrayList<>(Files.readAllLines(history));
        lines.remove(1);
        Files.write(history, lines);
        assertOpenFailsWithoutChanges(folder, "history.jsonl", "line 2");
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
        Files.writeString(file, good.replaceFirst("\"format\": *1", "\"format\": 2"));
        assertOpenFailsWithoutChanges(folder, "run.json", "newer version");
        cutInHalf(file);
        assertOpenFailsWithoutChanges(folder, "run.json", "damaged");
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
            for (Path file : files.toList()) {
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
