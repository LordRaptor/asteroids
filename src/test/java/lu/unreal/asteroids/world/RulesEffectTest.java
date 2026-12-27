package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.rulesWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Every value of the rules does what its name says. */
class RulesEffectTest {
    @ParameterizedTest
    @EnumSource
    void weapon(WeaponType type) {
        String key = "weapons." + type.name().toLowerCase(Locale.ROOT);
        List<String> changes = new ArrayList<>(List.of(key + ".cooldownSeconds = 0.5", key + ".damage = 7",
                key + ".shotSeconds = 0.2", key + ".shotSpeed = 123"));
        if (type != WeaponType.BASIC) {
            changes.add(key + ".ammo = 30");
        }
        Ship ship = new Ship(rulesWith(changes.toArray(String[]::new)), 640, 450);
        ship.take(type);
        assertEquals(type == WeaponType.BASIC ? Weapon.UNLIMITED : 30, ship.weapon().ammo());

        List<Shot> shots = new ArrayList<>();
        for (int i = 0; i < 45; i++) {
            ship.step(Controls.IDLE);
            ship.fire(shots);
        }
        assertEquals(2 * type.shotsPerVolley(), shots.size());
        for (Shot shot : shots) {
            assertEquals(7, shot.damage());
            assertEquals(123, new Vector(shot.velocityX(), shot.velocityY()).length(), 1e-9);
            for (int i = 0; i < 12; i++) {
                assertFalse(shot.expired());
                shot.step();
            }
            assertTrue(shot.expired());
        }
    }

    @ParameterizedTest
    @EnumSource
    void pickupPoints(PickupType type) {
        Rules rules = rulesWith("pickups.weaponPoints = 41", "pickups.shieldPoints = 3");
        int expected = type == PickupType.SHIELD ? 3 : 41;
        Ship ship = new Ship(rules, 100, 100);
        ship.takeShield(); // a pickup gives points even if the ship can't use it
        World world = new World(1, 0, rules, ship, List.of(Worlds.resting(AsteroidSize.LARGE, 640, 450)), List.of(),
                List.of(Worlds.pickup(type, 110, 100), Worlds.pickup(type, 300, 100)));
        assertNull(world.lastPickupPoints());
        Worlds.step(world, Controls.IDLE, 2);
        assertEquals(expected, world.score());
        assertEquals(new PickupPoints(type, 110, 100, expected, 1), world.lastPickupPoints());
        assertEquals(1, world.pickups().size());
        assertEquals(0, world.lastHitStep());
    }

    @Test
    void dropChances() {
        for (int seed = 0; seed < 200; seed++) {
            assertEquals(List.of(), drops(seed, "drops.weaponChance = 0", "drops.shieldChance = 0"));
            assertEquals(List.of(PickupType.SHIELD), drops(seed, "drops.weaponChance = 0", "drops.shieldChance = 1"));
            List<PickupType> weapon = drops(seed, "drops.shieldChance = 0", "drops.weaponChance = 1");
            assertEquals(1, weapon.size());
            assertFalse(weapon.contains(PickupType.SHIELD));
            assertEquals(1, drops(seed, "drops.shieldChance = 0.5", "drops.weaponChance = 0.5").size());
        }
    }

    @ParameterizedTest
    @EnumSource(names = "SHIELD", mode = EnumSource.Mode.EXCLUDE)
    void weaponShares(PickupType type) {
        List<String> changes = new ArrayList<>(List.of("drops.shieldChance = 0", "drops.weaponChance = 1"));
        for (PickupType other : List.of(PickupType.DOUBLE, PickupType.GATLING, PickupType.SPREAD)) {
            changes.add("drops.weaponShares." + other.name().toLowerCase(Locale.ROOT)
                    + (other == type ? " = 7" : " = 0"));
        }
        for (int seed = 0; seed < 200; seed++) {
            assertEquals(List.of(type), drops(seed, changes.toArray(String[]::new)));
        }
    }

