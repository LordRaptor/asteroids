package lu.unreal.asteroids.ppo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.ForkJoinPool;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

class PpoTrainingTest {
    /** Games are short, so that many of them end in a round. */
    private static final PpoSetup SETUP = setup(3, InputSet.BASIC, GameMode.LEVELS);
    /** So many worlds that Omnius shares them out among the threads. */
    private static final PpoLearning SETTINGS =
            new PpoLearning(130, 24, List.of(8), 3e-4, 0, 0.995, 0.95, 0.01, 2, 16);

    private static PpoSetup setup(long seed, InputSet inputs, GameMode mode) {
        return new PpoSetup(seed, inputs, mode, 4, 240, 2, Worlds.RULES, Penalties.NONE);
    }

    @Test
    void theNumberOfThreadsDoesNotMatter() throws Exception {
        String one = train(1, PpoTraining.create(SETUP, SETTINGS), 5);
        assertEquals(one, train(4, PpoTraining.create(SETUP, SETTINGS), 5));
        PpoSetup other = setup(4, InputSet.BASIC, GameMode.LEVELS);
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

    @Test
    void untilPenaltiesBeginNothingChanges() throws Exception {
        for (int begin = 2; begin <= 3; begin++) { // Games are cut off after 2, but go on after 3.
            PpoSetup later = new PpoSetup(3, InputSet.BASIC, GameMode.LEVELS, 4, 240, 2, Worlds.RULES,
                    new Penalties(500, 20, 300, 100, begin));
            PpoTraining free = PpoTraining.create(SETUP, SETTINGS);
            PpoTraining costly = PpoTraining.create(later, SETTINGS);
            assertEquals(train(2, free, begin), train(2, costly, begin));
            assertEquals(free.toJson(), costly.toJson());
            assertNotEquals(train(2, free, 1), train(2, costly, 1));
        }
    }

    private static String midway() {
        PpoTraining training = PpoTraining.create(SETUP, SETTINGS);
        training.playRound(() -> false).orElseThrow();
        return training.toJson();
    }

    /** Returns everything that a number of rounds reported, and the policy after each. */
    private static String train(int threads, PpoTraining training, int rounds) throws Exception {
        try (ForkJoinPool pool = new ForkJoinPool(threads)) {
            return pool.submit(() -> {
                StringBuilder text = new StringBuilder();
                for (int i = 0; i < rounds; i++) {
                    PpoTraining.Round round = training.playRound(() -> false).orElseThrow();
                    text.append(round.report()).append(round.games().points()).append(' ')
                            .append(round.games().finishedPoints()).append(' ').append(round.games().shotsFired())
                            .append(training.policy().toJson());
                }
                return text.toString();
            }).get();
        }
    }

    @Test
    void aStopWithinARoundDoesNotMatter() {
        PpoTraining whole = PpoTraining.create(SETUP, SETTINGS);
        PpoTraining stopped = PpoTraining.create(SETUP, SETTINGS);
        for (int i = 0; i < 3; i++) {
            whole.playRound(() -> false).orElseThrow();
            int[] asked = {0};
            assertTrue(stopped.playRound(() -> asked[0]++ == 10).isEmpty());
            assertEquals(i, stopped.round());
            stopped.playRound(() -> false).orElseThrow();
        }
        assertEquals(whole.toJson(), stopped.toJson());
    }

    @Test
    void survivalAndOtherInputsWork() {
        for (InputSet inputs : InputSet.values()) {
            PpoSetup setup = setup(3, inputs, GameMode.SURVIVAL);
            PpoTraining training = PpoTraining.create(setup, SETTINGS);
            training.playRound(() -> false).orElseThrow();
            training.playRound(() -> false).orElseThrow();
            assertEquals(2, PpoTraining.resume(setup, training.toJson()).round());
            assertEquals(inputs.count(), training.policy().inputs());
        }
    }

    @Test
    void wrongSettingsAreRefusedWithAMessage() {
        PpoLearning usual = PpoLearning.DEFAULT;
        assertThrows(IllegalArgumentException.class, () -> usual.withRound(0, 128, 4, 16));
        assertThrows(IllegalArgumentException.class, () -> usual.withRound(2, 2, 4, 16));
        assertThrows(IllegalArgumentException.class, () -> usual.withRates(0, 0, 0.01));
        assertThrows(IllegalArgumentException.class, () -> usual.withRates(1e-3, 0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> usual.withRewards(1.1, 0.95));
        assertThrows(IllegalArgumentException.class, () -> usual.withLayers(List.of()));
        assertThrows(IllegalArgumentException.class, () -> PpoLearning.layers("64,x"));
        assertEquals(List.of(32, 16), PpoLearning.layers("32, 16"));
        PpoLearning falling = usual.withRates(1e-3, 100, 0.02);
        assertEquals(falling, PpoLearning.of(falling.settings(InputSet.BASIC)));
        assertEquals(usual, PpoLearning.of(usual.settings(InputSet.BASIC)));
    }
}
