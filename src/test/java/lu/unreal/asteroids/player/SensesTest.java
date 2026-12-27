package lu.unreal.asteroids.player;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.PickupType;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.Vector;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

/** At angle 0 the nose points down the screen, to larger y. The ship's right is then at smaller x. */
class SensesTest {
    private static final Controls THRUST = Controls.of(Turn.NONE, true, false);
    private static final int NEAREST = 16;
    private static final int PICKUP = 25;

    private final Senses senses = new Senses(InputSet.DANGER);

    @Test
    void everyInputAndOutputHasItsOwnLabel() {
        assertEquals(28, InputSet.BASIC.count());
        assertEquals(InputSet.BASIC.count(), new HashSet<>(InputSet.BASIC.labels()).size());
        assertEquals(List.of("turn", "thrust", "fire"), Senses.OUTPUT_LABELS);
        assertEquals(Senses.OUTPUTS, Senses.OUTPUT_LABELS.size());
    }

    @Test
    void rejectsAnArrayOfTheWrongLength() {
        World world = new World(1, 0, Worlds.RULES);
        assertThrows(IllegalArgumentException.class, () -> senses.read(world, new double[27]));
    }

    @Test
    void turningShipAndFieldTogetherChangesNothing() {
        for (int turns = 1; turns <= 90; turns += 7) {
            assertArrayEquals(read(turnedWorld(0)), read(turnedWorld(turns)), 1e-9, turns + " turns");
        }
    }

    /** A world in which the ship has turned right for some steps, and everything around it by the same angle. */
    private static World turnedWorld(int turns) {
        Ship ship = Worlds.unshieldedShip(640, 450);
        Worlds.fly(ship, Controls.of(Turn.RIGHT, false, false), turns);
        Worlds.fly(ship, THRUST, 20);
        double angle = ship.angle();
        Vector centre = new Vector(ship.x(), ship.y());
        Vector pickup = centre.plus(new Vector(-60, 90).rotated(angle));
        return Worlds.withPickup(ship, Worlds.pickup(PickupType.SHIELD, pickup.x(), pickup.y()),
                around(centre, angle, AsteroidSize.LARGE, new Vector(50, 210), new Vector(30, -80)),
                around(centre, angle, AsteroidSize.HUGE, new Vector(-250, -100), new Vector(-20, 45)),
                around(centre, angle, AsteroidSize.TINY, new Vector(130, -40), new Vector(-90, 10)));
    }

    private static Asteroid around(Vector centre, double angle, AsteroidSize size, Vector offset, Vector velocity) {
        Vector place = centre.plus(offset.rotated(angle));
        Vector turned = velocity.rotated(angle);
        return Worlds.moving(size, place.x(), place.y(), turned.x(), turned.y());
    }

    @Test
    void seesAcrossTheEdge() {
        Ship ship = Worlds.ship(1270, 450);
        // A quarter turn to the left, within a degree or two: heading towards larger x.
        Worlds.fly(ship, Controls.of(Turn.LEFT, false, false), 24);
        Asteroid asteroid = Worlds.resting(AsteroidSize.SMALL, 30, 450);
        double[] inputs = read(Worlds.with(0, ship, asteroid));
        assertEquals(near(40 - asteroid.outerRadius()), inputs[0], 1e-9);
        assertEquals(1, inputs[NEAREST + 1], 0.01);
    }

    @Test
    void seesAcrossTheTopAndBottomEdge() {
        Asteroid asteroid = Worlds.resting(AsteroidSize.SMALL, 640, 30);
        double[] inputs = read(Worlds.with(0, Worlds.ship(640, 890), asteroid));
        assertEquals(near(40 - asteroid.outerRadius()), inputs[0], 1e-9);
        assertEquals(1, inputs[NEAREST + 1], 1e-9);
    }

    @Test
    void asteroidSpeedIsRelativeToTheShip() {
        Ship ship = Worlds.ship(640, 450);
        Worlds.fly(ship, THRUST, 30); // now 200 units/s towards larger y
        double[] inputs = read(Worlds.with(0, ship, Worlds.resting(AsteroidSize.TINY, ship.x(), ship.y() + 150)));
        assertEquals(200.0 / 300, inputs[1], 1e-9);
        inputs = read(Worlds.with(0, ship, Worlds.moving(AsteroidSize.TINY, ship.x(), ship.y() + 150, 0, 200)));
        assertEquals(0, inputs[1], 1e-9);
        inputs = read(Worlds.with(0, ship, Worlds.resting(AsteroidSize.TINY, ship.x() - 150, ship.y())));
        assertEquals(200.0 / 300, inputs[NEAREST + 3], 1e-9);

        // The same for a ship that flies along the other axis, towards larger x.
        ship = Worlds.ship(640, 450);
        Worlds.fly(ship, Controls.of(Turn.LEFT, false, false), 24);
        Worlds.fly(ship, THRUST, 30);
        Vector ahead = new Vector(0, 150).rotated(ship.angle());
        inputs = read(Worlds.with(0, ship,
                Worlds.resting(AsteroidSize.TINY, ship.x() + ahead.x(), ship.y() + ahead.y())));
        assertEquals(200.0 / 300, inputs[1], 1e-9);
    }

