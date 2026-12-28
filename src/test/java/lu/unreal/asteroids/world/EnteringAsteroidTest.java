package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static lu.unreal.asteroids.world.Worlds.armouredRules;
import static lu.unreal.asteroids.world.Worlds.rulesWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

class EnteringAsteroidTest {
    private static final double[] SHIP_X = {0, 5, 60, 640, 1000, 1275};
    private static final double[] SHIP_Y = {0, 5, 60, 450, 700, 895};

    private final SeededRandom random = new SeededRandom(1);

    @Test
    void startsJustOutsideAndIsSoonCompletelyInside() {
        forManyShips((ship, asteroid) -> {
            assertFalse(asteroid.visible(), "at the start");
            assertTrue(asteroid.enteringX() != asteroid.enteringY(), "over one edge");
            asteroid.step();
            assertTrue(asteroid.visible(), "after one step");
            int steps = 1;
            while (asteroid.enteringX() || asteroid.enteringY()) {
                asteroid.step();
                steps++;
                assertTrue(steps < 60 * 6, "still not inside");
            }
            for (int i = 0; i < asteroid.corners(); i++) {
                double x = asteroid.x() + asteroid.cornerX(i);
                double y = asteroid.y() + asteroid.cornerY(i);
                assertTrue(x > 0 && x < Field.WIDTH && y > 0 && y < Field.HEIGHT, "inside");
            }
        });
    }

    @Test
    void isFarFromTheShipWhenItAppears() {
        for (double safeDistance : new double[] {0, 350, 500}) {
            forManyShips(armouredRules("levels.armouredAsteroids.safeDistance = " + safeDistance,
                    "survival.safeDistance = " + safeDistance), (ship, asteroid) -> {
                        asteroid.step();
                        double distance = Math.hypot(Field.deltaX(asteroid.x(), ship.x()),
                                Field.deltaY(asteroid.y(), ship.y()));
                        assertTrue(distance - asteroid.outerRadius() >= safeDistance);
                    });
        }
    }

    @Test
    void armouredOneFliesAtTheShipWithoutCrossingAnotherEdge() {
        forManyShips((ship, asteroid) -> {
            if (asteroid.armoured()) {
                double x = ship.x() - asteroid.x();
                double y = ship.y() - asteroid.y();
                double seconds = Math.hypot(x, y) / 100;
                assertEquals(x, asteroid.velocityX() * seconds, 1e-6);
                assertEquals(y, asteroid.velocityY() * seconds, 1e-6);
            }
        });
    }

    @Test
    void armouredOneTakesTheShortestWayUnlessTheShipIsInACorner() {
        Rules rules = armouredRules();
        for (double[] place : new double[][] {{640, 450}, {5, 450}, {640, 895}, {200, 700}, {1275, 300}}) {
            Ship ship = new Ship(rules, place[0], place[1]);
            for (int i = 0; i < 200; i++) {
                Asteroid asteroid = Level.armoured(rules, 1, ship, random);
                // From where it comes over the edge.
                while (asteroid.x() < 0 || asteroid.x() > Field.WIDTH || asteroid.y() < 0
                        || asteroid.y() > Field.HEIGHT) {
                    asteroid.step();
                }
                assertTrue(Math.abs(asteroid.x() - ship.x()) <= Field.WIDTH / 2);
                assertTrue(Math.abs(asteroid.y() - ship.y()) <= Field.HEIGHT / 2);
            }
        }
    }

    @Test
    void comesFromAllSides() {
        Ship ship = new Ship(RULES, 640, 450);
        int[] armoured = new int[4];
        int[] normal = new int[4];
        for (int i = 0; i < 400; i++) {
            armoured[side(Level.armoured(armouredRules(), 1, ship, random))]++;
            normal[side(Level.entering(RULES, ship, random))]++;
        }
        for (int side = 0; side < 4; side++) {
            assertTrue(armoured[side] > 40 && normal[side] > 40, "side " + side);
        }
    }

    private static int side(Asteroid asteroid) {
        return asteroid.x() < 0 ? 0 : asteroid.x() > Field.WIDTH ? 1 : asteroid.y() < 0 ? 2 : 3;
    }

    @Test
    void asteroidsThatNeverMoveRestOnTheEdge() {
        Ship ship = new Ship(RULES, 640, 450);
        Asteroid armoured = Level.armoured(armouredRules("levels.armouredAsteroids.startSpeed = 0"), 1, ship, random);
        Asteroid normal = Level.entering(rulesWith("survival.speed = 0"), ship, random);
        assertTrue(armoured.visible() && normal.visible());
        assertEquals(0, Math.hypot(armoured.velocityX(), armoured.velocityY()));
        assertFalse(normal.enteringX() || normal.enteringY());
    }