    /** The pickups that a destroyed asteroid leaves behind. */
    private static List<PickupType> drops(long seed, String... changes) {
        Rules rules = rulesWith(changes);
        World world = new World(seed, 0, rules, new Ship(rules, 640, 450),
                List.of(asteroid(rules, AsteroidSize.LARGE)), List.of(new Shot(100, 100, 0, 0, 1000, 1)), List.of());
        world.step(Controls.IDLE);
        return world.pickups().stream().map(Pickup::type).toList();
    }

    @Test
    void shipMovement() {
        Rules rules = rulesWith("ship.turnRadiansPerSecond = 1.5", "ship.thrust = 90", "ship.maxSpeed = 60");
        Ship ship = new Ship(rules, 640, 450);
        Worlds.fly(ship, Controls.of(Turn.NONE, true, false), 20);
        assertEquals(30, ship.velocityY(), 1e-9);
        Worlds.fly(ship, Controls.of(Turn.NONE, true, false), 60);
        assertEquals(60, ship.velocityY(), 1e-9);
        Worlds.fly(ship, Controls.of(Turn.RIGHT, false, false), 60);
        assertEquals(1.5, ship.angle(), 1e-9);
    }

    @Test
    void slowdownHalvesTheSpeedInItsTime() {
        Ship ship = new Ship(rulesWith("ship.slowdownHalfLifeSeconds = 0.5"), 640, 450);
        Worlds.fly(ship, Controls.of(Turn.RIGHT, true, false), 40);
        double velocityX = ship.velocityX();
        double velocityY = ship.velocityY();
        Worlds.fly(ship, Controls.of(Turn.RIGHT, false, false), 30);
        assertEquals(velocityX / 2, ship.velocityX(), 1e-9);
        assertEquals(velocityY / 2, ship.velocityY(), 1e-9);
        Worlds.fly(ship, Controls.IDLE, 30);
        assertEquals(velocityX / 4, ship.velocityX(), 1e-9);
        assertEquals(velocityY / 4, ship.velocityY(), 1e-9);
    }

    @Test
    void slowdownEndsAtRest() {
        Ship ship = new Ship(rulesWith("ship.slowdownHalfLifeSeconds = 0.5"), 640, 450);
        Worlds.fly(ship, Controls.of(Turn.NONE, true, false), 30);
        Worlds.fly(ship, Controls.IDLE, 600);
        assertEquals(0, ship.velocityX(), 0);
        assertEquals(0, ship.velocityY(), 0);
        double y = ship.y();
        Worlds.fly(ship, Controls.IDLE, 60);
        assertEquals(y, ship.y(), 0);
    }

    @Test
    void thrustIsAsStrongAsWithoutSlowdown() {
        Ship slowing = new Ship(rulesWith("ship.slowdownHalfLifeSeconds = 0.5"), 640, 450);
        Ship other = new Ship(rulesWith("ship.slowdownHalfLifeSeconds = 0"), 640, 450);
        for (int i = 0; i < 300; i++) {
            slowing.step(Controls.of(Turn.NONE, true, false));
            other.step(Controls.of(Turn.NONE, true, false));
            assertEquals(other.velocityY(), slowing.velocityY(), 0);
            assertEquals(other.y(), slowing.y(), 0);
        }
    }

    @Test
    void withoutSlowdownTheShipDriftsForever() {
        Ship ship = new Ship(rulesWith("ship.slowdownHalfLifeSeconds = 0", "ship.thrust = 30"), 640, 450);
        Worlds.fly(ship, Controls.of(Turn.NONE, true, false), 1);
        double velocity = ship.velocityY();
        assertTrue(velocity > 0 && velocity < 1);
        Worlds.fly(ship, Controls.IDLE, 6000);
        assertEquals(velocity, ship.velocityY(), 0);
    }

    @Test
    void shieldTime() {
        Ship ship = new Ship(rulesWith("ship.startShieldSeconds = 0.5"), 640, 450);
        Worlds.fly(ship, Controls.IDLE, 29);
        assertTrue(ship.shielded());
        Worlds.fly(ship, Controls.IDLE, 1);
        assertFalse(ship.shielded());
    }

