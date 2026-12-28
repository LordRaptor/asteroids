package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

class SelectionTest {
    @Test
    void theBestAreInOrderAndEarlierOnesWinTies() {
        double[] fitness = {5, 9, 7, 9, 7, 7, 1};
        assertEquals(List.of(1, 3, 2, 4), Selection.best(fitness, 4));
        assertEquals(List.of(1, 3, 2, 4, 5, 0, 6), Selection.best(fitness, 7));
    }

    @Test
    void allGamesOfTheBestCount() {
        double[] fitness = {50, 90, 10, 80, 70};
        Selection.useAllGames(fitness, List.of(1, 3, 4), new double[] {60, 85, 40});
        assertArrayEquals(new double[] {50, 60, 10, 85, 40}, fitness);
    }

    @Test
    void theBestPlayerIsAlwaysOneWithExtraGames() {
        // The luck of the first games is gone, but only for those with extra games.
        double[] fitness = {70, 90, 10, 80, 70};
        Selection.useAllGames(fitness, List.of(1, 3), new double[] {50, 60});
        assertEquals(3, Selection.best(fitness, 1).getFirst());
        assertTrue(fitness[0] < 60 && fitness[4] < 60);
        assertArrayEquals(new double[] {60, 50, 10, 60, 60}, fitness, 1e-9);
    }

    @Test
    void theOthersKeepTheirOrderBelowTheBest() {
        double justBelow = Math.nextDown(60.0);
        double[] fitness = {70, 90, 75, justBelow, 80, 70, 10, 60, 5};
        Selection.useAllGames(fitness, List.of(1, 4), new double[] {60, 50});
        assertEquals(60, fitness[1]);
        assertEquals(50, fitness[4]);
        // From the highest to the lowest of those without extra games. The first and the sixth were equal.
        int[] order = {2, 0, 7, 3, 6, 8};
        double before = 60;
        for (int player : order) {
            assertTrue(fitness[player] < before, "player " + player);
            before = fitness[player];
        }
        assertEquals(fitness[0], fitness[5]);
        assertArrayEquals(new double[] {60, 60, 60, 60, 50, 60, 10, 60, 5}, fitness, 1e-9);
        assertEquals(10, fitness[6], "whoever is far enough below stays");
        assertEquals(5, fitness[8]);
    }

    @Test
    void impossibleNumbersOfPlayersAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Selection(-1, false, 1));
        assertThrows(IllegalArgumentException.class, () -> new Selection(1, false, 1), "one player has no order");
        assertThrows(IllegalArgumentException.class, () -> new Selection(0, false, -1));
        assertThrows(IllegalArgumentException.class, () -> new Selection(0, false, Selection.MOST_SURVIVORS + 1));
        assertEquals(20, settings(20, 20).evolution().selection().playersWithExtraGames());
        String message = assertThrows(IllegalArgumentException.class, () -> settings(20, 21)).getMessage();
        assertTrue(message.contains("20") && message.endsWith(": 21"), message);
    }

    @Test
    void sameGamesAreThoseOfTheFirstGeneration() {
        RunSettings usual = settings(20, 2);
        RunSettings same = usual("same", new Selection(2, true, 1));
        for (int game = 0; game < 3; game++) {
            assertEquals(Seeds.training(42, 7, game), usual.trainingSeed(7, game));
            assertEquals(Seeds.extra(42, 7, game), usual.extraSeed(7, game));
            assertEquals(Seeds.training(42, 0, game), same.trainingSeed(7, game));
            assertEquals(Seeds.extra(42, 0, game), same.extraSeed(7, game));
        }
    }

    private static RunSettings usual(String name, Selection selection) {
        return settings(name, 20, selection);
    }

    private static RunSettings settings(int population, int players) {
        return settings("run", population, new Selection(players, false, 1));
    }

    private static RunSettings settings(String name, int population, Selection selection) {
        return new RunSettings(name, 42, population, 2, 3, GameMode.LEVELS, false, World.RULES_VERSION, Worlds.RULES,
                Evolution.DEFAULT.with(selection), Instant.EPOCH);
    }
}
