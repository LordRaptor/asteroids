package lu.unreal.asteroids.world;

import java.util.ArrayList;
import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;

/**
 * Decides which asteroids a level starts with, and where others enter later. The start depends on the rules,
 * the seed and the level's number only.
 */
final class Level {
    /** Where the ship starts. */
    static final double START_X = Field.WIDTH / 2;
    static final double START_Y = Field.HEIGHT / 2;

    private static final long RANDOM_STREAM = 1;

    /**
     * What enters survival games. Larger ones break into so many parts that a player who aims badly would live longer
     * without shooting, see {@code docs/benchmarks/survival.md}.
     */
    static final AsteroidSize SURVIVAL_SIZE = AsteroidSize.SMALL;

    private Level() {
    }

    static int largeAsteroids(Rules rules, int level) {
        return (int) Math.min(rules.maxLarge, rules.firstLarge + (long) rules.largeGrowth * (level - 1));
    }

    static int hugeAsteroids(Rules rules, int level) {
        return Math.min(rules.maxHuge, level / rules.hugeInterval);
    }

    static double speedFactor(Rules rules, int level) {
        return Math.min(rules.maxSpeedFactor, 1 + rules.speedGrowth * (level - 1));
    }

    static List<Asteroid> create(Rules rules, long seed, int level) {
        SeededRandom random = SeededRandom.derived(seed, RANDOM_STREAM, level);
        List<Asteroid> asteroids = new ArrayList<>();
        for (int i = 0; i < largeAsteroids(rules, level); i++) {
            asteroids.add(create(rules, AsteroidSize.LARGE, rules.largeSpeed * speedFactor(rules, level), random));
        }
        for (int i = 0; i < hugeAsteroids(rules, level); i++) {
            asteroids.add(create(rules, AsteroidSize.HUGE, rules.hugeSpeed * speedFactor(rules, level), random));
        }
        return asteroids;
    }

    private static Asteroid create(Rules rules, AsteroidSize size, double maxSpeed, SeededRandom random) {
        double velocityX = Asteroid.between(random, -maxSpeed, maxSpeed);
        double velocityY = Asteroid.between(random, -maxSpeed, maxSpeed);
        double spin = Asteroid.between(random, -1, 1);
        // The place depends on the outline, so it is chosen afterwards.
        Asteroid asteroid = new Asteroid(rules, size, 0, 0, velocityX, velocityY, spin, random);
        do {
            asteroid.moveTo(random.nextDouble() * Field.WIDTH, random.nextDouble() * Field.HEIGHT);
        } while (distanceFromStart(asteroid) < rules.safeDistance + asteroid.outerRadius());
        return asteroid;
    }

    /**
     * Creates an armoured asteroid on a random place of the playfield's edge that is far enough from the ship. It
     * flies straight at the place where the ship is now, the shortest way, which may lead across an edge.
     */
    static Asteroid armoured(Rules rules, int level, Ship ship, SeededRandom random) {
        Vector place = edge(rules.armoured.safeDistance() + Asteroid.ARMOURED_SIZE.largestRadius(), ship, random);
        Vector toShip = toShip(place.x(), place.y(), ship);
        Vector velocity = toShip.times(rules.armoured.speed() * speedFactor(rules, level) / toShip.length());
        return Asteroid.armoured(rules, place.x(), place.y(), velocity.x(), velocity.y(),
                Asteroid.between(random, -1, 1), random);
    }

    /** Creates an asteroid that enters a survival game on the edge, like an armoured one, but in any direction. */
    static Asteroid survivor(Rules rules, Ship ship, SeededRandom random) {
        Rules.SurvivalRules survival = rules.survival;
        Vector place = edge(survival.safeDistance() + SURVIVAL_SIZE.largestRadius(), ship, random);
        double velocityX = Asteroid.between(random, -survival.speed(), survival.speed());
        double velocityY = Asteroid.between(random, -survival.speed(), survival.speed());
        return new Asteroid(rules, SURVIVAL_SIZE, place.x(), place.y(), velocityX, velocityY,
                Asteroid.between(random, -1, 1), random);
    }

    /** Returns a random place on the playfield's edge that has at least the given distance from the ship. */
    private static Vector edge(double nearest, Ship ship, SeededRandom random) {
        double x;
        double y;
        do {
            // Opposite edges are the same place, so there are only two.
            double place = random.nextDouble() * (Field.WIDTH + Field.HEIGHT);
            x = place < Field.WIDTH ? place : 0;
            y = place < Field.WIDTH ? 0 : place - Field.WIDTH;
        } while (toShip(x, y, ship).length() < nearest);
        return new Vector(x, y);
    }

    /** The shortest way to the ship, which may lead across an edge. */
    private static Vector toShip(double x, double y, Ship ship) {
        return new Vector(Field.deltaX(x, ship.x()), Field.deltaY(y, ship.y()));
    }

    private static double distanceFromStart(Asteroid asteroid) {
        return new Vector(Field.deltaX(START_X, asteroid.x()), Field.deltaY(START_Y, asteroid.y())).length();
    }
}
