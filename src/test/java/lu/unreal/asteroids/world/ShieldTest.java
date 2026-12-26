package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.rulesWith;
import static lu.unreal.asteroids.world.Worlds.step;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

/** The shield of a pickup, and how it goes together with the shield of a new ship. */
class ShieldTest {
    /** Every destroyed asteroid would drop something, if it was allowed to. */
    private static final Rules RULES = rulesWith("ship.startShieldSeconds = 0.5", "drops.shieldChance = 1",
            "drops.weaponChance = 0", "asteroids.large.points = 7", "asteroids.tiny.points = 11");

    /** Keeps the level going. */
    private final Asteroid farAway = asteroid(AsteroidSize.TINY, 100, 100, 0);

    @Test
    void lastsUntilTheFirstImpactAndDestroysTheAsteroidWithoutATrace() {
        Asteroid coming = asteroid(AsteroidSize.LARGE, 640, 200, 1);
        World world = world(0, holding(true), farAway, coming);
        step(world, Controls.IDLE, 6000); // It moves 100 units in this time.
        assertTrue(world.ship().holdsShield());
        assertEquals(2, world.asteroids().size());

        while (world.ship().holdsShield()) {
            world.step(Controls.IDLE);
        }
        assertEquals(List.of(farAway), world.asteroids());
        assertEquals(List.of(), world.pickups());
        assertEquals(7, world.score());
        assertEquals(0, world.shotsHit());
        assertEquals(0, world.lastHitStep());
        step(world, Controls.IDLE, 100);
        assertFalse(world.gameOver());
    }

    @Test
    void destroysEverythingThatTouchesInTheSameStep() {
        World world = world(0, holding(true), asteroid(AsteroidSize.LARGE, 640, 450, 0), farAway,
                asteroid(AsteroidSize.TINY, 640, 450, 0));
        world.step(Controls.IDLE);
        assertEquals(List.of(farAway), world.asteroids());
        assertEquals(18, world.score());
        assertFalse(world.ship().holdsShield());
        assertFalse(world.gameOver());
    }

    @Test
    void onlyOneImpactIsBlocked() {
        World world = world(1, holding(true), asteroid(AsteroidSize.LARGE, 640, 450, 0), farAway,
                asteroid(AsteroidSize.LARGE, 640, 300, 50));
        Ship ship = world.ship();
        world.step(Controls.IDLE);
        assertSame(ship, world.ship());
        while (world.ship() == ship) {
            assertTrue(world.steps() < 1000);
            world.step(Controls.IDLE);
        }
        assertEquals(0, world.extraShips());
        assertFalse(world.ship().holdsShield());
        assertEquals(7, world.score());
    }

    @Test
    void secondPickupAddsNothing() {
        Ship ship = holding(true);
        World world = new World(1, 1, RULES, ship, List.of(farAway), List.of(),
                List.of(Worlds.pickup(PickupType.SHIELD, 640, 450)));
        world.step(Controls.IDLE);
        assertTrue(world.pickups().isEmpty());
        assertTrue(ship.holdsShield());
        ship.loseShield();
        assertFalse(ship.holdsShield());
    }

    @Test
    void newShipsShieldBlocksWithoutUsingUpTheHeldOne() {
        Ship ship = holding(false);
        World world = world(0, ship, asteroid(AsteroidSize.LARGE, 640, 450, 0), farAway);
        step(world, Controls.IDLE, 29);
        assertTrue(ship.shielded());
        assertTrue(ship.holdsShield());
        assertEquals(2, world.asteroids().size());
        assertEquals(0, world.score());

        world.step(Controls.IDLE);
        assertFalse(ship.shielded());
        assertFalse(ship.holdsShield());
        assertEquals(List.of(farAway), world.asteroids());
        assertFalse(world.gameOver());
    }

    @Test
    void impactOnTheLastAsteroidStartsTheNextLevelWithoutTheShield() {
        World world = world(0, holding(true), asteroid(AsteroidSize.LARGE, 640, 450, 0));
        world.step(Controls.IDLE);
        assertEquals(2, world.level());
        assertEquals(7, world.score());
        assertFalse(world.ship().holdsShield());
        assertTrue(world.ship().shielded());
        assertEquals(Worlds.describe(Level.create(RULES, 1, 2)), Worlds.describe(world.asteroids()));
    }

    @Test
    void lastsAcrossALevelChange() {
        Ship ship = holding(true);
        World world = new World(1, 0, RULES, ship, List.of(farAway), List.of(new Shot(100, 100, 0, 0, 1000, 1)),
                List.of());
        world.step(Controls.IDLE);
        assertEquals(2, world.level());
        assertNotSame(ship, world.ship());
        assertTrue(world.ship().holdsShield());
        assertTrue(world.ship().shielded());
    }

    @Test
    void newShipAfterALossHasNoHeldShield() {
        Ship ship = holding(true);
        ship.loseShield();
        World world = world(1, ship, asteroid(AsteroidSize.LARGE, 640, 450, 0), farAway);
        world.step(Controls.IDLE);
        assertEquals(0, world.extraShips());
        assertFalse(world.ship().holdsShield());
        assertTrue(world.ship().shielded());
    }

    private static Asteroid asteroid(AsteroidSize size, double x, double y, double velocityY) {
        return new Asteroid(RULES, size, x, y, 0, velocityY, 0, new SeededRandom(1));
    }

    private static World world(int extraShips, Ship ship, Asteroid... asteroids) {
        return new World(1, extraShips, RULES, ship, List.of(asteroids), List.of(), List.of());
    }

    /** A resting ship with the shield of a pickup, after or during the time of its first shield. */
    private static Ship holding(boolean afterStart) {
        Ship ship = new Ship(RULES, 640, 450);
        while (afterStart && ship.shielded()) {
            ship.step(Controls.IDLE);
        }
        ship.takeShield();
        return ship;
    }
}
