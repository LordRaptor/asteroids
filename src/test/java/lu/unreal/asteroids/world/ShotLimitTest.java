package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.rulesWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The limit of shots in flight. Shots fly downwards and live for 1 second, and the cooldown is 0.1 seconds. */
class ShotLimitTest {
    private static final Controls FIRE = Controls.of(Turn.NONE, false, true);
    private static final int LIFE = 60;

    @Test
    void missBlocksTheNextShotUntilItDisappears() {
        World world = world(WeaponType.BASIC, 3);
        Worlds.step(world, FIRE, LIFE);
        assertEquals(3, world.shotsFired());
        // The first shot expires, and the next one takes its place in the same step.
        world.step(FIRE);
        assertEquals(4, world.shotsFired());
        assertEquals(3, world.shots().size());
    }

    @Test
    void hitFreesTheShotAtOnce() {
        World world = world(WeaponType.BASIC, 1, Worlds.resting(AsteroidSize.HUGE, 640, 650));
        world.step(FIRE);
        while (world.shotsHit() == 0) {
            assertEquals(1, world.shotsFired());
            world.step(FIRE);
        }
        assertTrue(world.steps() < LIFE);
        assertEquals(2, world.shotsFired());
    }

    @ParameterizedTest
    @EnumSource
    void withoutLimitOnlyTheCooldownCounts(WeaponType type) {
        World world = world(type, 0);
        Worlds.step(world, FIRE, LIFE);
        // One at the start, and 10 more in 1 second.
        assertEquals(11 * type.shotsPerVolley(), world.shotsFired());
    }

    @Test
    void onlyWholeVolleysAreFiredAndUseAmmunition() {
        World world = world(WeaponType.DOUBLE, 5);
        Worlds.step(world, FIRE, LIFE);
        assertEquals(4, world.shotsFired());
        assertEquals(96, world.ship().weapon().ammo());
        world.step(FIRE);
        assertEquals(6, world.shotsFired());
        assertEquals(94, world.ship().weapon().ammo());
    }

    @ParameterizedTest
    @EnumSource
    void newWeaponIsNotBlockedByEarlierShots(WeaponType type) {
        World world = world(type, type.shotsPerVolley());
        world.step(FIRE);
        assertEquals(type.shotsPerVolley(), world.shots().size());
        world.ship().take(type);
        world.step(FIRE);
        assertEquals(2 * type.shotsPerVolley(), world.shots().size());
        // When the earlier shots disappear, that must not free shots of the new weapon.
        Worlds.step(world, FIRE, LIFE - 1);
        assertEquals(2 * type.shotsPerVolley(), world.shotsFired());
        world.step(FIRE);
        assertEquals(3 * type.shotsPerVolley(), world.shotsFired());
    }

    @Test
    void emptyWeaponDoesNotBlockTheBasicOne() {
        World world = world(WeaponType.DOUBLE, 2, "weapons.double.ammo = 2");
        Worlds.step(world, FIRE, 3);
        assertEquals(WeaponType.BASIC, world.ship().weapon().type());
        assertEquals(3, world.shotsFired());
    }

    @Test
    void shotsOfALostShipDoNotBlockTheNextOne() {
        Rules rules = rules(WeaponType.BASIC, 1, "ship.startShieldSeconds = 0");
        Ship ship = new Ship(rules, 100, 100);
        World world = new World(1, 1, rules, ship, List.of(Worlds.moving(AsteroidSize.SMALL, 140, 100, -300, 0)),
                List.of(), List.of());
        while (world.extraShips() == 1) {
            assertTrue(world.shotsFired() <= 1);
            world.step(FIRE);
        }
        assertNotSame(ship, world.ship());
        assertEquals(2, world.shotsFired());
        assertEquals(2, world.shots().size());
    }

    /** Networks sense this value, so the limit must not change it. */
    @Test
    void readyIgnoresTheLimit() {
        World world = world(WeaponType.BASIC, 1);
        world.step(FIRE);
        assertFalse(world.ship().weapon().ready());
        Worlds.step(world, FIRE, 10);
        assertTrue(world.ship().weapon().ready());
        assertEquals(1, world.shotsFired());
    }

    private static Rules rules(WeaponType type, int limit, String... more) {
        String key = "weapons." + type.name().toLowerCase(Locale.ROOT);
        String[] changes = Stream.concat(Stream.of(
                key + ".cooldownSeconds = 0.1", key + ".shotSeconds = 1", key + ".maxShotsInFlight = " + limit),
                Stream.of(more)).toArray(String[]::new);
        return rulesWith(changes);
    }

    private static World world(WeaponType type, int limit, String... more) {
        return world(rules(type, limit, more), type, Worlds.resting(AsteroidSize.TINY, 100, 100));
    }

    private static World world(WeaponType type, int limit, Asteroid asteroid) {
        return world(rules(type, limit), type, asteroid);
    }

    private static World world(Rules rules, WeaponType type, Asteroid asteroid) {
        Ship ship = new Ship(rules, 640, 450);
        ship.take(type);
        return new World(1, 0, rules, ship, List.of(asteroid), List.of(), List.of());
    }
}