    @Test
    void sectorsGoClockwiseFromTheNose() {
        Vector ahead = new Vector(0, 200);
        for (int sector = 0; sector < 8; sector++) {
            Vector place = new Vector(640, 450).plus(ahead.rotated(sector * Math.PI / 4));
            Asteroid asteroid = Worlds.resting(AsteroidSize.TINY, place.x(), place.y());
            double[] inputs = read(Worlds.with(0, Worlds.ship(640, 450), asteroid));
            for (int other = 0; other < 8; other++) {
                double expected = other == sector ? near(200 - asteroid.outerRadius()) : 0;
                assertEquals(expected, inputs[2 * other], 1e-9, "asteroid in " + sector + ", sector " + other);
            }
        }
    }

    @Test
    void largeAsteroidFillsSeveralSectors() {
        double[] inputs = read(Worlds.with(0, Worlds.ship(640, 450),
                Worlds.resting(AsteroidSize.HUGE, 640, 580)));
        assertTrue(inputs[0] > 0);
        assertEquals(inputs[0], inputs[2]);
        assertEquals(inputs[0], inputs[14]);
        assertEquals(0, inputs[8]);
    }

    @Test
    void asteroidAroundTheShipFillsAllSectors() {
        double[] inputs = read(Worlds.with(0, Worlds.ship(640, 450),
                Worlds.moving(AsteroidSize.HUGE, 640, 450, 30, 0)));
        for (int sector = 0; sector < 8; sector++) {
            assertEquals(1, inputs[2 * sector]);
            assertEquals(0, inputs[2 * sector + 1]);
        }
        assertEquals(1, inputs[NEAREST + 2]);
    }

    @Test
    void coveredSectorsMatchTheAngles() {
        SeededRandom random = new SeededRandom(8);
        for (int i = 0; i < 200_000; i++) {
            AsteroidSize size = AsteroidSize.values()[random.nextInt(5)];
            // Some are exactly on the border between two sectors.
            double angle = i % 4 == 0 ? random.nextInt(16) * Math.PI / 8 : random.nextDouble() * 2 * Math.PI;
            Vector way = new Vector(0, random.nextDouble() * 440).rotated(angle);
            Asteroid asteroid = Worlds.resting(size, 640 + way.x(), 450 + way.y());
            double x = asteroid.x() - 640;
            double y = asteroid.y() - 450;
            double distance = Math.sqrt(x * x + y * y);
            if (distance <= asteroid.outerRadius()) {
                continue;
            }
            double bearing = StrictMath.atan2(-x / distance, y / distance);
            double halfWidth = StrictMath.asin(asteroid.outerRadius() / distance);
            int first = (int) Math.floor((bearing - halfWidth) / (Math.PI / 4) + 0.5);
            int last = (int) Math.floor((bearing + halfWidth) / (Math.PI / 4) + 0.5);
            boolean[] expected = new boolean[8];
            for (int sector = first; sector <= last; sector++) {
                expected[Math.floorMod(sector, 8)] = true;
            }
            double[] inputs = read(Worlds.with(0, Worlds.ship(640, 450), asteroid));
            for (int sector = 0; sector < 8; sector++) {
                assertEquals(expected[sector], inputs[2 * sector] > 0, "sector " + sector + " at " + way);
            }
        }
    }

    @Test
    void sectorShowsTheNearestAsteroid() {
        Asteroid near = Worlds.moving(AsteroidSize.TINY, 640, 550, 0, -30);
        Asteroid far = Worlds.moving(AsteroidSize.TINY, 640, 750, 0, 60);
        for (World world : List.of(Worlds.with(0, Worlds.ship(640, 450), near, far),
                Worlds.with(0, Worlds.ship(640, 450), far, near))) {
            double[] inputs = read(world);
            assertEquals(near(100 - near.outerRadius()), inputs[0], 1e-9);
            assertEquals(0.1, inputs[1], 1e-9);
            assertEquals(inputs[0], inputs[NEAREST + 2]);
        }
    }

    @Test
    void asteroidOnTheRightHasPositiveSine() {
        double[] inputs = read(Worlds.with(0, Worlds.ship(640, 450),
                Worlds.moving(AsteroidSize.MEDIUM, 540, 450, 0, -60)));
        assertEquals(1, inputs[NEAREST], 1e-9);
        assertEquals(0, inputs[NEAREST + 1], 1e-9);
        // It moves on clockwise, from the right to behind the ship.
        assertEquals(0.2, inputs[NEAREST + 3], 1e-9);
        assertEquals(25.0 / 75, inputs[NEAREST + 4], 1e-9);
    }

    @Test
    void approachingAsteroidHasPositiveClosingSpeed() {
        assertEquals(0.2, closingSpeed(-60), 1e-9);
        assertEquals(-0.2, closingSpeed(60), 1e-9);
        assertEquals(1, closingSpeed(-900));
    }

