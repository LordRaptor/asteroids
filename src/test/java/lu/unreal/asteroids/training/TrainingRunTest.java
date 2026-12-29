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
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.training.Trainer;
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

    @Test
    void descendantsOfAPlayerDependOnlyOnTheSettings() throws IOException {
        Origin origin = OldRuns.player(OldRuns.FORMAT_7, 95);
        for (InputSet inputs : InputSet.values()) {
            List<GenerationRecord> expected;
            try (TrainingRun run = descendants("whole " + inputs, 1, inputs, origin)) {
                train(run, 4);
                expected = run.history();
            }
            String name = "parts " + inputs;
            try (TrainingRun run = descendants(name, 3, inputs, origin)) {
                train(run, 1);
            }
            try (TrainingRun run = open(name, 2)) {
                assertEquals(origin, run.settings().origin().orElseThrow());
                train(run, 3);
                assertEquals(expected, run.history());
            }
            assertEquals(trainerOf("whole " + inputs), trainerOf(name));
            // The run can even start again without anything but its settings.
            for (String file : new String[] {"trainer.json", "trainer.json.bak", "history.jsonl"}) {
                Files.delete(root.resolve(name).resolve(file));
            }
            try (TrainingRun run = open(name, 2)) {
                train(run, 4);
                assertEquals(expected, run.history());
            }
        }
    }

    private TrainingRun descendants(String name, int threads, InputSet inputs, Origin origin) throws IOException {
        RunSettings one = OriginTest.settings(inputs, origin);
        RunSettings settings = new RunSettings(name, one.seed(), one.population(), one.gamesPerPlayer(),
                one.gameMinutes(), one.mode(), one.risingStartLevels(), one.rulesVersion(), one.rules(),
                one.evolution(), one.created(), one.origin());
        return TrainingRun.create(root, settings, threads, SHORT_GAMES, new FileOperations());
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
        assertEquals(good, PlayerRecord.champion(List.of(lucky, good, tie)).orElseThrow());
        assertTrue(PlayerRecord.champion(List.of()).isEmpty());
        try (TrainingRun run = open("run", 1)) {
            assertEquals(PlayerRecord.champion(history), run.champion());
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
            assertTrue(run.settings().balanceChanged());
            assertFalse(run.settings().rulesChanged());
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
                usual.addConnection(), usual.weightNudge(), reward, usual.selection());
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

    private static final List<Selection> STEADY = List.of(new Selection(4, false, 1), new Selection(0, true, 0),
            new Selection(4, true, 3));

    /** With rising start levels and the reward for aiming, because both have rules of their own for the games. */
    private TrainingRun createSteady(String name, GameMode mode, Selection selection, int threads)
            throws IOException {
        Evolution usual = Evolution.DEFAULT;
        Evolution evolution = new Evolution(usual.inputs(), usual.startingConnections(), usual.addNode(),
                usual.addConnection(), usual.weightNudge(), new HitRateReward(1.5, 3), selection);
        return TrainingRun.create(root, new RunSettings(name, 42, 20, 3, 3, mode, mode == GameMode.LEVELS,
                World.RULES_VERSION, Worlds.RULES, evolution, Instant.now()), threads, SHORT_GAMES,
                new FileOperations());
    }

    @Test
    void theBestAreChosenByAllTheirGames() throws IOException {
        for (GameMode mode : GameMode.values()) {
            for (Selection selection : STEADY) {
                String name = "run " + mode + STEADY.indexOf(selection);
                createSteady(name, mode, selection, 1).close();
                int changed = 0;
                for (int generation = 0; generation < 4; generation++) {
                    changed += assertGenerationIsChosenByAllGames(name, generation) ? 1 : 0;
                }
                assertEquals(selection.playersWithExtraGames() > 0, changed > 0, name);
            }
        }
    }

    /** Plays a generation by hand and compares everything with the run. Returns whether the extra games changed the fitness. */
    private boolean assertGenerationIsChosenByAllGames(String name, int generation) throws IOException {
        Trainer trainer;
        StartLevels levels;
        RunSettings settings;
        try (RunFolder run = RunFolder.open(root.resolve(name))) {
            settings = run.settings();
            RunSettings used = settings;
            trainer = run.trainer().orElseGet(() -> NeatDefaults.newTrainer(used));
            levels = run.startLevels();
        }
        GenerationRecord record;
        StartLevels next;
        try (TrainingRun run = open(name, 2)) {
            record = run.trainGeneration(NEVER);
            next = run.startLevels();
        }
        Selection selection = settings.evolution().selection();
        HitRateReward reward = settings.evolution().hitRateReward();
        int seeds = selection.sameGames() ? 0 : generation;
        List<List<GameResult>> games = new ArrayList<>();
        for (Genome genome : trainer.genomes()) {
            List<GameResult> played = new ArrayList<>();
            for (int game = 0; game < 3; game++) {
                played.add(play(settings, genome, Seeds.training(42, seeds, game), levels.of(game, 3)));
            }
            games.add(played);
        }
        double[] fitness = games.stream().mapToDouble(reward::fitness).toArray();
        List<Integer> byFitness = IntStream.range(0, 20).boxed()
                .sorted(Comparator.comparingDouble((Integer i) -> -fitness[i])).toList();
        int best = byFitness.getFirst();
        double[] scores = fitness.clone();
        if (selection.playersWithExtraGames() > 0) {
            List<Integer> chosen = byFitness.subList(0, selection.playersWithExtraGames());
            for (int player : chosen) {
                for (int game = 0; game < Selection.EXTRA_GAMES; game++) {
                    games.get(player).add(play(settings, trainer.genomes().get(player),
                            Seeds.extra(42, seeds, game), levels.of(game, Selection.EXTRA_GAMES)));
                }
            }
            double[] all = chosen.stream().mapToDouble(player -> reward.fitness(games.get(player))).toArray();
            Selection.useAllGames(scores, chosen, all);
            best = chosen.stream().max(Comparator.comparingDouble((Integer i) -> reward.fitness(games.get(i)))
                    .thenComparing(Comparator.reverseOrder())).orElseThrow();
        }
        Genome winner = trainer.genomes().get(best);
        assertEquals(winner, record.best());
        assertEquals(reward.fitness(games.get(best)), record.bestFitness());
        assertEquals(Arrays.stream(fitness).average().orElseThrow(), record.averageFitness(), 1e-9);
        double points = 0;
        for (int game = 0; game < Seeds.TEST_GAMES; game++) {
            points += play(settings, winner, Seeds.test(game), 1).score();
        }
        assertEquals(points / Seeds.TEST_GAMES, record.testScore());
        if (settings.risingStartLevels()) {
            int mastered = 0;
            for (int game = 0; game < StartLevels.GAMES; game++) {
                mastered += play(settings, winner, Seeds.startLevel(42, generation, game), levels.highest())
                        .mastered() ? 1 : 0;
            }
            assertEquals(levels.after(mastered), next);
        }
        assertEquals(winner, trainer.evolveTogether((_, _) -> scores).best(), "Omnius sees the same best player");
        try (RunFolder run = RunFolder.open(root.resolve(name))) {
            assertEquals(trainer.toJson(), run.trainer().orElseThrow().toJson());
        }
        return !Arrays.equals(fitness, scores);
    }

    private static GameResult play(RunSettings settings, Genome genome, long seed, int startLevel) {
        return new TrainingGame(seed, settings, new BrainPlayer(genome, settings.evolution().inputs()), SHORT_GAMES,
                startLevel).play(NEVER);
    }

    @Test
    void steadierSelectionDependsOnNothingElse() throws IOException {
        for (Selection selection : STEADY) {
            String whole = "whole" + STEADY.indexOf(selection);
            String parts = "parts" + STEADY.indexOf(selection);
            List<GenerationRecord> expected;
            try (TrainingRun run = createSteady(whole, GameMode.LEVELS, selection, 1)) {
                train(run, 5);
                expected = run.history();
            }
            try (TrainingRun run = createSteady(parts, GameMode.LEVELS, selection, 4)) {
                train(run, 2);
                int normal = 20 * 3;
                int extra = selection.playersWithExtraGames() * Selection.EXTRA_GAMES;
                assertEquals(normal + extra, run.gamesPerGeneration());
                // During the training games, the extra ones, and those after them.
                for (int games : new int[] {normal / 2, normal + extra / 2, normal + extra}) {
                    assertThrows(CancellationException.class,
                            () -> run.trainGeneration(() -> run.finishedGames() >= games));
                    assertEquals(0, run.finishedGames());
                }
            }
            try (TrainingRun run = open(parts, 3)) {
                assertEquals(selection, run.settings().evolution().selection());
                train(run, 3);
                assertEquals(expected, run.history());
            }
            assertEquals(trainerOf(whole), trainerOf(parts));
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
            assertFalse(run.settings().balanceChanged());
        }
    }

    @Test
    void rulesChangedIsReported() throws IOException {
        trainWithoutStopping("run", 4);
        try (TrainingRun run = open("run", 1)) {
            assertFalse(run.settings().rulesChanged());
        }
        Path file = root.resolve("run").resolve("run.json");
        String json = Files.readString(file);
        String changed = json.replace("\"rulesVersion\":" + World.RULES_VERSION, "\"rulesVersion\":0");
        assertNotEquals(json, changed);
        Files.writeString(file, changed);
        try (TrainingRun run = open("run", 1)) {
            assertTrue(run.settings().rulesChanged());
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
        assertEquals(Math.max(1, Runtime.getRuntime().availableProcessors() - 1), Run.defaultThreads());
        assertThrows(IllegalArgumentException.class, () -> TrainingRun.create(root, settings("run"), 0));
        assertEquals(List.of(), Run.list(root));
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