    @ParameterizedTest
    @EnumSource
    void asteroidHitPointsAndPoints(AsteroidSize size) {
        String key = "asteroids." + size.name().toLowerCase(Locale.ROOT);
        Rules rules = rulesWith(key + ".hitPoints = 37", key + ".points = 13");
        assertFalse(asteroid(rules, size).damage(36));
        assertTrue(asteroid(rules, size).damage(37));

        World world = new World(1, 0, rules, new Ship(rules, 640, 450),
                List.of(asteroid(rules, size), asteroid(rules, size)), List.of(new Shot(100, 100, 0, 0, 37, 1)),
                List.of());
        world.step(Controls.IDLE);
        assertEquals(13, world.score());
    }

    @Test
    void partsUseTheSameRules() {
        Rules rules = rulesWith("asteroids.medium.hitPoints = 37", "asteroids.medium.points = 13");
        List<Asteroid> parts = new ArrayList<>();
        asteroid(rules, AsteroidSize.LARGE).split(new SeededRandom(1), parts);
        assertFalse(parts.getFirst().damage(36));
        assertTrue(parts.getFirst().damage(1));
        assertEquals(13, parts.getFirst().points());
    }

    @Test
    void levelNumbers() {
        Rules rules = rulesWith("levels.largeAsteroids.inFirstLevel = 2",
                "levels.largeAsteroids.morePerLevel = 3", "levels.largeAsteroids.max = 9",
                "levels.hugeAsteroids.levelsPerAsteroid = 2", "levels.hugeAsteroids.max = 4");
        int[] large = {2, 5, 8, 9, 9, 9, 9, 9, 9, 9};
        int[] huge = {0, 1, 1, 2, 2, 3, 3, 4, 4, 4};
        for (int i = 0; i < large.length; i++) {
            List<Asteroid> asteroids = Level.create(rules, 1, i + 1);
            assertEquals(large[i], asteroids.stream().filter(a -> a.size() == AsteroidSize.LARGE).count());
            assertEquals(huge[i], asteroids.stream().filter(a -> a.size() == AsteroidSize.HUGE).count());
        }
    }

    @Test
    void levelSpeeds() {
        Rules rules = rulesWith("levels.largeAsteroids.startSpeed = 20", "levels.hugeAsteroids.startSpeed = 700",
                "levels.hugeAsteroids.levelsPerAsteroid = 1", "levels.speedGrowthPerLevel = 0.5",
                "levels.maxSpeedFactor = 3");
        double[] factors = {1, 1.5, 2, 2.5, 3, 3};
        for (int i = 0; i < factors.length; i++) {
            assertEquals(20 * factors[i], fastest(rules, i + 1, AsteroidSize.LARGE), factors[i]);
            assertEquals(700 * factors[i], fastest(rules, i + 1, AsteroidSize.HUGE), 35 * factors[i]);
        }
    }

    /** The highest horizontal speed in many games, which comes close to the limit. */
    private static double fastest(Rules rules, int level, AsteroidSize size) {
        double fastest = 0;
        for (int seed = 0; seed < 300; seed++) {
            for (Asteroid asteroid : Level.create(rules, seed, level)) {
                if (asteroid.size() == size) {
                    fastest = Math.max(fastest, Math.abs(asteroid.velocityX()));
                }
            }
        }
        return fastest;
    }

    @Test
    void safeDistance() {
        assertTrue(nearestStart(rulesWith("levels.safeDistance = 0")) < 50);
        // The highest value still leaves room for every asteroid.
        assertTrue(nearestStart(rulesWith("levels.safeDistance = 500")) >= 500);
    }

    /** How close asteroids come to the ship's place at the start of many levels. */
    private static double nearestStart(Rules rules) {
        double nearest = Double.POSITIVE_INFINITY;
        for (int seed = 0; seed < 300; seed++) {
            for (Asteroid asteroid : Level.create(rules, seed, 9)) {
                double x = Field.deltaX(640, asteroid.x());
                double y = Field.deltaY(450, asteroid.y());
                nearest = Math.min(nearest, new Vector(x, y).length() - asteroid.outerRadius());
            }
        }
        return nearest;
    }

    private static Asteroid asteroid(Rules rules, AsteroidSize size) {
        return new Asteroid(rules, size, 100, 100, 0, 0, 0, new SeededRandom(1));
    }
}
