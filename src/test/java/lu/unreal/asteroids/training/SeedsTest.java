package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

class SeedsTest {
    @Test
    void evaluationGamesAreNeverPlayedBefore() {
        Set<Long> seeds = new HashSet<>();
        for (int game = 0; game < Seeds.EVALUATION_GAMES; game++) {
            assertTrue(seeds.add(Seeds.evaluation(game)));
        }
        for (int game = 0; game < Seeds.TEST_GAMES; game++) {
            assertTrue(seeds.add(Seeds.test(game)));
        }
        for (int generation = 0; generation < 1000; generation++) {
            for (int game = 0; game < 5; game++) {
                assertTrue(seeds.add(Seeds.training(1, generation, game)));
            }
            for (int game = 0; game < StartLevels.GAMES; game++) {
                assertTrue(seeds.add(Seeds.startLevel(1, generation, game)));
            }
            for (int game = 0; game < Selection.EXTRA_GAMES; game++) {
                assertTrue(seeds.add(Seeds.extra(1, generation, game)));
            }
        }
        assertTrue(Seeds.EVALUATION_GAMES >= 50);
    }

    @Test
    void generationsAndGamesGetDifferentSeeds() {
        Set<Long> seeds = new HashSet<>();
        for (int game = 0; game < Seeds.TEST_GAMES; game++) {
            assertTrue(seeds.add(Seeds.test(game)));
        }
        for (long run = 1; run <= 3; run++) {
            for (int generation = 0; generation < 1000; generation++) {
                for (int game = 0; game < 5; game++) {
                    assertTrue(seeds.add(Seeds.training(run, generation, game)));
                }
            }
        }
    }

    @Test
    void seedsStayTheSameInLaterVersions() {
        // Saved runs depend on them.
        assertEquals(10, Seeds.TEST_GAMES);
        assertEquals(SeededRandom.derived(5, 7, 2).nextLong(), Seeds.training(5, 7, 2));
        assertEquals(10, StartLevels.GAMES);
        assertEquals(SeededRandom.derived(0x57A7_5EEDL, 5, 7, 2).nextLong(), Seeds.startLevel(5, 7, 2));
        assertEquals(10, Selection.EXTRA_GAMES);
        assertEquals(SeededRandom.derived(0xE87A_5EEDL, 5, 7, 2).nextLong(), Seeds.extra(5, 7, 2));
        assertEquals(SeededRandom.derived(0x7E57_5EEDL, 9).nextLong(), Seeds.test(9));
    }
}
