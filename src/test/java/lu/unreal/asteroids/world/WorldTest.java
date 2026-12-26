package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.resting;
import static lu.unreal.asteroids.world.Worlds.shot;
import static lu.unreal.asteroids.world.Worlds.step;
import static lu.unreal.asteroids.world.Worlds.unshieldedShip;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

class WorldTest {
    private static final Controls FIRE = Controls.of(Turn.NONE, false, true);

    /** Keeps the level going when the other asteroids are gone. */
    private final Asteroid farAway = resting(AsteroidSize.LARGE, 300, 200);

    @Test
    void startsWithLevelOne() {
        World world = new World(7, World.NORMAL_EXTRA_SHIPS);
        assertEquals(1, world.level());
        assertEquals(Worlds.describe(Level.create(7, 1)), Worlds.describe(world.asteroids()));
        assertEquals(7, world.seed());
        assertEquals(640, world.ship().x());
        assertEquals(450, world.ship().y());
        assertSame(Controls.IDLE, world.lastControls());
        assertEquals(0, world.lastHitStep());
        assertThrows(IllegalArgumentException.class, () -> new World(7, -1));
    }

    @Test
    void countsTime() {
        World world = new World(7, 0);
        step(world, Controls.IDLE, 90);
        assertEquals(90, world.steps());
        assertEquals(1.5, world.seconds(), 1e-12);
    }

    @Test
    void outsideCannotChangeTheLists() {
        World world = new World(7, 0);
        assertThrows(UnsupportedOperationException.class, () -> world.asteroids().clear());
        assertThrows(UnsupportedOperationException.class, () -> world.shots().add(shot(0, 0, 0, 0)));
        assertThrows(UnsupportedOperationException.class, () -> world.pickups().clear());
    }

    @Test
    void gameOverIsFinal() {
        World world = new World(1, 0, unshieldedShip(640, 450),
                List.of(resting(AsteroidSize.LARGE, 640, 450), resting(AsteroidSize.TINY, 100, 100)),
                List.of(shot(85, 100, 300, 0)), List.of());
        world.step(FIRE);
        assertTrue(world.gameOver());
        assertEquals(1, world.shots().size());
        String atTheEnd = Worlds.describe(world);

        step(world, FIRE, 600);
        assertEquals(atTheEnd, Worlds.describe(world));
        assertEquals(1, world.steps());
        assertEquals(0, world.score());
    }

    @Test
    void lastAsteroidDestroyedBeforeItTouchesTheLastShip() {
        // The shot hits in the same step in which the asteroid would destroy the ship.
        World world = new World(1, 0, unshieldedShip(640, 450),
                List.of(resting(AsteroidSize.TINY, 640, 450)),
                List.of(shot(640, 450, 300, 0)), List.of());
        world.step(Controls.IDLE);
        assertFalse(world.gameOver());
        assertEquals(150, world.score());
        assertEquals(2, world.level());
    }

    @Test
    void newLevelPlacesNewShipAndRemovesShotsAndPickups() {
        Ship ship = unshieldedShip(100, 800);
        ship.take(WeaponType.SPREAD);
        World world = new World(1, 2, ship, List.of(resting(AsteroidSize.TINY, 100, 100)),
                List.of(shot(100, 100, 300, 0), shot(900, 100, 300, 0)),
                List.of(new Pickup(PickupType.SHIELD, 900, 700, 0, 0, 0)));
        world.step(Controls.IDLE);
        assertEquals(2, world.level());
        assertEquals(Worlds.describe(Level.create(1, 2)), Worlds.describe(world.asteroids()));
        assertTrue(world.shots().isEmpty());
        assertTrue(world.pickups().isEmpty());
        assertEquals(640, world.ship().x());
        assertTrue(world.ship().shielded());
        assertEquals(WeaponType.BASIC, world.ship().weapon().type());
        assertEquals(2, world.extraShips());
    }

    @Test
    void shotHitsAcrossTheEdge() {
        World world = Worlds.withShot(shot(1272, 100, 300, 0), resting(AsteroidSize.TINY, 2, 100), farAway);
        step(world, Controls.IDLE, 3);
        assertEquals(150, world.score());
        assertEquals(1, world.shotsHit());
        assertTrue(world.lastHitStep() >= 1 && world.lastHitStep() <= 3);
        assertTrue(world.shots().isEmpty());
    }

    @Test
    void shotHitsAnAsteroidWhoseCentreIsAcrossTheCorner() {
        World world = Worlds.withShot(shot(1262, 882, 60, 60), resting(AsteroidSize.LARGE, 10, 10), farAway);
        world.step(Controls.IDLE);
        assertEquals(1, world.shotsHit());
    }

    @Test
    void shipCollidesAcrossTheCorner() {
        World world = Worlds.with(0, unshieldedShip(1275, 895), resting(AsteroidSize.LARGE, 15, 15));
        world.step(Controls.IDLE);
        assertTrue(world.gameOver());
    }

