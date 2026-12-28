package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TrainingRunTest {
    private static final int SHORT_GAMES = 900;
    private static final BooleanSupplier NEVER = () -> false;

    @TempDir
    private Path root;

    @Test
    void threadsDoNotChangeResults() throws IOException {
        List<GenerationRecord> one = trainWithoutStopping("one", 1);
        assertEquals(5, one.size());
        assertEquals(one, trainWithoutStopping("four", 4));
        assertEquals(trainerOf("one"), trainerOf("four"));
        assertNotEquals(one.get(0).best(), one.get(4).best());
    }

    @Test
    void changingTheThreadsDoesNotChangeResults() throws Exception {
        List<GenerationRecord> expected = trainWithoutStopping("whole", 4);
        String name = "run with other threads";
        try (TrainingRun run = create(name, 1)) {
            train(run, 1);
            assertEquals(1, threadsOf(name));
            run.setThreads(5);
            assertEquals(5, run.threads());
            train(run, 2);
            assertEquals(5, threadsOf(name));
            run.setThreads(2);
            train(run, 2);
            for (int i = 0; i < 500 && threadsOf(name) > 2; i++) {
                Thread.sleep(10);
            }
            assertEquals(2, threadsOf(name));
            assertEquals(expected, run.history());
        }
    }

    @Test
    void continuingEqualsNeverStopping() throws IOException {
        List<GenerationRecord> expected = trainWithoutStopping("whole", 4);
        try (TrainingRun run = create("parts", 4)) {
            train(run, 2);
        }
        try (TrainingRun run = open("parts", 3)) {
            assertEquals(expected.subList(0, 2), run.history());
            train(run, 3);
            assertEquals(expected, run.history());
        }
        assertEquals(trainerOf("whole"), trainerOf("parts"));
    }

    @Test
    void continuingWithToughnessEqualsNeverStopping() throws IOException {
        List<GenerationRecord> expected;
        try (TrainingRun run = createWithToughness("whole", 1)) {
            train(run, 4);
            expected = run.history();
        }
        try (TrainingRun run = createWithToughness("parts", 2)) {
            train(run, 2);
        }
        try (TrainingRun run = open("parts", 1)) {
            assertEquals(InputSet.TOUGHNESS, run.settings().evolution().inputs());
            train(run, 2);
            assertEquals(expected, run.history());
        }
        assertEquals(trainerOf("whole"), trainerOf("parts"));
    }

    private TrainingRun createWithToughness(String name, int threads) throws IOException {
        // All connections, so that the networks use the new inputs from the start.
        Evolution evolution = new Evolution(InputSet.TOUGHNESS, Evolution.allConnections(InputSet.TOUGHNESS), 0.1, 0.2,
                0.6);
        RunSettings settings = new RunSettings(name, 42, 20, 2, 3, GameMode.LEVELS, false, World.RULES_VERSION,
                Worlds.armouredRules(), evolution, Instant.now());
        return TrainingRun.create(root, settings, threads, SHORT_GAMES, new FileOperations());
    }

    @Test
    void cancelledGenerationIsRepeatedTheSame() throws IOException {
        List<GenerationRecord> expected = trainWithoutStopping("whole", 4);
        try (TrainingRun run = create("parts", 4)) {
            train(run, 2);
            String saved = trainerOf("parts");
            AtomicInteger questions = new AtomicInteger();
            assertThrows(CancellationException.class,
                    () -> run.trainGeneration(() -> questions.incrementAndGet() > 20));
            assertEquals(expected.subList(0, 2), run.history());
            assertEquals(saved, trainerOf("parts"));
        }
        try (TrainingRun run = open("parts", 4)) {
            train(run, 1);
            // Also while the best player plays the test games.
            assertThrows(CancellationException.class,
                    () -> run.trainGeneration(() -> run.finishedGames() == run.gamesPerGeneration()));
            assertEquals(0, run.finishedGames());
            // Without closing it in between.
            train(run, 2);
            assertEquals(expected, run.history());
        }
        assertEquals(trainerOf("whole"), trainerOf("parts"));
    }

    @Test
    void oneCancelledGameStopsTheOthers() throws IOException {
        try (TrainingRun run = create("run", 2)) {
            AtomicInteger questions = new AtomicInteger();
            assertThrows(CancellationException.class,
                    () -> run.trainGeneration(() -> questions.incrementAndGet() == 1));
            assertTrue(questions.get() < 10, "asked " + questions.get() + " times");
        }
    }

    @Test
    void interruptingCancels() throws IOException {
        try (TrainingRun run = create("run", 2)) {
            Thread.currentThread().interrupt();
            assertThrows(CancellationException.class, () -> run.trainGeneration(NEVER));
            assertTrue(Thread.interrupted());
            train(run, 1);
        }
    }

    @Test
    void closingEndsTheThreads() throws Exception {
        String name = "threads of this test";
        try (TrainingRun run = create(name, 3)) {
            train(run, 1);
            assertEquals(3, threadsOf(name));
        }
        for (int i = 0; i < 500 && threadsOf(name) > 0; i++) {
            Thread.sleep(10);
        }
        assertEquals(0, threadsOf(name));
    }

    private static long threadsOf(String run) {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().contains(run)).count();
    }

    @Test
    void lostHistoryDoesNotChangeTheResults() throws IOException {
        List<GenerationRecord> expected = trainWithoutStopping("whole", 4);
        try (TrainingRun run = create("parts", 4)) {
            train(run, 3);
        }
        Files.delete(root.resolve("parts").resolve("history.jsonl"));
        try (TrainingRun run = open("parts", 4)) {
            assertEquals(3, run.nextGeneration());
            assertEquals(1, run.warnings().size());
            train(run, 2);
            assertEquals(expected.subList(3, 5), run.history());
        }
        assertEquals(trainerOf("whole"), trainerOf("parts"));
    }

    @Test
    void championIsChosenByTestScore() throws IOException {
        List<GenerationRecord> history = trainWithoutStopping("run", 4);
        GenerationRecord any = history.getFirst();
        GenerationRecord lucky = new GenerationRecord(0, any.best(), 900, 80, 100, 1);
        GenerationRecord good = new GenerationRecord(1, any.best(), 500, 80, 200, 1);
        GenerationRecord tie = new GenerationRecord(2, any.best(), 999, 80, 200, 1);
        assertEquals(good, GenerationRecord.champion(List.of(lucky, good, tie)).orElseThrow());
        assertTrue(GenerationRecord.champion(List.of()).isEmpty());
        try (TrainingRun run = open("run", 1)) {
            assertEquals(GenerationRecord.champion(history), run.champion());
        }
    }

    @Test
    void scoresAreTheAveragesOfTheGamesOfTheBest() throws IOException {
        // Rules that differ from the standard ones, to see that the run uses its own.
        Rules rules = Worlds.rulesWith("asteroids.large.points = 7777", "weapons.basic.cooldownSeconds = 0.1",
                "ship.startShieldSeconds = 3600");
        RunSettings settings = new RunSettings("full", 11, 10, 2, 1, World.RULES_VERSION, rules, Evolution.DEFAULT,
                Instant.now());
        int steps = 60 * 60;
        try (TrainingRun run = TrainingRun.create(root, settings, 4)) {
            run.trainGeneration(NEVER);
        }
        try (TrainingRun run = TrainingRun.open(root.resolve("full"), 4)) {
            assertEquals(rules, run.settings().rules());
            assertTrue(run.balanceChanged());
            assertFalse(run.rulesChanged());
            GenerationRecord record = run.trainGeneration(NEVER);
            BrainPlayer player = new BrainPlayer(record.best(), Evolution.DEFAULT.inputs());
            GameResult first = TrainingGame.play(Seeds.training(11, 1, 0), rules, player, steps, NEVER);
            GameResult second = TrainingGame.play(Seeds.training(11, 1, 1), rules, player, steps, NEVER);
            assertEquals(60, Math.max(first.seconds(), second.seconds()), 1e-6, "no game reached the limit");
            assertEquals((first.fitness() + second.fitness()) / 2, record.bestFitness());
            assertTrue(record.averageFitness() <= record.bestFitness());
            double points = 0;
            for (int game = 0; game < Seeds.TEST_GAMES; game++) {
                points += TrainingGame.play(Seeds.test(game), rules, player, steps, NEVER).score();
            }
            assertEquals(points / Seeds.TEST_GAMES, record.testScore());
            // A replay repeats the first training game.
            assertEquals(first, TrainingGame.play(Seeds.training(11, 1, 0), rules,
                    new BrainPlayer(record.best(), Evolution.DEFAULT.inputs()),
                    steps, NEVER));
        }
    }

    /** Nobody loses the ship, so every game reaches its time limit and the start level rises after every generation. */
    private static final Rules SAFE = Worlds.rulesWith("ship.startShieldSeconds = 3600");

    @Test
    void risingStartLevelsDependOnNothingElse() throws IOException {
        List<GenerationRecord> expected;
        try (TrainingRun run = createRising("whole", 1)) {
            train(run, 5);
            expected = run.history();
            assertEquals(new StartLevels(6), run.startLevels());
        }
        assertEquals(List.of(1, 2, 3, 4, 5), expected.stream().map(GenerationRecord::startLevel).toList());
        assertNotEquals(expected.get(2).testScore(), expected.get(2).startLevelScore());
        try (TrainingRun run = createRising("parts", 4)) {
            train(run, 1);
        }
        try (TrainingRun run = open("parts", 3)) {
            assertEquals(new StartLevels(2), run.startLevels());
            train(run, 2);
            AtomicInteger questions = new AtomicInteger();
            assertThrows(CancellationException.class,
                    () -> run.trainGeneration(() -> questions.incrementAndGet() > 20));
            assertEquals(new StartLevels(4), run.startLevels());
        }
        Files.delete(root.resolve("parts").resolve("history.jsonl"));
        try (TrainingRun run = open("parts", 4)) {
            train(run, 2);
            assertEquals(expected.subList(3, 5), run.history());
        }
        assertEquals(trainerOf("whole"), trainerOf("parts"));
    }

    @Test
    void risingStartLevelsAreUsedInTheGames() throws IOException {
        try (TrainingRun run = createRising("run", 4)) {
            train(run, 5);
            GenerationRecord record = run.history().getLast();
            double fitness = 0;
            for (int game = 0; game < 2; game++) {
                fitness += play(record, Seeds.training(42, 4, game), game == 0 ? 1 : 5).fitness();
            }
            assertEquals(fitness / 2, record.bestFitness());
            double first = 0;
            double later = 0;
            for (int game = 0; game < Seeds.TEST_GAMES; game++) {
                first += play(record, Seeds.test(game), 1).score();
            }
            for (int game = 0; game < StartLevels.GAMES; game++) {
                later += play(record, Seeds.startLevel(42, 4, game), 5).score();
            }
            assertEquals(first / Seeds.TEST_GAMES, record.testScore());
            assertEquals(later / StartLevels.GAMES, record.startLevelScore());
        }
    }

    @Test
    void theLevelRisesIfTheBestPlayerMastersHalfOfOtherGames() throws IOException {
        int risen = 0;
        try (TrainingRun run = TrainingRun.create(root, new RunSettings("run", 42, 20, 2, 3, GameMode.LEVELS, true,
                World.RULES_VERSION,
                Worlds.RULES, Evolution.DEFAULT, Instant.now()), 4, SHORT_GAMES, new FileOperations())) {
            for (int generation = 0; generation < 12; generation++) {
                StartLevels before = run.startLevels();
                GenerationRecord record = run.trainGeneration(NEVER);
                int mastered = 0;
                for (int game = 0; game < StartLevels.GAMES; game++) {
                    mastered += play(Worlds.RULES, record, Seeds.startLevel(42, generation, game), before.highest())
                            .mastered() ? 1 : 0;
                }
                assertEquals(before.after(mastered), run.startLevels(), "after generation " + generation);
                risen += before.equals(run.startLevels()) ? 0 : 1;
            }
        }
        assertTrue(risen > 0 && risen < 12, risen + " rises");
    }

    private static GameResult play(GenerationRecord record, long seed, int startLevel) {
        return play(SAFE, record, seed, startLevel);
    }

    private static GameResult play(Rules rules, GenerationRecord record, long seed, int startLevel) {
        return new TrainingGame(seed, rules, new BrainPlayer(record.best(), Evolution.DEFAULT.inputs()), SHORT_GAMES,
                TrainingGame.MAX_STEPS_WITHOUT_HIT, startLevel).play(NEVER);
    }

    private TrainingRun createRising(String name, int threads) throws IOException {
        return TrainingRun.create(root, new RunSettings(name, 42, 20, 2, 3, GameMode.LEVELS, true,
                World.RULES_VERSION, SAFE,
                Evolution.DEFAULT, Instant.now()), threads, SHORT_GAMES, new FileOperations());
    }

    @Test
    void survivalIsTheSameInTrainingTestsAndWithAnyNumberOfThreads() throws IOException {
        List<List<GenerationRecord>> histories = new ArrayList<>();
        RunSettings settings = null;
        for (int threads : new int[] {1, 4}) {
            settings = new RunSettings("survival" + threads, 42, 20, 2, 3, GameMode.SURVIVAL, false,
                    World.RULES_VERSION, Worlds.RULES, Evolution.DEFAULT, Instant.now());
            try (TrainingRun run = TrainingRun.create(root, settings, threads, SHORT_GAMES, new FileOperations())) {
                train(run, 3);
                histories.add(run.history());
            }
        }
        assertEquals(histories.getFirst(), histories.getLast());
        for (GenerationRecord record : histories.getFirst()) {
            double points = 0;
            for (int game = 0; game < Seeds.TEST_GAMES; game++) {
                points += new TrainingGame(Seeds.test(game), settings,
                        new BrainPlayer(record.best(), Evolution.DEFAULT.inputs()), SHORT_GAMES).play(NEVER).score();
            }
            assertEquals(points / Seeds.TEST_GAMES, record.testScore());
        }
    }

    @Test
    void theHitRateCountsInTrainingOnly() throws IOException {
        HitRateReward reward = new HitRateReward(1.5, 3);
        Evolution usual = Evolution.DEFAULT;
        Evolution evolution = new Evolution(usual.inputs(), usual.startingConnections(), usual.addNode(),
                usual.addConnection(), usual.weightNudge(), reward);
        List<List<GenerationRecord>> histories = new ArrayList<>();
        for (int threads : new int[] {1, 4}) {
            RunSettings settings = new RunSettings("run" + threads, 42, 20, 2, 3, GameMode.LEVELS, true,
                World.RULES_VERSION,
                    Worlds.RULES, evolution, Instant.now());
            try (TrainingRun run = TrainingRun.create(root, settings, threads, SHORT_GAMES, new FileOperations())) {
                train(run, 4);
                histories.add(run.history());
            }
        }
        assertEquals(histories.getFirst(), histories.getLast());
        assertNotEquals(trainWithoutStopping("off", 4).getFirst().bestFitness(),
                histories.getFirst().getFirst().bestFitness());
        int start = 1;
        for (GenerationRecord record : histories.getFirst()) {
            List<GameResult> games = new ArrayList<>();
            for (int game = 0; game < 2; game++) {
                games.add(play(Worlds.RULES, record, Seeds.training(42, record.generation(), game),
                        game == 0 ? 1 : record.startLevel()));
            }
            assertEquals(reward.fitness(games), record.bestFitness());
            double points = 0;
            for (int game = 0; game < Seeds.TEST_GAMES; game++) {
                points += play(Worlds.RULES, record, Seeds.test(game), 1).score();
            }
            assertEquals(points / Seeds.TEST_GAMES, record.testScore());
            assertEquals(start, record.startLevel());
            int mastered = 0;
            for (int game = 0; game < StartLevels.GAMES; game++) {
                mastered += play(Worlds.RULES, record, Seeds.startLevel(42, record.generation(), game), start)
                        .mastered() ? 1 : 0;
            }
            start = new StartLevels(start).after(mastered).highest();
        }
    }

    @Test
    void startLevelsUsuallyStay() throws IOException {
        try (TrainingRun run = TrainingRun.create(root, new RunSettings("run", 42, 20, 2, World.RULES_VERSION, SAFE,
                Instant.now()), 4, SHORT_GAMES, new FileOperations())) {
            train(run, 3);
            assertEquals(StartLevels.FIRST, run.startLevels());
            GenerationRecord record = run.history().getLast();
            assertEquals(1, record.startLevel());
            assertEquals(record.testScore(), record.startLevelScore());
        }
    }

    @Test
    void standardBalanceIsNoChange() throws IOException {
        RunSettings settings = new RunSettings("run", 1, 10, 2, World.RULES_VERSION, Rules.standard(), Instant.now());
        try (TrainingRun run = TrainingRun.create(root, settings, 1)) {
            assertFalse(run.balanceChanged());
        }
    }

    @Test
    void rulesChangedIsReported() throws IOException {
        trainWithoutStopping("run", 4);
        try (TrainingRun run = open("run", 1)) {
            assertFalse(run.rulesChanged());
        }
        Path file = root.resolve("run").resolve("run.json");
        String json = Files.readString(file);
        String changed = json.replace("\"rulesVersion\":" + World.RULES_VERSION, "\"rulesVersion\":0");
        assertNotEquals(json, changed);
        Files.writeString(file, changed);
        try (TrainingRun run = open("run", 1)) {
            assertTrue(run.rulesChanged());
            assertEquals(5, run.history().size());
        }
    }

    @Test
    void saveFailureIsReportedUntilItWorksAgain() throws IOException {
        TestFiles files = new TestFiles();
        try (TrainingRun run = TrainingRun.create(root, settings("run"), 4, SHORT_GAMES, files)) {
            files.failures = Integer.MAX_VALUE;
            train(run, 2);
            assertEquals("the file is locked", run.lastSaveFailure().orElseThrow().getMessage());
            assertEquals(2, run.history().size());
            files.failures = 0;
            train(run, 3);
            assertTrue(run.lastSaveFailure().isEmpty());
        }
        List<GenerationRecord> expected = trainWithoutStopping("other", 4);
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertEquals(expected, run.history());
        }
    }

    @Test
    void oneCoreStaysFree() throws IOException {
        assertEquals(Math.max(1, Runtime.getRuntime().availableProcessors() - 1), TrainingRun.defaultThreads());
        assertThrows(IllegalArgumentException.class, () -> TrainingRun.create(root, settings("run"), 0));
        assertEquals(List.of(), RunFolder.list(root));
    }

    private List<GenerationRecord> trainWithoutStopping(String name, int threads) throws IOException {
        try (TrainingRun run = create(name, threads)) {
            train(run, 5);
            return run.history();
        }
    }

    private static void train(TrainingRun run, int generations) {
        for (int i = 0; i < generations; i++) {
            assertEquals(run.trainGeneration(NEVER), run.history().getLast());
        }
    }

    private TrainingRun create(String name, int threads) throws IOException {
        return TrainingRun.create(root, settings(name), threads, SHORT_GAMES, new FileOperations());
    }

    private TrainingRun open(String name, int threads) throws IOException {
        return TrainingRun.open(root.resolve(name), threads, SHORT_GAMES, new FileOperations());
    }

    private static RunSettings settings(String name) {
        return new RunSettings(name, 42, 20, 2, World.RULES_VERSION, Worlds.RULES, Instant.now());
    }

    private String trainerOf(String name) throws IOException {
        return Files.readString(root.resolve(name).resolve("trainer.json"));
    }
}
