package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class HitRateRewardTest {
    private static final HitRateReward LINEAR = new HitRateReward(1, 5);

    @Test
    void offIsTheAverageOfPointsAndSeconds() {
        List<GameResult> games = List.of(game(300, 40.1, 90, 30), game(100, 20.2, 10, 0), game(0, 0.3, 0, 0));
        double expected = (games.get(0).fitness() + games.get(1).fitness() + games.get(2).fitness()) / 3;
        assertEquals(expected, HitRateReward.OFF.fitness(games));
        assertFalse(HitRateReward.OFF.isOn());
        assertEquals(HitRateReward.OFF, new HitRateReward(-0.0, HitRateReward.OFF.extraMisses()));
    }

    @Test
    void theHitRateOfAllGamesMultipliesThePoints() {
        // 30 hits of 90 shots and 2 * 5 extra misses.
        List<GameResult> games = List.of(game(300, 40, 80, 30), game(100, 20, 10, 0));
        assertTrue(LINEAR.isOn());
        assertEquals((400 * 0.3 + 60) / 2, LINEAR.fitness(games), 1e-9);
        assertEquals((400 * 0.09 + 60) / 2, new HitRateReward(2, 5).fitness(games), 1e-9);
    }

    @Test
    void aFewLuckyShotsAreNoHighHitRate() {
        double lucky = LINEAR.fitness(List.of(game(1000, 60, 1, 1)));
        double steady = LINEAR.fitness(List.of(game(1000, 60, 200, 100)));
        assertTrue(lucky < steady, lucky + " and " + steady);
    }

    @Test
    void playersWithoutHitsStillDiffer() {
        assertEquals(12, LINEAR.fitness(List.of(game(0, 12, 0, 0))));
        assertEquals(15, LINEAR.fitness(List.of(game(0, 15, 40, 0))));
        assertEquals(15, LINEAR.fitness(List.of(game(500, 15, 40, 0))), "points for a pickup only");
    }

    @Test
    void moreHitsWithTheSamePointsAreAlwaysBetterButNeverMoreThanThePoints() {
        double before = -1;
        for (int hits = 0; hits <= 50; hits++) {
            double fitness = LINEAR.fitness(List.of(game(1000, 60, 50, hits)));
            assertTrue(fitness > before && fitness < 1060, hits + " hits: " + fitness);
            before = fitness;
        }
    }

    @Test
    void impossibleValuesAreRefused() {
        for (double power : new double[] {-0.1, HitRateReward.LARGEST_POWER + 0.1, Double.NaN}) {
            assertThrows(IllegalArgumentException.class, () -> new HitRateReward(power, 5));
        }
        assertThrows(IllegalArgumentException.class, () -> new HitRateReward(1, 0));
        assertThrows(IllegalArgumentException.class, () -> new HitRateReward(1, 1001));
    }

    private static GameResult game(int score, double seconds, long fired, long hit) {
        return new GameResult(score, seconds, fired, hit, false);
    }
}