    @Test
    void pickupIsTakenAcrossTheEdge() {
        Pickup near = new Pickup(PickupType.GATLING, 1270, 100, 0, 0, 0);
        World world = Worlds.withPickup(unshieldedShip(14, 100), near, farAway);
        world.step(Controls.IDLE);
        assertEquals(WeaponType.GATLING, world.ship().weapon().type());
        assertTrue(world.pickups().isEmpty());

        Pickup tooFar = new Pickup(PickupType.GATLING, 1270, 100, 0, 0, 0);
        World other = Worlds.withPickup(unshieldedShip(15, 100), tooFar, farAway);
        other.step(Controls.IDLE);
        assertEquals(1, other.pickups().size());
    }

    @Test
    void fastShotDoesNotSkipTinyAsteroid() {
        for (int offset = 0; offset < 20; offset++) {
            World world = Worlds.withShot(shot(500 + offset, 100, 1100, 0),
                    resting(AsteroidSize.TINY, 600, 100), farAway);
            step(world, Controls.IDLE, 8);
            assertEquals(150, world.score(), "offset " + offset);
        }
    }

    @Test
    void shotHitsTheNearestAsteroidOnly() {
        World world = Worlds.withShot(shot(585, 100, 3000, 0), resting(AsteroidSize.TINY, 620, 100),
                resting(AsteroidSize.TINY, 600, 100), farAway);
        world.step(Controls.IDLE);
        assertEquals(1, world.shotsHit());
        assertEquals(2, world.asteroids().size());
        assertEquals(620, world.asteroids().getFirst().x());
    }

    @Test
    void shotsExpire() {
        World world = Worlds.withShot(shot(100, 800, 0, 0), farAway);
        step(world, Controls.IDLE, 119);
        assertEquals(1, world.shots().size());
        world.step(Controls.IDLE);
        assertTrue(world.shots().isEmpty());
    }

    @Test
    void destroyedAsteroidSplits() {
        World world = Worlds.withShot(new Shot(300, 200, 0, 0, 75, 2), farAway);
        world.step(Controls.IDLE);
        assertEquals(75, world.score());
        assertEquals(2, world.asteroids().size());
        assertEquals(AsteroidSize.MEDIUM, world.asteroids().getFirst().size());
    }

    @Test
    void firingCountsEveryShot() {
        World world = Worlds.with(0, unshieldedShip(640, 450), farAway);
        world.ship().take(WeaponType.SPREAD);
        world.step(FIRE);
        assertEquals(5, world.shotsFired());
        assertEquals(5, world.shots().size());
        assertSame(FIRE, world.lastControls());
    }

    @Test
    void shipTouchedBetweenItsCornersIsLost() {
        // The centre lies 4 units outside the middle of the hull's right edge.
        double x = 6.83;
        double y = 1.15;
        Asteroid asteroid = resting(AsteroidSize.TINY, 640 + x, 450 + y);
        for (int i = 0; i < Ship.HULL_X.length; i++) {
            assertFalse(Polygons.contains(asteroid.outlineX(), asteroid.outlineY(),
                    Ship.HULL_X[i] - x, Ship.HULL_Y[i] - y));
        }
        World world = Worlds.with(0, unshieldedShip(640, 450), asteroid);
        world.step(Controls.IDLE);
        assertTrue(world.gameOver());
    }

    @Test
    void shipBesideAnAsteroidIsSafe() {
        World world = Worlds.with(0, unshieldedShip(640, 450), resting(AsteroidSize.TINY, 654, 450));
        world.step(Controls.IDLE);
        assertFalse(world.gameOver());
    }

    @Test
    void shieldBlocksCollisions() {
        World world = Worlds.with(0, new Ship(640, 450), resting(AsteroidSize.LARGE, 640, 450));
        step(world, Controls.IDLE, 179);
        assertFalse(world.gameOver());
        step(world, Controls.IDLE, 2);
        assertTrue(world.gameOver());
    }

    @Test
    void shieldPickupRestartsShield() {
        Ship ship = new Ship(640, 450);
        for (int i = 0; i < 120; i++) {
            ship.step(Controls.IDLE);
        }
        World world = Worlds.withPickup(ship, new Pickup(PickupType.SHIELD, 650, 450, 0, 0, 0), farAway);
        world.step(Controls.IDLE);
        assertEquals(179.0 / 60, world.ship().shieldSecondsLeft(), 1e-9);
    }

    @Test
    void fourShipsInTotal() {
        World world = Worlds.with(World.NORMAL_EXTRA_SHIPS, unshieldedShip(640, 450),
                resting(AsteroidSize.LARGE, 640, 450));
        int shipsLost = 0;
        while (!world.gameOver()) {
            Ship before = world.ship();
            world.step(Controls.IDLE);
            if (world.gameOver() || world.ship() != before) {
                shipsLost++;
            }
            assertTrue(world.steps() < 1000);
        }
        assertEquals(4, shipsLost);
        assertEquals(0, world.extraShips());
    }