    private double closingSpeed(double velocityY) {
        return read(Worlds.with(0, Worlds.ship(640, 450),
                Worlds.moving(AsteroidSize.MEDIUM, 640, 600, 0, velocityY)))[1];
    }

    @Test
    void ownMotionIsRelativeToTheNose() {
        Ship ship = Worlds.ship(640, 450);
        Worlds.fly(ship, THRUST, 30);
        double[] inputs = read(Worlds.with(0, ship));
        assertEquals(0.5, inputs[21], 1e-9);
        assertEquals(0, inputs[22], 1e-9);

        // After a right turn the ship drifts to its left.
        Worlds.fly(ship, Controls.of(Turn.RIGHT, false, false), 24);
        inputs = read(Worlds.with(0, ship));
        assertEquals(0, inputs[21], 0.02);
        assertEquals(-0.5, inputs[22], 0.01);
    }

    @Test
    void knowsShieldAndWeapon() {
        World world = new World(1, 0, Worlds.RULES);
        double[] inputs = read(world);
        assertEquals(1, inputs[23], 1e-9);
        assertEquals(1, inputs[24]);
        world.step(Controls.of(Turn.NONE, false, true));
        assertEquals(0, read(world)[24]);
        Worlds.step(world, Controls.IDLE, 89);
        assertEquals(0.5, read(world)[23], 1e-9);
    }

    @Test
    void heldShieldCountsAsAFullShield() {
        Ship ship = Worlds.unshieldedShip(640, 450);
        World world = Worlds.withPickup(ship, Worlds.pickup(PickupType.SHIELD, 640, 450),
                Worlds.resting(AsteroidSize.TINY, 100, 100));
        assertEquals(0, read(world)[23]);
        Worlds.step(world, Controls.IDLE, 1000);
        assertEquals(1, read(world)[23]);
    }

    @Test
    void findsTheNearestPickup() {
        double[] inputs = read(Worlds.withPickup(Worlds.ship(640, 450),
                Worlds.pickup(PickupType.SHIELD, 440, 450)));
        assertEquals(1, inputs[PICKUP], 1e-9);
        assertEquals(0, inputs[PICKUP + 1], 1e-9);
        assertEquals(0.5, inputs[PICKUP + 2], 1e-9);

        inputs = read(new World(1, 0, Worlds.RULES));
        assertArrayEquals(new double[3], new double[] {inputs[25], inputs[26], inputs[27]});
    }

    @Test
    void findsPickupsAcrossTheEdges() {
        double[] inputs = read(Worlds.withPickup(Worlds.ship(1270, 450),
                Worlds.pickup(PickupType.SHIELD, 30, 450)));
        assertEquals(-1, inputs[PICKUP], 1e-9);
        assertEquals(near(40), inputs[PICKUP + 2], 1e-9);

        inputs = read(Worlds.withPickup(Worlds.ship(640, 890), Worlds.pickup(PickupType.SHIELD, 640, 20)));
        assertEquals(1, inputs[PICKUP + 1], 1e-9);
        assertEquals(near(30), inputs[PICKUP + 2], 1e-9);
    }

    @Test
    void forgetsWhatItReadBefore() {
        double[] inputs = new double[InputSet.DANGER.count()];
        Arrays.fill(inputs, 7);
        senses.read(Worlds.with(0, Worlds.unshieldedShip(640, 450)), inputs);
        double[] expected = new double[InputSet.DANGER.count()];
        expected[24] = 1;
        assertArrayEquals(expected, inputs, 0);
    }

    @Test
    void allInputsAreWithinOne() {
        double[] inputs = new double[InputSet.DANGER.count()];
        for (int seed = 0; seed < 50; seed++) {
            World world = new World(seed, 1000, Worlds.RULES);
            SeededRandom random = new SeededRandom(seed);
            for (int step = 0; step < 3600; step++) {
                senses.read(world, inputs);
                for (int i = 0; i < inputs.length; i++) {
                    if (!(inputs[i] >= -1 && inputs[i] <= 1)) {
                        throw new AssertionError(InputSet.DANGER.labels().get(i) + " is " + inputs[i]);
                    }
                }
                world.step(Controls.of(Turn.values()[random.nextInt(3)], random.nextBoolean(), true));
            }
        }
    }

    @Test
    void readingCreatesNoObjectsOfItsOwn() {
        World world = new World(1, 0, Worlds.RULES);
        double[] inputs = new double[InputSet.DANGER.count()];
        ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        senses.read(world, inputs);
        threads.getCurrentThreadAllocatedBytes();
        long before = threads.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < 10_000; i++) {
            senses.read(world, inputs);
        }
        long allocated = threads.getCurrentThreadAllocatedBytes() - before;
        // StrictMath.sin and cos each create an array of 32 bytes, unless the compiler removes it.
        assertTrue(allocated < 10_000 * 65, allocated + " bytes in 10,000 reads");
    }

    private double[] read(World world) {
        double[] inputs = new double[InputSet.DANGER.count()];
        senses.read(world, inputs);
        return inputs;
    }

    private static double near(double distance) {
        return 200 / (200 + distance);
    }
}