    @Test
    void shipIsLostOnlyWhereTheAsteroidIsVisible() {
        assertTrue(lost(20, 450), "ship in front of the edge where it enters");
        assertFalse(lost(1265, 450), "opposite side");
        // With its centre on the edge, the asteroid would reach there too if it was no longer entering.
        World wrapped = Worlds.with(0, Worlds.unshieldedShip(1265, 450), Worlds.resting(AsteroidSize.LARGE, 0, 450));
        wrapped.step(Controls.IDLE);
        assertTrue(wrapped.gameOver());
        assertTrue(lost(1279, 450), "half of the ship is drawn at the other edge, inside the asteroid");
    }

    @Test
    void theInvisiblePartOfAnAsteroidCannotKill() {
        int touchedOutside = 0;
        for (int y = 380; y < 520; y++) {
            Asteroid asteroid = Worlds.entering(AsteroidSize.LARGE, 450, 60, 8);
            Ship ship = Worlds.unshieldedShip(0, y);
            World world = Worlds.with(0, ship, asteroid);
            world.step(Controls.IDLE);
            // The ship at angle 0. Half of it is outside too, and is drawn at the opposite edge.
            double[] hullX = new double[4];
            double[] hullY = new double[4];
            for (int i = 0; i < 4; i++) {
                hullX[i] = Ship.HULL_X[i] - asteroid.x();
                hullY[i] = Ship.HULL_Y[i] + y - asteroid.y();
            }
            boolean touches = Polygons.touch(hullX, hullY, asteroid.outlineX(), asteroid.outlineY());
            assertTrue(touches || !world.gameOver());
            if (touches && !world.gameOver()) {
                touchedOutside++;
            }
        }
        assertTrue(touchedOutside > 0);
    }

    private static boolean lost(double shipX, double shipY) {
        World world = Worlds.with(0, Worlds.unshieldedShip(shipX, shipY), halfInside());
        world.step(Controls.IDLE);
        return world.gameOver();
    }

    @Test
    void shotsHitOnlyWhereTheAsteroidIsVisible() {
        assertTrue(hits(Worlds.shot(70, 450, -300, 0)), "from inside");
        assertFalse(hits(Worlds.shot(1210, 450, 300, 0), 13), "before it crosses the opposite edge");
        assertTrue(hits(Worlds.shot(1210, 450, 300, 0), 20), "once it has crossed the edge");
        assertFalse(hits(Worlds.shot(1240, 450, -300, 0), 20), "away from the opposite edge");
    }

    private static boolean hits(Shot shot) {
        return hits(shot, 10);
    }

    private static boolean hits(Shot shot, int steps) {
        World world = Worlds.withShot(shot, halfInside());
        Worlds.step(world, Controls.IDLE, steps);
        return world.shotsHit() > 0;
    }

    @Test
    void theDentBetweenTwoVisibleTipsIsEmpty() {
        int dents = 0;
        for (int seed = 1; seed <= 60; seed++) {
            for (int steps = 1; steps < 40; steps += 6) {
                for (int y = 380; y <= 520; y += 7) {
                    // It crosses the edge within the step, at y.
                    Shot shot = new Shot(1277.5, y, 300, 0, 1, 2);
                    Asteroid asteroid = armoured(seed, 100, steps);
                    World world = Worlds.withShot(shot, asteroid);
                    world.step(Controls.IDLE);
                    boolean hit = false;
                    boolean nearTips = false;
                    for (double x = 0; x <= 2.5; x += 0.05) {
                        hit |= Polygons.contains(asteroid.outlineX(), asteroid.outlineY(), x - asteroid.x(),
                                y - asteroid.y());
                        nearTips |= Polygons.contains(asteroid.outlineX(), asteroid.outlineY(),
                                x + 2 - asteroid.x(), y - asteroid.y());
                    }
                    if (!hit && !nearTips) {
                        assertEquals(0, world.shotsHit(), "seed " + seed + ", steps " + steps + ", y " + y);
                        dents++;
                    }
                }
            }
        }
        assertTrue(dents > 0);
        // The outline of this one has two tips there.
        World world = Worlds.withShot(new Shot(1277.5, 450, 300, 0, 1, 2), armoured(14, 100, 1));
        world.step(Controls.IDLE);
        assertEquals(0, world.shotsHit());
    }

    @Test
    void nothingAtTheOppositeEdgeIsHitHoweverFastItIs() {
        for (double speed : new double[] {55, 100, 1000, 5000}) {
            for (int steps = 0; steps < 60; steps++) {
                Asteroid asteroid = armoured(3, speed, 0);
                for (int i = 0; i < steps && asteroid.x() < 0; i++) {
                    asteroid.step();
                }
                // The hull ends just before the edge.
                World world = Worlds.with(0, Worlds.unshieldedShip(1273.9, 455), asteroid);
                world.step(Controls.IDLE);
                assertFalse(asteroid.enteringX() && world.gameOver(), "speed " + speed + ", steps " + steps);
            }
        }
    }