    @Test
    void dropsPickupsAtTheStatedRates() {
        int destroyed = 20_000;
        int[] counts = new int[PickupType.values().length];
        for (int seed = 0; seed < destroyed; seed++) {
            World world = new World(seed, 0, new Ship(640, 450),
                    List.of(resting(AsteroidSize.TINY, 100, 100), farAway),
                    List.of(shot(100, 100, 0, 0)), List.of());
            world.step(Controls.IDLE);
            for (Pickup pickup : world.pickups()) {
                counts[pickup.type().ordinal()]++;
            }
        }
        assertEquals(0.016, (double) counts[PickupType.DOUBLE.ordinal()] / destroyed, 0.003);
        assertEquals(0.014, (double) counts[PickupType.GATLING.ordinal()] / destroyed, 0.003);
        assertEquals(0.010, (double) counts[PickupType.SPREAD.ordinal()] / destroyed, 0.003);
        assertEquals(0.030, (double) counts[PickupType.SHIELD.ordinal()] / destroyed, 0.005);
    }

    @Test
    void hullTurnsWithTheShip() {
        // The nose of the turned ship points down and to the left. Mirrored, it would miss the asteroid.
        Ship ship = unshieldedShip(640, 450);
        Worlds.fly(ship, Controls.of(Turn.RIGHT, false, false), 12);
        Vector aheadOfNose = new Vector(0, 13).rotated(ship.angle());
        Vector mirrored = new Vector(0, 13).rotated(-ship.angle());

        World hit = Worlds.with(0, ship, resting(AsteroidSize.TINY, 640 + aheadOfNose.x(), 450 + aheadOfNose.y()));
        hit.step(Controls.IDLE);
        assertTrue(hit.gameOver());

        World miss = Worlds.with(0, ship, resting(AsteroidSize.TINY, 640 + mirrored.x(), 450 + mirrored.y()));
        miss.step(Controls.IDLE);
        assertFalse(miss.gameOver());
    }

    @Test
    void fastAsteroidDoesNotSkipARestingShot() {
        // It moves 40 units in the step, from one side of the shot to the other.
        World world = Worlds.withShot(shot(500, 100, 0, 0),
                Worlds.moving(AsteroidSize.TINY, 480, 100, 2400, 0), farAway);
        world.step(Controls.IDLE);
        assertEquals(1, world.shotsHit());
    }

    @Test
    void newPartsAreHitFromTheNextStepOn() {
        // Both parts of the large asteroid cover its centre.
        World world = new World(1, 0, new Ship(640, 450), List.of(farAway),
                List.of(new Shot(300, 200, 0, 0, 75, 2), new Shot(300, 200, 0, 0, 1, 2)), List.of());
        world.step(Controls.IDLE);
        assertEquals(1, world.shotsHit());
        assertEquals(1, world.shots().size());
        world.step(Controls.IDLE);
        assertEquals(2, world.shotsHit());
    }

    @Test
    void splittingAndPickupsUseTheirOwnRandomStreams() {
        int drops = 0;
        for (int seed = 0; seed < 100; seed++) {
            World world = destroyFarAway(seed);
            List<Asteroid> expectedParts = new ArrayList<>();
            farAway.split(SeededRandom.derived(seed, 3), expectedParts);
            assertEquals(Worlds.describe(expectedParts), Worlds.describe(world.asteroids()));

            boolean expectedDrop = SeededRandom.derived(seed, 2).nextDouble() < 0.07;
            assertEquals(expectedDrop, !world.pickups().isEmpty(), "seed " + seed);
            drops += expectedDrop ? 1 : 0;
        }
        assertTrue(drops > 0);
    }

    @Test
    void pickupAppearsWhereTheAsteroidWas() {
        int drops = 0;
        for (int seed = 0; seed < 100; seed++) {
            for (Pickup pickup : destroyFarAway(seed).pickups()) {
                // It has already moved for one step, at no more than 30 units/s.
                assertEquals(300, pickup.x(), 0.5);
                assertEquals(200, pickup.y(), 0.5);
                drops++;
            }
        }
        assertTrue(drops > 0);
    }

    /** Destroys the asteroid at (300, 200) in the first step. */
    private World destroyFarAway(long seed) {
        World world = new World(seed, 0, new Ship(640, 450), List.of(resting(AsteroidSize.LARGE, 300, 200)),
                List.of(new Shot(300, 200, 0, 0, 75, 2)), List.of());
        world.step(Controls.IDLE);
        return world;
    }

    @Test
    void pickupMovesAndSpins() {
        World world = Worlds.withPickup(new Ship(640, 450),
                new Pickup(PickupType.SPREAD, 1279.5, 100, 60, -30, 0.6), farAway);
        world.step(Controls.IDLE);
        Pickup pickup = world.pickups().getFirst();
        assertEquals(0.5, pickup.x(), 1e-9);
        assertEquals(99.5, pickup.y(), 1e-9);
        assertEquals(0.01, pickup.angle(), 1e-9);
    }

    @Test
    void shieldedShipCanFire() {
        World world = Worlds.with(0, new Ship(640, 450), farAway);
        world.step(FIRE);
        assertTrue(world.ship().shielded());
        assertEquals(1, world.shots().size());
    }
}
