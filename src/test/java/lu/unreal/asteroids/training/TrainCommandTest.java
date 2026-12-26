package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import lu.unreal.asteroids.Asteroids;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrainCommandTest {
    @TempDir
    private Path root;
    private String out;
    private String err;

    @Test
    void trainsThenContinues() throws IOException {
        assertEquals(0, train("a/b", "--seed", "7", "--population", "10", "--games", "1", "--generations", "2"), err);
        assertTrue(out.contains("New run"), out);
        assertTrue(out.lines().anyMatch(line -> line.strip().startsWith("0 ")), out);
        assertEquals(0, train("a/b", "--generations", "2"), err);
        assertTrue(out.contains("Continuing"), out);
        assertEquals(1, RunFolder.list(root).size());
        try (RunFolder run = RunFolder.open(root.resolve("a_b"))) {
            assertEquals(4, run.history().size());
            assertEquals(new RunSettings("a/b", 7, 10, 1, World.RULES_VERSION, Rules.standard(), run.settings().created()),
                    run.settings());
        }
    }

    @Test
    void rejectsOtherSettingsForAnExistingRun() throws IOException {
        create("run", 7);
        assertEquals(2, train("run", "--seed", "8", "--generations", "1"));
        assertTrue(err.contains("seed 7"), err);
        assertEquals(2, train("run", "--population", "11", "--generations", "1"));
        assertEquals(2, train("run", "--games", "2", "--generations", "1"));
        assertEquals(0, train("run", "--seed", "7", "--population", "10", "--games", "1", "--generations", "1"), err);
        assertEquals(1, RunFolder.list(root).size());
    }

    @Test
    void unknownOptionShowsUsage() {
        assertUsage("--train", "x", "--speed", "3");
        assertUsage("--train");
        assertUsage("--train", "--seed", "3");
        assertUsage("--train", "x", "--seed");
        assertUsage("--train", "x", "--seed", "abc");
        assertUsage("--train", "x", "--population", "1");
        assertUsage("--train", "x", "--generations", "0");
        assertUsage("--train", "x", "--threads", "0");
        assertUsage("--train", "x", "--seed", "1", "--seed", "2");
        assertUsage("--train", "x", "--evaluate", "x");
        assertUsage("--train", " ");
        assertUsage("--evaluate", "x", "--seed", "1");
        assertUsage("--seed", "1");
        assertUsage("x", "--train");
    }

    @Test
    void evaluatesTheChampion() throws IOException {
        create("run", 7);
        assertEquals(1, run("--evaluate", "run", "--runs-dir", root.toString()));
        assertTrue(err.contains("no finished generation"), err);
        assertEquals(0, train("run", "--generations", "2"), err);
        assertEquals(0, run("--evaluate", "run", "--runs-dir", root.toString()), err);
        assertTrue(out.contains("SpinAndFire"), out);
        assertTrue(out.contains("Hit rate"), out);
        GenerationRecord champion;
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            champion = GenerationRecord.champion(run.history()).orElseThrow();
        }
        double points = 0;
        for (int game = 0; game < Seeds.EVALUATION_GAMES; game++) {
            points += TrainingGame.play(Seeds.evaluation(game), Worlds.RULES, new BrainPlayer(champion.best()),
                    () -> false).score();
        }
        assertTrue(out.contains(String.format(Locale.ROOT, "%.1f", points / Seeds.EVALUATION_GAMES)), out);
        assertEquals(1, run("--evaluate", "other", "--runs-dir", root.toString()));
        assertTrue(err.contains("no run named"), err);
    }

    @Test
    void openRunIsReported() throws IOException {
        try (RunFolder run = RunFolder.create(root, settings("run", 7))) {
            assertEquals(1, train("run", "--generations", "1"));
            assertTrue(err.contains("already open"), err);
            assertEquals(0, run.history().size());
        }
    }

    @Test
    void damagedRunIsNotReplacedByANewOne() throws IOException {
        create("run", 7);
        Files.writeString(root.resolve("run").resolve("run.json"), "{");
        assertEquals(1, train("run", "--generations", "1"));
        assertTrue(err.contains("damaged"), err);
        assertFalse(Files.exists(root.resolve("run 2")));
    }

    @Test
    void changedRulesOnlyWarn() throws IOException {
        create("run", 7);
        Path file = root.resolve("run").resolve("run.json");
        Files.writeString(file, Files.readString(file)
                .replace("\"rulesVersion\":" + World.RULES_VERSION, "\"rulesVersion\":0"));
        assertEquals(0, train("run", "--generations", "1"), err);
        assertTrue(err.contains("rules of the game have changed"), err);
    }

    @Test
    void sameNamesAreToldApartByTheirFolder() throws IOException {
        create("run", 1);
        create("run", 2);
        assertEquals(0, train("run 2", "--seed", "2", "--generations", "1"), err);
        assertEquals(0, train("run", "--seed", "1", "--generations", "1"), err);
        assertEquals(2, RunFolder.list(root).size());
    }

    @Test
    void worksWithoutADisplay() throws Exception {
        Path log = root.resolve("output.txt");
        List<String> command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Djava.awt.headless=true", "-Xlog:class+load:stdout", "-cp", System.getProperty("java.class.path"),
                Asteroids.class.getName(), "--train", "run", "--population", "10", "--games", "1", "--generations",
                "1", "--runs-dir", root.resolve("runs").toString()));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(60, TimeUnit.SECONDS));
        } finally {
            process.destroyForcibly();
        }
        String output = Files.readString(log);
        assertEquals(0, process.exitValue(), output);
        assertTrue(output.contains(TrainingRun.class.getName()), "classes were not logged");
        List<String> window = output.lines()
                .filter(line -> line.contains(" java.awt.") || line.contains(" javax.swing.")).toList();
        assertEquals(List.of(), window);
        assertEquals(1, RunFolder.list(root.resolve("runs")).getFirst().generations());
    }

    private void create(String name, long seed) throws IOException {
        RunFolder.create(root, settings(name, seed)).close();
    }

    private static RunSettings settings(String name, long seed) {
        return new RunSettings(name, seed, 10, 1, World.RULES_VERSION, Worlds.RULES, Instant.now());
    }

    private void assertUsage(String... args) {
        List<String> all = new ArrayList<>(List.of(args));
        assertEquals(2, run(all.toArray(String[]::new)), String.join(" ", args));
        assertTrue(err.contains("Usage"), err);
        assertEquals("", out);
    }

    private int train(String name, String... options) {
        List<String> args = new ArrayList<>(List.of("--train", name, "--runs-dir", root.toString()));
        args.addAll(List.of(options));
        return run(args.toArray(String[]::new));
    }

    private int run(String... args) {
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        int code = TrainCommand.run(args, new PrintStream(outBytes, true, StandardCharsets.UTF_8),
                new PrintStream(errBytes, true, StandardCharsets.UTF_8));
        out = outBytes.toString(StandardCharsets.UTF_8);
        err = errBytes.toString(StandardCharsets.UTF_8);
        return code;
    }
}
