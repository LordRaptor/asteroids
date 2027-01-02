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
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.stream.Stream;
import lu.unreal.asteroids.Asteroids;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.ppo.Penalties;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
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
        assertEquals(1, Run.list(root).size());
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
        assertEquals(1, Run.list(root).size());
    }

    @Test
    void networksOfANewRunGrowAsAsked() throws IOException {
        String[] growth = {"--start-connections", "none", "--add-node", "0.25", "--add-connection", "1",
            "--weight-nudge", "0.75"};
        assertEquals(0, train("run", "--population", "10", "--games", "1", "--generations", "1", growth[0], growth[1],
                growth[2], growth[3], growth[4], growth[5], growth[6], growth[7]), err);
        assertTrue(out.contains("starting connections 0, new node 0.25, new connection 1.0, weight nudge 0.75"), out);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertEquals(new Evolution(Evolution.DEFAULT.inputs(), 0, 0.25, 1, 0.75), run.settings().evolution());
            assertEquals(0, run.history().getFirst().best().connections().size());
        }
        assertEquals(2, train("run", "--generations", "1", "--start-connections", "all"));
        assertEquals(2, train("run", "--generations", "1", "--add-node", "0.5"));
        assertEquals(2, train("run", "--generations", "1", "--add-connection", "0.5"));
        assertEquals(2, train("run", "--generations", "1", "--weight-nudge", "0.5"));
        assertTrue(err.contains("new connection 1.0"), err);
        assertEquals(0, train("run", "--generations", "1"), err);
        assertEquals(0, train("run", "--generations", "1", growth[0], growth[1], growth[2], growth[3], growth[4],
                growth[5], growth[6], growth[7]), err);
    }

    @Test
    void theInputsOfANewRunCanBeChosen() throws IOException {
        String[] shape = {"--population", "10", "--games", "1", "--generations", "1", "--start-connections", "all"};
        for (InputSet set : InputSet.values()) {
            String[] arguments = Arrays.copyOf(shape, shape.length + 2);
            arguments[shape.length] = "--inputs";
            arguments[shape.length + 1] = set.label();
            assertEquals(0, train(set.label(), arguments), err);
            assertTrue(out.contains("inputs " + set.label() + ","), out);
            try (RunFolder run = RunFolder.open(root.resolve(set.label()))) {
                assertEquals(set, run.settings().evolution().inputs());
                assertEquals(3 * (set.count() + 1), run.history().getFirst().best().connections().size());
            }
        }
        assertEquals(0, train("danger", "--generations", "1", "--start-connections", "96"), err);
        assertEquals(0, train("danger", "--generations", "1", "--inputs", "danger"), err);
        assertEquals(2, train("danger", "--generations", "1", "--inputs", "basic"));
        assertTrue(err.contains("inputs danger,"), err);
        assertEquals(2, train("danger", "--generations", "1", "--start-connections", "97"));
        assertEquals(0, train("danger", "--generations", "1"), "the run was closed: " + err);
    }

    @Test
    void aNewRunCanStartFromAPlayer() throws IOException {
        Path folder = OldRuns.copy(OldRuns.FORMAT_7, root);
        String[] small = {"--population", "10", "--games", "1", "--generations", "1", "--game-minutes", "1"};
        assertEquals(0, train("best", with(small, "--from", "limit-602")), err);
        assertTrue(out.contains("starting from generation 95 of limit-602,"), out);
        assertEquals(0, train("chosen", with(small, "--from", folder.toString(), "--from-generation", "400",
                "--inputs", "danger")), err);
        for (Path file : new Path[] {folder.resolve("run.json"), folder.resolve("history.jsonl")}) {
            Files.delete(file); // The new runs don't need it.
        }
        try (RunFolder run = RunFolder.open(root.resolve("best"))) {
            assertEquals(OldRuns.player(OldRuns.FORMAT_7, 95), run.settings().origin().orElseThrow());
            assertEquals(InputSet.BASIC, run.settings().evolution().inputs());
        }
        try (RunFolder run = RunFolder.open(root.resolve("chosen"))) {
            assertEquals(OldRuns.player(OldRuns.FORMAT_7, 400), run.settings().origin().orElseThrow());
            assertEquals(InputSet.DANGER, run.settings().evolution().inputs());
        }
        assertEquals(0, train("best", "--generations", "1"), err);
        assertEquals(0, train("best", "--generations", "1", "--from", "limit-602", "--from-generation", "95"), err);
        assertEquals(2, train("best", "--generations", "1", "--from", "limit-602", "--from-generation", "400"));
        assertTrue(err.contains("starting from generation 95 of limit-602"), err);
        assertEquals(2, train("best", "--generations", "1", "--from", "another"));
    }

    @Test
    void theSameCommandContinuesWithoutTheOrigin() throws IOException {
        Path source = Files.move(OldRuns.copy(OldRuns.FORMAT_7, root), root.resolve("limit-602"));
        String[] best = {"--population", "10", "--games", "1", "--generations", "1", "--game-minutes", "1", "--from",
                source.toString()};
        String[] chosen = with(best, "--from-generation", "95");
        assertEquals(0, train("run", best), err);
        for (String file : new String[] {"run.json", "history.jsonl"}) {
            Files.delete(source.resolve(file));
        }
        Files.delete(source);
        assertEquals(0, train("run", best), err);
        assertEquals(0, train("run", chosen), err);
        assertTrue(out.contains("Continuing after 2 generations"), out);
        assertEquals(2, train("run", with(best, "--from-generation", "400")));
        assertEquals(2, train("run", "--from", root.resolve("limit-603").toString()));
    }

    @Test
    void missingPlayersOfTheOriginAreMentioned() throws IOException {
        Path history = OldRuns.copy(OldRuns.FORMAT_7, root).resolve("history.jsonl");
        Files.writeString(history, Files.readString(history) + "{\n");
        assertEquals(0, train("run", "--population", "10", "--games", "1", "--generations", "1", "--game-minutes", "1",
                "--from", "limit-602"), err);
        assertTrue(err.contains("Some players of this run can't be read") && err.contains("line 4"), err);
    }

    @Test
    void impossibleOriginsAreRefused() throws IOException {
        OldRuns.copy(OldRuns.FORMAT_8, root);
        assertEquals(1, train("run", "--from", "nobody"));
        assertTrue(err.contains("no run named nobody"), err);
        assertEquals(1, train("run", "--from", "tough-607", "--from-generation", "3"));
        assertTrue(err.contains("no generation 3") && err.contains("500"), err);
        assertEquals(2, train("run", "--from", "tough-607", "--inputs", "basic"));
        assertTrue(err.contains("Choose the inputs toughness"), err);
        assertUsage("--train", "run", "--from-generation", "3");
        assertUsage("--train", "run", "--from", "tough-607", "--from-generation", "-1");
        assertUsage("--train", "run", "--from", "tough-607", "--start-connections", "6");
        assertEquals(1, Run.list(root).size());
    }

    private static String[] with(String[] options, String... more) {
        return Stream.concat(Stream.of(options), Stream.of(more)).toArray(String[]::new);
    }

    @Test
    void aNewRunKeepsTheLengthOfItsGames() throws IOException {
        assertEquals(0, train("run", "--population", "10", "--games", "1", "--generations", "1", "--game-minutes", "1"),
                err);
        assertTrue(out.contains("minutes of a game 1,"), out);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertEquals(1, run.settings().gameMinutes());
        }
        assertEquals(0, train("run", "--generations", "1"), err);
        assertEquals(0, train("run", "--generations", "1", "--game-minutes", "1"), err);
        assertEquals(2, train("run", "--generations", "1", "--game-minutes", "3"));
        assertTrue(err.contains("minutes of a game 1,"), err);
        assertEquals(0, run("--evaluate", "run", "--runs-dir", root.toString()), err);
        assertTrue(out.contains("at most 1 minute, as in this run"), out);
        assertTrue(out.contains("at most 3 minutes, to compare"), out);
    }

    @Test
    void aNewRunCanHaveRisingStartLevels() throws IOException {
        assertEquals(0, train("run", "--population", "10", "--games", "2", "--generations", "2", "--game-minutes", "1",
                "--rising-levels", "on"), err);
        assertTrue(out.contains("weight nudge 0.6, rising start levels,"), out);
        assertTrue(out.contains("seconds  start level  score from there"), out);
        assertTrue(out.contains("Best player so far in games from level 1: "), out);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertTrue(run.settings().risingStartLevels());
        }
        assertEquals(0, train("run", "--generations", "1"), err);
        assertTrue(out.contains("The next games start at levels 1 to "), out);
        assertEquals(0, train("run", "--generations", "1", "--rising-levels", "on"), err);
        assertEquals(2, train("run", "--generations", "1", "--rising-levels", "off"));
        assertEquals(0, train("other", "--population", "10", "--games", "1", "--generations", "1", "--rising-levels",
                "off"), err);
        assertFalse(out.contains("start level"), out);
        assertEquals(2, train("other", "--generations", "1", "--rising-levels", "on"));
    }

    @Test
    void aNewRunCanRewardAiming() throws IOException {
        assertEquals(0, train("run", "--population", "10", "--games", "1", "--generations", "1", "--hit-rate-power",
                "1.5"), err);
        assertTrue(out.contains("hit rate power 1.5"), out);
        assertTrue(out.contains("fitness is not points"), out);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertEquals(HitRateReward.ofPower(1.5), run.settings().evolution().hitRateReward());
        }
        assertEquals(0, train("run", "--generations", "1"), err);
        assertTrue(out.contains("fitness is not points"), out);
        assertEquals(0, train("run", "--generations", "1", "--hit-rate-power", "1.5"), err);
        assertEquals(2, train("run", "--generations", "1", "--hit-rate-power", "0"));
        assertEquals(0, train("other", "--population", "10", "--games", "1", "--generations", "1"), err);
        assertFalse(out.contains("hit rate"), out);
        assertEquals(2, train("other", "--generations", "1", "--hit-rate-power", "1"));
    }

    @Test
    void aNewRunCanChooseItsBestPlayersMoreCarefully() throws IOException {
        assertEquals(0, train("run", "--population", "10", "--games", "2", "--generations", "1", "--game-minutes", "1",
                "--extra-games-for", "4", "--same-games", "on", "--survivors", "3"), err);
        assertTrue(out.contains("survivors per species 3,"), out);
        assertTrue(out.contains("extra games for the best 4, same games in every generation,"), out);
        assertTrue(out.contains("The best fitness is the average of the best player's 12 games, also the extra ones"), out);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertEquals(new Selection(4, true, 3), run.settings().evolution().selection());
        }
        assertEquals(0, train("run", "--generations", "1"), err);
        assertEquals(0, train("run", "--generations", "1", "--extra-games-for", "4", "--same-games", "on",
                "--survivors", "3"), err);
        assertEquals(2, train("run", "--generations", "1", "--extra-games-for", "0"));
        assertEquals(2, train("run", "--generations", "1", "--same-games", "off"));
        assertEquals(2, train("run", "--generations", "1", "--survivors", "1"));
        assertTrue(err.contains("same games in every generation"), err);
        assertEquals(0, train("other", "--population", "10", "--games", "1", "--generations", "1",
                "--extra-games-for", "0", "--same-games", "off"), err);
        assertFalse(out.contains("extra games") || out.contains("same games") || out.contains("The best fitness"),
                out);
        assertUsage("--train", "x", "--extra-games-for", "1");
        assertUsage("--train", "x", "--population", "10", "--extra-games-for", "11");
        assertTrue(err.contains("--extra-games-for") && err.contains(": 11"), err);
        assertUsage("--train", "x", "--extra-games-for", "-1");
        assertUsage("--train", "x", "--same-games", "yes");
        assertUsage("--train", "x", "--survivors", "11");
        assertUsage("--evaluate", "x", "--same-games", "on");
    }

    @Test
    void aNewRunCanStartWithRandomConnections() throws IOException {
        assertEquals(0, train("run", "--population", "10", "--games", "1", "--generations", "1", "--start-connections",
                "6"), err);
        assertTrue(out.contains("starting connections 6,"), out);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertEquals(6, run.settings().evolution().startingConnections());
            assertEquals(6, run.history().getFirst().best().connections().size());
        }
        assertEquals(0, train("run", "--generations", "1", "--start-connections", "6"), err);
        assertEquals(2, train("run", "--generations", "1", "--start-connections", "7"));
        assertEquals(2, train("run", "--generations", "1", "--start-connections", "none"));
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
        assertUsage("--train", "x", "--add-node", "1.1");
        assertUsage("--train", "x", "--add-connection", "NaN");
        assertUsage("--train", "x", "--add-connection", "x");
        assertUsage("--train", "x", "--weight-nudge", "5.1");
        assertUsage("--train", "x", "--hit-rate-power", "3.1");
        assertUsage("--train", "x", "--hit-rate-power", "on");
        assertUsage("--evaluate", "x", "--hit-rate-power", "1");
        assertUsage("--train", "x", "--start-connections", "some");
        assertUsage("--train", "x", "--start-connections", "-1");
        assertUsage("--train", "x", "--start-connections",
                String.valueOf(Evolution.allConnections(Evolution.DEFAULT.inputs()) + 1));
        assertUsage("--train", "x", "--start-connections", "none", "--add-connection", "0");
        assertUsage("--train", "x", "--game-minutes", "0");
        assertUsage("--train", "x", "--game-minutes", "61");
        assertUsage("--train", "x", "--game-minutes", "2.5");
        assertUsage("--train", "x", "--rising-levels", "yes");
        assertUsage("--train", "x", "--rising-levels", "on", "--games", "1");
        assertUsage("--train", "x", "--inputs", "DANGER");
        assertTrue(err.contains("must be one of basic, danger, toughness, health: DANGER"), err);
        assertTrue(err.contains("[--inputs basic|danger|toughness|health]"), err);
        assertUsage("--train", "x", "--inputs", "basic", "--start-connections", "88");
        assertUsage("--evaluate", "x", "--inputs", "danger");
        assertUsage("--evaluate", "x", "--rising-levels", "on");
        assertUsage("--evaluate", "x", "--game-minutes", "10");
        assertUsage("--evaluate", "x", "--add-node", "0.1");
        assertUsage("--train", "x", "--seed", "1", "--seed", "2");
        assertUsage("--train", "x", "--evaluate", "x");
        assertUsage("--train", " ");
        assertUsage("--evaluate", "x", "--seed", "1");
        assertUsage("--seed", "1");
        assertUsage("x", "--train");
    }

    @Test
    void aNewRunCanBeAboutSurvival() throws IOException {
        assertEquals(0, train("run", "--population", "10", "--games", "1", "--generations", "1", "--mode", "survival"),
                err);
        assertTrue(out.contains("mode survival,"), out);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertEquals(GameMode.SURVIVAL, run.settings().mode());
            assertEquals(RunSettings.defaultGameMinutes(GameMode.SURVIVAL), run.settings().gameMinutes());
        }
        assertEquals(0, train("run", "--generations", "1"), err);
        assertEquals(2, train("run", "--generations", "1", "--mode", "levels"));
        assertTrue(err.contains("mode survival,"), err);
        assertUsage("--train", "x", "--mode", "endless");
        assertUsage("--train", "x", "--mode", "survival", "--rising-levels", "on");
        assertEquals(1, Run.list(root).size());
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
        assertTrue(out.contains("at most 3 minutes, to compare"), out);
        assertFalse(out.contains("as in this run"), out);
        GenerationRecord champion;
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            champion = PlayerRecord.champion(run.history()).orElseThrow();
        }
        double points = 0;
        for (int game = 0; game < Seeds.EVALUATION_GAMES; game++) {
            points += TrainingGame.play(Seeds.evaluation(game), Worlds.RULES,
                    new BrainPlayer(champion.best(), Evolution.DEFAULT.inputs()),
                    3 * 60 * 60, () -> false).score();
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
        assertEquals(2, Run.list(root).size());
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
        assertEquals(1, Run.list(root.resolve("runs")).getFirst().finished());
    }

    @Test
    @Timeout(60)
    void stopsWhenTheTimeIsOver() throws IOException {
        AtomicLong seconds = new AtomicLong();
        create("run", 7);
        // The clock is read at the start and after each generation, and is 25 seconds later every time.
        assertEquals(0, run(() -> seconds.addAndGet(25) * 1_000_000_000L,
                "--train", "run", "--minutes", "1", "--runs-dir", root.toString()), err);
        assertEquals(3, Run.list(root).getFirst().finished());
    }

    @Test
    void stoppingFromOutsideSavesTheRun() throws Exception {
        create("run", 7);
        String output = exitWhileTraining();
        assertTrue(output.contains("The run can be continued"), output);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertTrue(run.nextGeneration() >= 1);
            assertEquals(List.of(), run.warnings());
        }
    }

    @Test
    void stoppingSaysWhenNothingCouldBeSaved() throws Exception {
        create("run", 7);
        // A folder with the name of the file makes every attempt to save fail.
        Path obstacle = Files.createDirectory(root.resolve("run").resolve("trainer.json.tmp"));
        String output = exitWhileTraining();
        assertFalse(output.contains("The run can be continued"), output);
        assertTrue(output.contains("could not be saved"), output);
        Files.delete(obstacle);
        assertEquals(0, train("run", "--generations", "1"), err);
    }

    private String exitWhileTraining() throws Exception {
        Path log = root.resolve("output.txt");
        Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), ExitWhileTraining.class.getName(), root.toString(),
                root.resolve("run").toString()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertTrue(process.waitFor(60, TimeUnit.SECONDS));
        } finally {
            process.destroyForcibly();
        }
        assertEquals(3, process.exitValue());
        return Files.readString(log);
    }

    private void create(String name, long seed) throws IOException {
        RunFolder.create(root, settings(name, seed)).close();
    }

    private static RunSettings settings(String name, long seed) {
        return new RunSettings(name, seed, 10, 1, 3, World.RULES_VERSION, Worlds.RULES, Evolution.DEFAULT,
                Instant.now());
    }

    private void assertUsage(String... args) {
        List<String> all = new ArrayList<>(List.of(args));
        if (args.length % 2 == 0 && args[0].equals("--train")) {
            // Whatever is not refused must not end up in the usual folder.
            all.addAll(List.of("--runs-dir", root.toString()));
        }
        assertEquals(2, run(all.toArray(String[]::new)), String.join(" ", args));
        assertTrue(err.contains("Usage"), err);
        assertEquals("", out);
    }

    @Test
    void testsHaveAHomeOfTheirOwn() {
        assertTrue(RunFolder.defaultRoot().toString().contains("test-home"), RunFolder.defaultRoot().toString());
    }

    private int train(String name, String... options) {
        List<String> args = new ArrayList<>(List.of("--train", name, "--runs-dir", root.toString()));
        args.addAll(List.of(options));
        return run(args.toArray(String[]::new));
    }

    private int run(String... args) {
        return run(System::nanoTime, args);
    }

    private int run(LongSupplier clock, String... args) {
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        int code = TrainCommand.run(args, new PrintStream(outBytes, true, StandardCharsets.UTF_8),
                new PrintStream(errBytes, true, StandardCharsets.UTF_8), clock);
        out = outBytes.toString(StandardCharsets.UTF_8);
        err = errBytes.toString(StandardCharsets.UTF_8);
        return code;
    }

    private static final String[] SMALL_PPO = {"--method", "ppo", "--worlds", "4", "--steps-per-round", "16",
        "--layers", "8", "--minibatches", "4", "--rounds-between-saves", "3", "--game-minutes", "1", "--seed", "5"};

    private int trainPpo(String name, String... more) {
        return train(name, Stream.of(SMALL_PPO, more).flatMap(Stream::of).toArray(String[]::new));
    }

    @Test
    void ppoTrainsUpToASaveAndContinues() throws IOException {
        assertEquals(0, trainPpo("run", "--rounds", "2"), err);
        assertTrue(out.contains("Training goes on to round 3"), out);
        assertTrue(out.lines().anyMatch(line -> line.strip().startsWith("0 ")), out);
        assertTrue(out.lines().anyMatch(line -> line.strip().equals("3  saved")), out);
        assertTrue(out.contains("Best player so far: round "), out);
        // An existing run knows its method.
        assertEquals(0, train("run", "--rounds", "3", "--seed", "5"), err);
        assertTrue(out.contains("Continuing after 3 rounds"), out);
        assertFalse(out.contains("goes on to round"), out);
        assertEquals(6, Run.list(root).getFirst().finished());
        assertEquals(2, train("run", "--rounds", "3", "--discount", "0.5"));
        assertTrue(err.contains("discount 0.995"), err);
        assertEquals(2, train("run", "--method", "neat"));
        assertTrue(err.contains("trains with ppo"), err);
        assertEquals(1, Run.list(root).size());
    }

    @Test
    void optionsOfTheOtherMethodAreRefused() throws IOException {
        for (String option : List.of("--population", "--rising-levels", "--hit-rate-power", "--extra-games-for",
                "--from", "--generations")) {
            assertEquals(2, trainPpo("run", option, "1"), option);
            assertTrue(err.contains(option + " can't be used with --method ppo"), err);
        }
        assertEquals(2, train("run", "--layers", "8"));
        assertTrue(err.contains("--layers can't be used with --method neat"), err);
        assertEquals(2, train("run", "--method", "dream"));
        assertEquals(2, trainPpo("run", "--epochs", "0"));
        assertTrue(err.contains("from 1 to 100"), err);
        assertEquals(2, trainPpo("run", "--learning-rate", "x"));
        assertEquals(2, trainPpo("run", "--ship-loss-penalty", "10001"));
        assertTrue(err.contains("from 0 to 10000"), err);
        assertEquals(List.of(), Run.list(root));
    }

    @Test
    void ppoCanHavePenalties() throws IOException {
        assertEquals(0, trainPpo("run", "--rounds", "1", "--ship-loss-penalty", "300", "--turn-change-penalty", "4"),
                err);
        assertTrue(out.contains("only for learning: for a lost ship 300"), out);
        try (Run run = Run.open(root.resolve("run"), 1)) {
            assertEquals(new Penalties(300, 4, Penalties.USUAL_AFTER_ROUND),
                    ((PpoRun) run).settings().penalties());
        }
        assertEquals(2, trainPpo("run", "--rounds", "1", "--penalties-from-round", "7"), "it is another training");
        assertEquals(0, trainPpo("early", "--rounds", "1", "--turn-change-penalty", "4", "--penalties-from-round",
                "0"), err);
        assertTrue(out.contains("penalties count after round 0"), out);
        try (Run run = Run.open(root.resolve("early"), 1)) {
            assertEquals(new Penalties(0, 4, 0), ((PpoRun) run).settings().penalties());
        }
    }

    @Test
    void ppoCanHaveAPenaltyForCloseness() throws IOException {
        assertEquals(0, trainPpo("run", "--rounds", "1", "--closeness-penalty", "300"), err);
        assertTrue(out.contains("touching an asteroid 300, which falls to 0 at a distance of "
                + Penalties.USUAL_DISTANCE), out);
        assertEquals(0, trainPpo("run", "--rounds", "1", "--closeness-penalty", "300"), "the same settings");
        assertEquals(2, trainPpo("run", "--rounds", "1", "--closeness-distance", "50"), "it is another training");
        assertEquals(0, trainPpo("far", "--rounds", "1", "--closeness-penalty", "300", "--closeness-distance", "150",
                "--penalties-from-round", "0"), err);
        try (Run run = Run.open(root.resolve("far"), 1)) {
            assertEquals(new Penalties(0, 0, 300, 150, 0), ((PpoRun) run).settings().penalties());
        }
        assertEquals(2, trainPpo("wrong", "--closeness-penalty", "1", "--closeness-distance", "0"));
        assertTrue(err.contains("from " + Penalties.SHORTEST_DISTANCE + " to "), err);
        assertEquals(2, trainPpo("wrong", "--closeness-distance", String.valueOf(Penalties.SHORTEST_DISTANCE - 1)),
                "refused without the penalty too, as in the window");
    }

    @Test
    void ppoPlayersCanBeEvaluated() {
        assertEquals(0, trainPpo("run", "--rounds", "3"), err);
        assertEquals(0, run("--evaluate", "run", "--runs-dir", root.toString()), err);
        assertTrue(out.contains("Best, from round "), out);
    }
}
