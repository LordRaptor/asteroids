package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

class WorldDeterminismTest {
    private static final int PLENTY_OF_SHIPS = 1_000_000;

    @Test
    void sameSeedAndControlsGiveTheSameGame() throws Exception {
        List<String> expected = playRandomly(3);
        assertEquals(expected, playRandomly(3));
        assertNotEquals(expected, playRandomly(4));
        assertTrue(expected.stream().distinct().count() == expected.size());

        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            Future<List<String>> first = threads.submit(() -> playRandomly(3));
            Future<List<String>> second = threads.submit(() -> playRandomly(3));
            assertEquals(expected, first.get());
            assertEquals(expected, second.get());
        }
    }

    @Test
    void levelLayoutDoesNotDependOnThePlayer() {
        World first = playToLevel2(Controls.of(Turn.RIGHT, false, true));
        World second = playToLevel2(Controls.of(Turn.LEFT, true, true));
        assertNotEquals(first.steps(), second.steps());
        assertEquals(Worlds.describe(first.asteroids()), Worlds.describe(second.asteroids()));
        assertEquals(Worlds.describe(Level.create(RULES, 7, 2)), Worlds.describe(first.asteroids()));
    }

    private static World playToLevel2(Controls controls) {
        World world = new World(7, PLENTY_OF_SHIPS, RULES);
        while (world.level() == 1) {
            assertTrue(world.steps() < 1_000_000, "level 1 was never cleared");
            world.step(controls);
        }
        return world;
    }

    /** Plays 10,000 steps with random controls and describes the game at every 100th. */
    private static List<String> playRandomly(long seed) {
        World world = new World(seed, PLENTY_OF_SHIPS, RULES);
        SeededRandom random = new SeededRandom(99);
        Turn[] turns = Turn.values();
        Controls controls = Controls.IDLE;
        List<String> states = new ArrayList<>();
        for (int step = 1; step <= 10_000; step++) {
            if (step % 10 == 0) {
                controls = Controls.of(turns[random.nextInt(3)], random.nextInt(4) == 0, random.nextInt(4) > 0);
            }
            world.step(controls);
            if (step % 100 == 0) {
                states.add(Worlds.describe(world));
            }
        }
        return states;
    }
}
