package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.resting;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import org.junit.jupiter.api.Test;

/** What a world tells about the points for asteroids, for a window to show. */
class AsteroidPointsTest {
    private final Asteroid farAway = resting(AsteroidSize.TINY, 100, 100);

    @Test
    void onlyADestroyedAsteroidIsReported() {
        World world = Worlds.withShot(Worlds.shot(300, 300, 0, 0), resting(AsteroidSize.LARGE, 300, 300), farAway);
        Worlds.step(world, Controls.IDLE, 5);
        assertEquals(1, world.shotsHit());
        assertEquals(List.of(), points(world));

        world = Worlds.withShot(Worlds.shot(300, 300, 0, 0), resting(AsteroidSize.TINY, 300, 300), farAway);
        Worlds.step(world, Controls.IDLE, 5);
        assertEquals(List.of(new AsteroidPoints(300, 300, world.score(), 1)), points(world));
    }

    @Test
    void shieldReportsEveryAsteroidItDestroys() {
        Asteroid large = resting(AsteroidSize.LARGE, 640, 450);
        Asteroid tiny = resting(AsteroidSize.TINY, 645, 450);
        World world = shielded(List.of(large, farAway, tiny));
        world.step(Controls.IDLE);
        assertEquals(List.of(new AsteroidPoints(640, 450, large.points(), 1),
                new AsteroidPoints(645, 450, tiny.points(), 1)), points(world));
    }

    @Test
    void onlyTheNewestAreKept() {
        List<Asteroid> asteroids = new ArrayList<>(List.of(farAway));
        for (int i = 0; i < World.MOST_ASTEROID_POINTS + 5; i++) {
            asteroids.add(resting(AsteroidSize.TINY, 640 + 0.1 * i, 450));
        }
        World world = shielded(asteroids);
        world.step(Controls.IDLE);
        List<AsteroidPoints> points = points(world);
        assertEquals(World.MOST_ASTEROID_POINTS, points.size());
        assertEquals(asteroids.get(6).x(), points.getFirst().x());
        assertEquals(asteroids.getLast().x(), points.getLast().x());
    }

    @Test
    void reportsAddUpToTheScore() {
        World world = new World(3, 3, Worlds.rulesWith("pickups.weaponPoints = 0", "pickups.shieldPoints = 0"));
        SpinAndFirePlayer player = new SpinAndFirePlayer();
        int sum = 0;
        while (!world.gameOver() && world.steps() < 20_000) {
            world.step(player.decide(world));
            for (AsteroidPoints points : world.recentAsteroidPoints()) {
                sum += points.step() == world.steps() ? points.points() : 0;
            }
            assertEquals(world.score(), sum);
        }
        assertTrue(sum > 0);
    }

    private static World shielded(List<Asteroid> asteroids) {
        Ship ship = Worlds.unshieldedShip(640, 450);
        ship.takeShield();
        return new World(1, 0, Worlds.RULES, ship, asteroids, List.of(), List.of());
    }

    private static List<AsteroidPoints> points(World world) {
        return List.copyOf(world.recentAsteroidPoints());
    }
}
