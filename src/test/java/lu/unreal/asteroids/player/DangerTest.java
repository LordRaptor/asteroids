package lu.unreal.asteroids.player;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Field;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

/** At angle 0 the nose points down the screen, to larger y. The ship's right is then at smaller x. */
class DangerTest {
    private static final double[] NONE = {0, 0, 0};
    private static final Controls THRUST = Controls.of(Turn.NONE, true, false);

    @Test
    void comesAfterTheBasicInputs() {
        assertEquals(31, InputSet.DANGER.count());
        assertEquals(31, new HashSet<>(InputSet.DANGER.labels()).size());
        assertEquals(InputSet.BASIC.labels(), InputSet.DANGER.labels().subList(0, 28));
        double[] basic = new double[28];
        World world = new World(3, 1000, Worlds.RULES);
        RandomPlayer player = new RandomPlayer(3);
        for (int step = 0; step < 3600; step++) {
            new Senses(InputSet.BASIC).read(world, basic);
            assertArrayEquals(basic, Arrays.copyOf(read(world), 28), 0);
            world.step(player.decide(world));
        }
    }

    @Test
    void nothingThatMissesIsADanger() {
        Ship ship = Worlds.unshieldedShip(640, 450);
        assertArrayEquals(NONE, danger(Worlds.with(0, ship)));
        assertArrayEquals(NONE, danger(Worlds.with(0, ship, Worlds.resting(AsteroidSize.LARGE, 640, 550))));
        assertArrayEquals(NONE, danger(Worlds.with(0, ship, Worlds.moving(AsteroidSize.LARGE, 640, 550, 0, 50))));
        Asteroid passing = Worlds.moving(AsteroidSize.TINY, 640, 600, 100, -100);
        assertArrayEquals(NONE, danger(Worlds.with(0, ship, passing)));
    }

    @Test
    void growsFromNothingToOneAtTheImpact() {
        Ship ship = Worlds.unshieldedShip(640, 450);
        for (double seconds : new double[] {3.1, 3.0001, 2.9999, 2, 1, 0.01, 0, -0.1}) {
            Asteroid shape = Worlds.resting(AsteroidSize.SMALL, 0, 0);
            double distance = shape.outerRadius() + Ship.HULL_RADIUS + 100 * seconds;
            double soon = Math.clamp(1 - seconds / 3, 0, 1);
            Asteroid ahead = Worlds.moving(AsteroidSize.SMALL, 640, 450 + distance, 0, -100);
            assertArrayEquals(new double[] {0, soon, soon}, danger(Worlds.with(0, ship, ahead)), 1e-9);
            Asteroid right = Worlds.moving(AsteroidSize.SMALL, 640 - distance, 450, 100, 0);
            assertArrayEquals(new double[] {soon, 0, soon}, danger(Worlds.with(0, ship, right)), 1e-9);
        }
    }

    @Test
    void theSoonestCountsAndNotTheNearest() {
        Ship ship = Worlds.unshieldedShip(640, 450);
        double[] inputs = danger(Worlds.with(0, ship, Worlds.moving(AsteroidSize.SMALL, 640, 550, 0, -10),
                Worlds.moving(AsteroidSize.SMALL, 440, 450, 200, 0), Worlds.resting(AsteroidSize.SMALL, 720, 450)));
        assertEquals(inputs[2], inputs[0], 1e-9);
        assertEquals(0, inputs[1], 1e-9);
    }

    @Test
    void theOwnMotionCounts() {
        Ship ship = Worlds.unshieldedShip(640, 300);
        Worlds.fly(ship, THRUST, 30);
        double[] inputs = danger(Worlds.with(0, ship, Worlds.resting(AsteroidSize.SMALL, ship.x(), ship.y() + 200)));
        assertTrue(inputs[2] > 0);
        assertEquals(inputs[2], inputs[1], 1e-9);
    }

    @Test
    void theOtherWayAcrossTheEdgeCanBeTheDangerousOne() {
        // The shortest way to it is to the right side of the screen, but it leaves there and comes in from the left.
        double[] inputs = danger(Worlds.with(0, Worlds.unshieldedShip(640, 450),
                Worlds.moving(AsteroidSize.SMALL, 1040, 450, 400, 0)));
        assertTrue(inputs[2] > 0);
        assertEquals(inputs[2], inputs[0], 1e-9);
    }

    /** Compares with circles that really move on a field without edges, in tiny steps. */
    @Test
    void agreesWithMovingEverythingOn() {
        SeededRandom random = new SeededRandom(5);
        int dangers = 0;
        for (int number = 0; number < 300; number++) {
            Ship ship = Worlds.unshieldedShip(random.nextDouble() * Field.WIDTH, random.nextDouble() * Field.HEIGHT);
            Worlds.fly(ship, Controls.of(Turn.RIGHT, false, false), random.nextInt(90));
            Worlds.fly(ship, THRUST, random.nextInt(60));
            Asteroid[] asteroids = new Asteroid[1 + random.nextInt(4)];
            for (int i = 0; i < asteroids.length; i++) {
                asteroids[i] = Worlds.moving(AsteroidSize.values()[random.nextInt(5)],
                        random.nextDouble() * Field.WIDTH, random.nextDouble() * Field.HEIGHT,
                        random.nextDouble() * 600 - 300, random.nextDouble() * 600 - 300);
            }
            double expected = secondsToImpact(ship, asteroids);
            double soon = danger(Worlds.with(0, ship, asteroids))[2];
            if (expected >= 0) {
                assertEquals(Math.max(0, 1 - expected / 3), soon, 0.002, "world " + number);
                dangers++;
            } else if (soon > 0) {
                // The steps can miss an asteroid that only just touches the ship.
                assertTrue(secondsToImpact(ship, 0.5, asteroids) >= 0, "world " + number);
            }
        }
        assertTrue(dangers > 50 && dangers < 250, dangers + " dangers");
    }

    private static double secondsToImpact(Ship ship, Asteroid... asteroids) {
        return secondsToImpact(ship, 0, asteroids);
    }

    /** Returns when the first asteroid comes near and nearer, or -1 if none does within 3 seconds. */
    private static double secondsToImpact(Ship ship, double margin, Asteroid... asteroids) {
        for (int i = 0; i <= 3000; i++) {
            for (Asteroid asteroid : asteroids) {
                double reach = asteroid.outerRadius() + Ship.HULL_RADIUS + margin;
                double now = distance(ship, asteroid, i / 1000.0);
                if (now <= reach && distance(ship, asteroid, i / 1000.0 + 1e-6) < now) {
                    return i / 1000.0;
                }
            }
        }
        return -1;
    }

    private static double distance(Ship ship, Asteroid asteroid, double seconds) {
        double x = asteroid.x() - ship.x() + seconds * (asteroid.velocityX() - ship.velocityX());
        double y = asteroid.y() - ship.y() + seconds * (asteroid.velocityY() - ship.velocityY());
        return Math.hypot(Math.IEEEremainder(x, Field.WIDTH), Math.IEEEremainder(y, Field.HEIGHT));
    }

    private static double[] danger(World world) {
        return Arrays.copyOfRange(read(world), 28, 31);
    }

    private static double[] read(World world) {
        double[] inputs = new double[InputSet.DANGER.count()];
        new Senses(InputSet.DANGER).read(world, inputs);
        return inputs;
    }
}
