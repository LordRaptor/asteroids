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

    /** How often to look for a way in over the nearer edge before trying the farther one too. */
    private static final int NEARER_EDGE_TRIES = 100;

    /**
     * How often to look for a way in at all. With the shipped rules, a few hundred are always enough. With extreme ones,
     * such as very fast asteroids far from the ship, there can be none, and the asteroid appears on the edge.
     */
    private static final int MOST_TRIES = 10_000;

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
     * Creates an armoured asteroid just outside the playfield, far enough from the ship. It comes in over an edge and
     * flies straight at the place where the ship is now, without crossing another edge. That is also the shortest way
     * to it, so that a ship can't shoot at it across the edge behind itself. Only for a ship close to a corner there is
     * no such way in, and it comes from a farther edge. One that is far too slow or fast to come in like that appears on
     * the edge.
     */
    static Asteroid armoured(Rules rules, int level, Ship ship, SeededRandom random) {
        double speed = rules.armoured.speed() * speedFactor(rules, level);
        // It moves for one step before anybody can see it.
        double nearest = rules.armoured.safeDistance() + Asteroid.ARMOURED_SIZE.largestRadius()
                + speed * World.STEP_SECONDS;
        int mostTries = speed < Asteroid.LEAST_ENTRY_SPEED ? 0 : MOST_TRIES;
        for (int tries = 1; tries <= mostTries; tries++) {
            Vector place = anyEdge(random);
            boolean sideways = place.x() == 0;
            boolean opposite = random.nextBoolean();
            double edgeX = sideways && opposite ? Field.WIDTH : place.x();
            double edgeY = !sideways && opposite ? Field.HEIGHT : place.y();
            double wayX = ship.x() - edgeX;
            double wayY = ship.y() - edgeY;
            boolean farther = tries > NEARER_EDGE_TRIES;
            if (Math.abs(wayX) > Field.WIDTH / 2 && !(farther && sideways)
                    || Math.abs(wayY) > Field.HEIGHT / 2 && !(farther && !sideways)) {
                continue; // It would be shorter across an edge.
            }
            double slower = speed / Math.hypot(wayX, wayY);
            Asteroid asteroid = Asteroid.armoured(rules, 0, 0, wayX * slower, wayY * slower,
                    Asteroid.between(random, -1, 1), random);
            if (asteroid.startOutside(edgeX, edgeY, sideways, speed)
                    && toShip(asteroid.x(), asteroid.y(), ship).length() >= nearest) {
                return asteroid;
            }
        }
        Vector place = edge(rules.armoured.safeDistance() + Asteroid.ARMOURED_SIZE.largestRadius(), ship, random);
        Vector toShip = toShip(place.x(), place.y(), ship);
        Vector velocity = toShip.times(speed / toShip.length());
        return Asteroid.armoured(rules, place.x(), place.y(), velocity.x(), velocity.y(),
                Asteroid.between(random, -1, 1), random);
    }

    /**
     * Creates an asteroid that enters a survival game: just outside the playfield, far enough from the ship, and in a
     * random direction that leads in. One that is far too slow or fast to come in like that appears on the edge.
     */
    static Asteroid entering(Rules rules, Ship ship, SeededRandom random) {
        double speed = rules.survival.speed();
        // It moves for one step before anybody can see it.
        double nearest = rules.survival.safeDistance() + SURVIVAL_SIZE.largestRadius()
                + 2 * speed * World.STEP_SECONDS;
        int mostTries = speed < Asteroid.LEAST_ENTRY_SPEED ? 0 : MOST_TRIES;
        for (int tries = 1; tries <= mostTries; tries++) {
            Vector place = anyEdge(random);
            boolean sideways = place.x() == 0;
            // The faster axis leads inwards. So the speeds are as random as those of other asteroids.
            double one = Asteroid.between(random, -speed, speed);
            double other = Asteroid.between(random, -speed, speed);
            boolean swap = sideways != Math.abs(one) > Math.abs(other);
            double velocityX = swap ? other : one;
            double velocityY = swap ? one : other;
            Asteroid asteroid = new Asteroid(rules, SURVIVAL_SIZE, 0, 0, velocityX, velocityY,
                    Asteroid.between(random, -1, 1), random);
            // It comes from the side that it moves away from.
            double edgeX = sideways && velocityX < 0 ? Field.WIDTH : place.x();
            double edgeY = !sideways && velocityY < 0 ? Field.HEIGHT : place.y();
            if (asteroid.startOutside(edgeX, edgeY, sideways, speed)
                    && toShip(asteroid.x(), asteroid.y(), ship).length() >= nearest) {
                return asteroid;
            }
        }
        return onEdge(rules, ship, random);
    }

    /** Creates an asteroid on the edge, as at the start of a survival game, far enough from the ship. */
    static Asteroid onEdge(Rules rules, Ship ship, SeededRandom random) {
        Rules.SurvivalRules survival = rules.survival;
        Vector place = edge(survival.safeDistance() + SURVIVAL_SIZE.largestRadius(), ship, random);
        double velocityX = Asteroid.between(random, -survival.speed(), survival.speed());
        double velocityY = Asteroid.between(random, -survival.speed(), survival.speed());
        return new Asteroid(rules, SURVIVAL_SIZE, place.x(), place.y(), velocityX, velocityY,
                Asteroid.between(random, -1, 1), random);
    }

    /** Returns a random place on the playfield's edge that has at least the given distance from the ship. */
    private static Vector edge(double nearest, Ship ship, SeededRandom random) {
        Vector place;
        do {
            place = anyEdge(random);
        } while (toShip(place.x(), place.y(), ship).length() < nearest);
        return place;
    }

    /** Returns a random place on the left or the top edge. The opposite edges are the same places. */
    private static Vector anyEdge(SeededRandom random) {
        double place = random.nextDouble() * (Field.WIDTH + Field.HEIGHT);
        return place < Field.WIDTH ? new Vector(place, 0) : new Vector(0, place - Field.WIDTH);
    }

    /** The shortest way to the ship, which may lead across an edge. */
    private static Vector toShip(double x, double y, Ship ship) {
        return new Vector(Field.deltaX(x, ship.x()), Field.deltaY(y, ship.y()));
    }

    private static double distanceFromStart(Asteroid asteroid) {
        return new Vector(Field.deltaX(START_X, asteroid.x()), Field.deltaY(START_Y, asteroid.y())).length();
    }
}
