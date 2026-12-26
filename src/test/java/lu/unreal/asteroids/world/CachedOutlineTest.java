package lu.unreal.asteroids.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.LongStream;
import lu.unreal.asteroids.player.RandomPlayer;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

/** Whatever a world remembers to save time must always match its current state, and belong to it alone. */
class CachedOutlineTest {
    @Test
    void outlineFollowsEveryStep() {
        SeededRandom random = new SeededRandom(5);
        Asteroid asteroid = new Asteroid(Worlds.RULES, AsteroidSize.HUGE, 1270, 5, 50, -40, 0.9, random);
        assertOutlineFollows(asteroid);

        List<Asteroid> parts = new ArrayList<>();
        asteroid.split(random, parts);
        assertEquals(2, parts.size());
        parts.forEach(CachedOutlineTest::assertOutlineFollows);
    }

    private static void assertOutlineFollows(Asteroid asteroid) {
        assertEquals(0, asteroid.angle());
        double[] shapeX = asteroid.outlineX().clone();
        double[] shapeY = asteroid.outlineY().clone();
        for (int step = 1; step <= 100; step++) {
            asteroid.step();
            if (step == 1 || step == 2 || step == 100) {
                for (int i = 0; i < shapeX.length; i++) {
                    Vector corner = new Vector(shapeX[i], shapeY[i]).rotated(asteroid.angle());
                    assertEquals(corner.x(), asteroid.cornerX(i), "step " + step);
                    assertEquals(corner.y(), asteroid.cornerY(i), "step " + step);
                }
            }
        }
    }

    @Test
    void worldsDoNotShareBuffers() throws Exception {
        List<Long> expected = LongStream.rangeClosed(1, 8).mapToObj(CachedOutlineTest::play).toList();
        try (ExecutorService threads = Executors.newFixedThreadPool(8)) {
            List<Future<Long>> games = LongStream.rangeClosed(1, 8).mapToObj(seed -> threads.submit(() -> play(seed)))
                    .toList();
            for (int i = 0; i < games.size(); i++) {
                assertEquals(expected.get(i), games.get(i).get(), "seed " + (i + 1));
            }
        }
    }

    private static long play(long seed) {
        World world = Worlds.crowded(seed, 9, 1_000_000, Worlds.RULES);
        RandomPlayer player = new RandomPlayer(seed);
        long hash = 0;
        for (int step = 0; step < 3_000; step++) {
            world.step(player.decide(world));
            hash = WorldHash.mix(hash, WorldHash.of(world));
        }
        return hash;
    }
}
