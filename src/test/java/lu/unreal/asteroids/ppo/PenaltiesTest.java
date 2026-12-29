package lu.unreal.asteroids.ppo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Field;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

/** The penalty for being close to an asteroid. {@link SideBySideGamesTest} has the others. */
class PenaltiesTest {
    /** 600 points a second when touching, and nothing from 100 units on. */
    private static final Penalties CLOSE = new Penalties(0, 0, 600, 100, 0);
    private static final double EXACT = 1e-9;

    /** A resting asteroid to the right of a place, with so much space between it and a ship there. */
    private static Asteroid beside(double x, double y, double space) {
        double reach = Worlds.resting(AsteroidSize.MEDIUM, 0, 0).outerRadius() + Ship.HULL_RADIUS;
        return Worlds.resting(AsteroidSize.MEDIUM, x + reach + space, y);
    }

    private static World world(double space) {
        return Worlds.with(0, Worlds.unshieldedShip(300, 300), beside(300, 300, space));
    }

    @Test
    void closenessCostsMoreTheNearerTheAsteroidIs() {
        assertEquals(25, Penalties.freeSpace(world(25)), EXACT);
        assertEquals(600, CLOSE.closenessPerSecond(world(0)), EXACT);
        assertEquals(450, CLOSE.closenessPerSecond(world(25)), EXACT);
        assertEquals(300, CLOSE.closenessPerSecond(world(50)), EXACT);
        assertEquals(0, CLOSE.closenessPerSecond(world(100)), EXACT);
        assertEquals(0, CLOSE.closenessPerSecond(world(300)));
        assertEquals(600, CLOSE.closenessPerSecond(world(-20)), EXACT, "the circles overlap");
    }

    @Test
    void onlyTheNearestAsteroidCounts() {
        World world = Worlds.with(0, Worlds.unshieldedShip(300, 300), beside(300, 300, 60), beside(300, 300, 25),
                beside(300, 300, 80));
        assertEquals(450, CLOSE.closenessPerSecond(world), EXACT);
        World none = Worlds.with(0, Worlds.unshieldedShip(300, 300));
        assertEquals(0, CLOSE.closenessPerSecond(none));
        assertEquals(0, CLOSE.reward(0, none, 4, false));
    }

    @Test
    void armouredAsteroidsCountLikeOthers() {
        Asteroid armoured = Worlds.armoured(500, 300, 0);
        double space = 200 - armoured.outerRadius() - Ship.HULL_RADIUS;
        World world = Worlds.with(0, Worlds.unshieldedShip(300, 300), armoured);
        assertEquals(space, Penalties.freeSpace(world), EXACT);
        assertTrue(new Penalties(0, 0, 600, 400, 0).closenessPerSecond(world) > 0);
    }

    @Test
    void theEdgeIsNoWallExceptForEnteringAsteroids() {
        World across = Worlds.with(0, Worlds.unshieldedShip(Field.WIDTH - 5, 300),
                beside(Field.WIDTH - 5, 300, 40));
        assertEquals(40, Penalties.freeSpace(across), EXACT);

        Asteroid entering = Worlds.entering(AsteroidSize.MEDIUM, 300, 60, 20);
        assertTrue(entering.enteringX() && entering.visible());
        World opposite = Worlds.with(0, Worlds.unshieldedShip(Field.WIDTH - 5, 300), entering);
        assertTrue(Penalties.freeSpace(opposite) > 1000);
        World near = Worlds.with(0, Worlds.unshieldedShip(100, 300), entering);
        assertEquals(100 - entering.x() - entering.outerRadius() - Ship.HULL_RADIUS, Penalties.freeSpace(near), 1e-6);

        Asteroid outside = Worlds.entering(AsteroidSize.MEDIUM, 300, 60, 0);
        assertTrue(!outside.visible());
        World hidden = Worlds.with(0, Worlds.unshieldedShip(20, 300), outside);
        assertEquals(Double.POSITIVE_INFINITY, Penalties.freeSpace(hidden));
        assertEquals(0, CLOSE.closenessPerSecond(hidden));
    }

    @Test
    void closenessCostsNothingWithAShield() {
        World start = Worlds.with(0, Worlds.ship(300, 300), beside(300, 300, 0));
        assertEquals(0, CLOSE.closenessPerSecond(start));
        World pickup = world(0);
        Worlds.giveShield(pickup.ship());
        assertEquals(0, CLOSE.closenessPerSecond(pickup));
    }

    @Test
    void aDecisionCostsWhatItsTimeCosts() {
        World world = world(50);
        assertEquals(-20, CLOSE.reward(0, world, 4, false), EXACT);
        assertEquals(-5, CLOSE.reward(0, world, 1, false), EXACT);
        assertEquals(100 - 7 - 20, new Penalties(0, 7, 600, 100, 0).reward(100, world, 4, true), EXACT);
        assertEquals(100, Penalties.NONE.reward(100, world, 4, true));
    }

    @Test
    void closenessHasLimits() {
        assertThrows(IllegalArgumentException.class, () -> new Penalties(0, 0, -1, 100, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new Penalties(0, 0, Penalties.LARGEST_FOR_CLOSENESS + 1, 100, 0));
        assertThrows(IllegalArgumentException.class, () -> new Penalties(0, 0, 1, Penalties.SHORTEST_DISTANCE - 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Penalties(0, 0, 1, Penalties.LONGEST_DISTANCE + 1, 0));
        assertEquals(Penalties.NONE, new Penalties(0, 0, 0, 100, 30), "without a penalty, the others mean nothing");
        assertEquals(30, new Penalties(0, 0, 1, 100, 30).afterRound());
    }
}