    private static Asteroid armoured(int seed, double speed, int steps) {
        Asteroid asteroid = Asteroid.armoured(armouredRules(), 0, 0, speed, 0, 0, new SeededRandom(seed));
        assertTrue(asteroid.startOutside(0, 450, true, speed));
        for (int i = 0; i < steps; i++) {
            asteroid.step();
        }
        return asteroid;
    }

    @Test
    void extremeRulesStillGiveAnAsteroid() {
        for (String speed : new String[] {"1e-15", "0.00001", "0.01", "1", "1000"}) {
            for (int level : new int[] {1, 31, 91}) {
                Rules rules = armouredRules("levels.armouredAsteroids.safeDistance = 500",
                        "survival.safeDistance = 500", "levels.armouredAsteroids.startSpeed = " + speed,
                        "survival.speed = " + speed, "levels.maxSpeedFactor = 10");
                for (double[] place : new double[][] {{320, 100}, {320, 225}, {640, 450}, {5, 5}}) {
                    Ship ship = new Ship(rules, place[0], place[1]);
                    assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
                        Asteroid armoured = Level.armoured(rules, level, ship, new SeededRandom(1));
                        Asteroid normal = Level.entering(rules, ship, new SeededRandom(1));
                        for (Asteroid asteroid : List.of(armoured, normal)) {
                            double distance = Math.hypot(Field.deltaX(asteroid.x(), ship.x()),
                                    Field.deltaY(asteroid.y(), ship.y()));
                            assertTrue(distance - asteroid.outerRadius() >= 500);
                        }
                    });
                }
            }
        }
    }

    @Test
    void partsOfAnEnteringAsteroidComeInToo() {
        for (int i = 0; i < 2000; i++) {
            Asteroid parent = Level.armoured(armouredRules(), 1,
                    new Ship(RULES, random.nextDouble() * Field.WIDTH, random.nextDouble() * Field.HEIGHT), random);
            while (!parent.visible() || random.nextDouble() < 0.95 && (parent.enteringX() || parent.enteringY())) {
                parent.step();
            }
            List<Asteroid> parts = new ArrayList<>();
            parent.split(random, parts);
            assertEquals(2, parts.size());
            for (Asteroid part : parts) {
                assertEquals(10, Math.hypot(part.wayX(parent.x()), part.wayY(parent.y())), 1e-9);
                for (int steps = 0; part.enteringX() || part.enteringY(); steps++) {
                    assertTrue(steps < 60 * 7, "still not inside");
                    part.step();
                }
                assertTrue(part.x() >= 0 && part.x() < Field.WIDTH && part.y() >= 0 && part.y() < Field.HEIGHT);
            }
        }
    }

    @Test
    void pickupAndPointsOfAnEnteringAsteroidAreInside() {
        Rules rules = rulesWith("drops.weaponChance = 1", "drops.shieldChance = 0");
        Asteroid asteroid = Worlds.entering(AsteroidSize.TINY, 450, 60, 3);
        assertTrue(asteroid.visible() && asteroid.x() < 0);
        World world = new World(1, 0, rules, new Ship(rules, 640, 450),
                List.of(asteroid, Worlds.resting(AsteroidSize.TINY, 1000, 700)), List.of(new Shot(4, 450, -300, 0, 1000, 2)), List.of());
        world.step(Controls.IDLE);
        assertEquals(1, world.shotsHit());
        assertEquals(25, world.pickups().getFirst().x(), 1);
        assertEquals(450, world.pickups().getFirst().y(), 1);
        AsteroidPoints points = world.recentAsteroidPoints().iterator().next();
        assertEquals(25, points.x());
        assertEquals(450, points.y(), 1);
    }

    /** A large asteroid that comes in over the left edge, with its centre close to the edge. */
    private static Asteroid halfInside() {
        Asteroid asteroid = Worlds.entering(AsteroidSize.LARGE, 450, 60, 0);
        while (asteroid.x() < 0) {
            asteroid.step();
        }
        return asteroid;
    }

    private void forManyShips(BiConsumer<Ship, Asteroid> test) {
        forManyShips(armouredRules(), test);
    }

    private void forManyShips(Rules rules, BiConsumer<Ship, Asteroid> test) {
        for (double x : SHIP_X) {
            for (double y : SHIP_Y) {
                Ship ship = new Ship(rules, x, y);
                for (int i = 0; i < 100; i++) {
                    test.accept(ship, Level.armoured(rules, 1, ship, random));
                    test.accept(ship, Level.entering(rules, ship, random));
                }
            }
        }
    }
}
