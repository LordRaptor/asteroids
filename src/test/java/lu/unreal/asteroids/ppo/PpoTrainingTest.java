package lu.unreal.asteroids.ppo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.IntStream;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.ppo.PpoSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PpoTrainingTest {
    /** Games are short, so that many of them end in a round. */
    private static final PpoSetup SETUP = new PpoSetup(3, 4, 4, 2, Worlds.RULES);
    /** So many worlds that Omnius shares them out among the threads. */
    private static final PpoSettings SETTINGS = PpoTraining.settings(130).stepsPerRound(24)
            .policyLayers(List.of(8)).valueLayers(List.of(8)).epochs(2).build();
    private static final String[] SMALL = {"--worlds", "4", "--steps-per-round", "16", "--layers", "8",
            "--rounds-between-saves", "3", "--game-seconds", "5"};

    @TempDir
    private Path runs;

    @Test
    void theNumberOfThreadsDoesNotMatter() throws Exception {
        String one = train(1, PpoTraining.create(SETUP, SETTINGS), 5);
        assertEquals(one, train(4, PpoTraining.create(SETUP, SETTINGS), 5));
        PpoSetup other = new PpoSetup(4, 4, 4, 2, Worlds.RULES);
        assertNotEquals(one, train(1, PpoTraining.create(other, SETTINGS), 5));
    }

    @Test
    void stoppingAtASavePointDoesNotMatter() throws Exception {
        PpoTraining first = PpoTraining.create(SETUP, SETTINGS);
        String before = train(2, first, 2);
        String after = train(2, PpoTraining.resume(SETUP, first.toJson()), 3);
        assertEquals(train(2, PpoTraining.create(SETUP, SETTINGS), 5), before + after);
        // The games of a round in between are gone, so it can't go on there.
        assertThrows(IllegalArgumentException.class, () -> PpoTraining.resume(SETUP, midway()));
    }

    private static String midway() {
        PpoTraining training = PpoTraining.create(SETUP, SETTINGS);
        training.playRound();
        return training.toJson();
    }

    /** Returns everything that a number of rounds reported, and the policy after each. */
    private static String train(int threads, PpoTraining training, int rounds) throws Exception {
        try (ForkJoinPool pool = new ForkJoinPool(threads)) {
            return pool.submit(() -> {
                StringBuilder text = new StringBuilder();
                for (int i = 0; i < rounds; i++) {
                    PpoTraining.Round round = training.playRound();
                    text.append(round.report()).append(round.games().points).append(' ')
                            .append(round.games().finishedPoints).append(' ').append(round.games().shotsFired)
                            .append(training.policy().toJson());
                }
                return text.toString();
            }).get();
        }
    }

    @Test
    void theCommandWritesTheSameFilesAfterContinuing() throws IOException {
        command(0, "--train", "whole", "--rounds", "6", "--threads", "1");
        command(0, "--train", "parts", "--rounds", "2", "--threads", "3");
        // As after a crash: rounds and snapshots that are not part of the saved training.
        Files.writeString(runs.resolve("parts/log.csv"), "4,lost\n", java.nio.file.StandardOpenOption.APPEND);
        command(0, "--train", "parts", "--rounds", "6", "--threads", "2");
        assertEquals(files("whole"), files("parts"));
        assertEquals(7, Files.readAllLines(runs.resolve("whole/log.csv")).size());
        assertEquals(List.of(0, 1, 2, 3, 4, 5, 6), new PpoFolder(runs.resolve("whole")).snapshots());
    }

    private List<String> files(String name) throws IOException {
        List<String> all = new ArrayList<>();
        for (String file : List.of("run.json", "log.csv", "trainer.json", "snapshots/round-0000001.json",
                "snapshots/round-0000006.json")) {
            all.add(Files.readString(runs.resolve(name).resolve(file)));
        }
        return all;
    }

    @Test
    void settingsOfAnExistingTrainingCannotChange() {
        command(0, "--train", "run", "--rounds", "0");
        assertTrue(command(2, "--train", "run", "--seed", "8").contains("keeps its settings"));
        command(2, "--train", "run", "--worlds", "4");
        command(1, "--watch", "missing");
        command(2, "--round", "4");
    }

    /** Runs a command with small games and returns what it printed. */
    private String command(int expected, String... args) {
        List<String> all = new ArrayList<>(List.of(args));
        all.addAll(List.of("--runs-dir", runs.toString()));
        if (args[0].equals("--train") && !Files.exists(runs.resolve(args[1]))) {
            all.addAll(List.of(SMALL));
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        int code = PpoCommand.run(all.toArray(String[]::new), out, out);
        String text = bytes.toString(StandardCharsets.UTF_8);
        assertEquals(expected, code, text);
        return text;
    }

    @Test
    void snapshotsAreFrequentAtFirst() {
        List<Integer> due = IntStream.rangeClosed(0, 5000).filter(PpoFolder::isSnapshotDue).boxed().toList();
        assertEquals(List.of(0, 1, 2, 3), due.subList(0, 4));
        for (int i = 2; i < due.size(); i++) {
            int gap = due.get(i) - due.get(i - 1);
            assertTrue(gap >= due.get(i - 1) - due.get(i - 2) && gap <= 250);
        }
    }
}
