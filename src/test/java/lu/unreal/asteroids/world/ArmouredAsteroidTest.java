package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static lu.unreal.asteroids.world.Worlds.armouredRules;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

class ArmouredAsteroidTest {
    private final SeededRandom random = new SeededRandom(1);

    @Test
    void entersOnAnEdgeFarFromTheShipAndFliesAtIt() {
        for (double safeDistance : new double[] {0, 350, 500}) {
            Rules rules = armouredRules("levels.armouredAsteroids.safeDistance = " + safeDistance);
            for (double shipX : new double[] {0, 5, 640, 1275}) {
                for (double shipY : new double[] {0, 5, 450, 895}) {
                    for (int i = 0; i < 100; i++) {
                        Asteroid asteroid = Level.armoured(rules, 1, new Ship(rules, shipX, shipY), random);
                        assertTrue(asteroid.x() == 0 || asteroid.y() == 0);
                        Vector toShip = new Vector(Field.deltaX(asteroid.x(), shipX),
                                Field.deltaY(asteroid.y(), shipY));
                        assertTrue(toShip.length() - asteroid.outerRadius() >= safeDistance);
                        Vector way = toShip.times(100 / toShip.length());
                        assertEquals(way.x(), asteroid.velocityX(), 1e-9);
                        assertEquals(way.y(), asteroid.velocityY(), 1e-9);
                    }
                }
            }
        }
    }

    @Test
    void hitsAShipThatStays() {
        for (int seed = 0; seed < 50; seed++) {
            World world = empty(seed, armouredRules("levels.armouredAsteroids.perLevel = 1"));
            Worlds.step(world, Controls.IDLE, 60);
            Asteroid asteroid = armoured(world).getFirst();
            double far = new Vector(Field.deltaX(640, asteroid.x()), Field.deltaY(450, asteroid.y())).length();
            Worlds.step(world, Controls.IDLE, 800);
            assertTrue(world.gameOver());
            assertEquals(1 + (far - 62) / 100, world.seconds(), 0.3);
        }
    }

    @Test
    void doesNotFollowTheShip() {
        World world = empty(1, armouredRules("levels.armouredAsteroids.perLevel = 1"));
        Worlds.step(world, Controls.IDLE, 60);
        Asteroid asteroid = armoured(world).getFirst();
        double velocityX = asteroid.velocityX();
        double velocityY = asteroid.velocityY();
        Worlds.step(world, Controls.of(Turn.RIGHT, true, false), 100);
        assertNotEquals(640, world.ship().x(), 10);
        assertEquals(velocityX, armoured(world).getFirst().velocityX());
        assertEquals(velocityY, armoured(world).getFirst().velocityY());
    }

    @Test
    void entersAtTheStatedTimes() {
        Rules rules = armouredRules("levels.armouredAsteroids.perLevel = 3", "ship.startShieldSeconds = 60");
        World world = empty(1, rules);
        int[] expected = {0, 1, 1, 2, 2, 3, 3, 3, 3, 3};
        Worlds.step(world, Controls.IDLE, 59);
        for (int count : expected) {
            assertEquals(count, armoured(world).size(), "after " + world.steps() + " steps");
            Worlds.step(world, Controls.IDLE, 60);
        }
    }

    @Test
    void everyLevelHasItsOwnFromTheFirstOne() {
        // Everything breaks at the first hit, and the ship can't be lost.
        Rules rules = armouredRules("levels.armouredAsteroids.firstLevel = 2", "ship.startShieldSeconds = 3600",
                "asteroids.armoured.hitPoints = 1");
        World world = new World(1, 0, rules);
        int[] entered = new int[4];
        long levelStart = 0;
        long firstEntry = 0;
        while (world.level() < 4) {
            int level = world.level();
            int before = armoured(world).size();
            world.step(Controls.of(Turn.RIGHT, false, true));
            if (world.level() != level) {
                levelStart = world.steps();
            } else if (armoured(world).size() > before) {
                entered[level]++;
                if (level == 2 && entered[level] == 1) {
                    firstEntry = world.steps() - levelStart;
                }
            }
        }
        assertEquals(60, firstEntry, "steps from the start of level 2 to its first one");
        assertEquals(List.of(0, 2, 2), List.of(entered[1], entered[2], entered[3]));
    }

    @Test
    void getsFasterWithTheLevels() {
        Ship ship = new Ship(RULES, 640, 450);
        Asteroid asteroid = Level.armoured(armouredRules(), 4, ship, random);
        assertEquals(130, new Vector(asteroid.velocityX(), asteroid.velocityY()).length(), 1e-9);
    }

    @Test
    void breaksIntoTwoNormalOnesAndGivesItsPoints() {
        Rules rules = armouredRules();
        Asteroid asteroid = Asteroid.armoured(rules, 100, 100, 0, 0, 0, random);
        assertTrue(asteroid.armoured());
        assertEquals(77, asteroid.points());
        assertFalse(asteroid.damage(450));
        assertEquals(0.25, asteroid.hitPointShare());
        assertFalse(asteroid.damage(149));
        assertTrue(asteroid.damage(1));
        List<Asteroid> parts = new ArrayList<>();
        asteroid.split(random, parts);
        assertEquals(2, parts.size());
        for (Asteroid part : parts) {
            assertFalse(part.armoured());
            assertEquals(AsteroidSize.MEDIUM, part.size());
            assertTrue(part.damage(40));
        }
    }

    @Test
    void nothingElseChangesUntilTheFirstOneEnters() {
        World with = new World(5, 0, armouredRules());
        World without = new World(5, 0, RULES);
        Controls controls = Controls.of(Turn.RIGHT, false, true);
        Worlds.step(with, controls, 59);
        Worlds.step(without, controls, 59);
        assertEquals(Worlds.describe(without), Worlds.describe(with));
        with.step(controls);
        without.step(controls);
        assertNotEquals(Worlds.describe(without), Worlds.describe(with));
    }

    /** A level whose only asteroid is tiny, rests in a corner and is never hit. */
    private static World empty(long seed, Rules rules) {
        return new World(seed, 0, rules, new Ship(rules, 640, 450),
                List.of(new Asteroid(rules, AsteroidSize.TINY, 20, 20, 0, 0, 0, new SeededRandom(1))),
                List.of(), List.of());
    }

    private static List<Asteroid> armoured(World world) {
        return world.asteroids().stream().filter(Asteroid::armoured).toList();
    }
}
