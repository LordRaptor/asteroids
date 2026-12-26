package lu.unreal.asteroids.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Pins the values of the rules. Changing one changes seeded games, so raise World.RULES_VERSION too. */
class RuleValuesTest {
    @Test
    void asteroids() {
        assertAsteroid(AsteroidSize.HUGE, 75, 150, 50, AsteroidSize.LARGE);
        assertAsteroid(AsteroidSize.LARGE, 50, 75, 75, AsteroidSize.MEDIUM);
        assertAsteroid(AsteroidSize.MEDIUM, 25, 40, 100, AsteroidSize.SMALL);
        assertAsteroid(AsteroidSize.SMALL, 12.5, 25, 125, AsteroidSize.TINY);
        assertAsteroid(AsteroidSize.TINY, 5, 10, 150, null);
    }

    @Test
    void weapons() {
        assertWeapon(WeaponType.BASIC, "Basic Blaster", 0.25, 20, 2.0, -1, 1);
        assertWeapon(WeaponType.DOUBLE, "Double Blaster", 0.15, 15, 2.0, 100, 2);
        assertWeapon(WeaponType.GATLING, "Gatling Blaster", 0.075, 12, 2.0, 100, 1);
        assertWeapon(WeaponType.SPREAD, "Spread Blaster", 0.75, 10, 0.75, 100, 5);
    }

    private static void assertAsteroid(AsteroidSize size, double radius, int hp, int points, AsteroidSize smaller) {
        assertEquals(radius, size.radius(), size + " radius");
        assertEquals(hp, size.hp(), size + " hp");
        assertEquals(points, size.points(), size + " points");
        assertEquals(smaller, size.smaller(), size + " smaller");
    }

    private static void assertWeapon(WeaponType type, String label, double cooldown, int damage, double shotSeconds,
                                     int ammo, int shotsPerVolley) {
        assertEquals(label, type.label());
        assertEquals(cooldown, type.cooldown(), type + " cooldown");
        assertEquals(damage, type.damage(), type + " damage");
        assertEquals(shotSeconds, type.shotSeconds(), type + " shotSeconds");
        assertEquals(ammo, type.initialAmmo(), type + " ammo");
        assertEquals(shotsPerVolley, type.shotsPerVolley(), type + " shotsPerVolley");
    }
}
