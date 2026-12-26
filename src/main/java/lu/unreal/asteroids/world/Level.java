package lu.unreal.asteroids.world;

import java.util.ArrayList;
import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;

/** Decides which asteroids a level starts with. That depends on the seed and the level's number only. */
final class Level {
    /** Where the ship starts. */
    static final double START_X = Field.WIDTH / 2;
    static final double START_Y = Field.HEIGHT / 2;

    private static final long RANDOM_STREAM = 1;
    private static final double SAFE_DISTANCE = 200;
    private static final double LARGE_SPEED = 55;
    private static final double HUGE_SPEED = 50;

    private Level() {
    }

    static int largeAsteroids(int level) {
        return Math.min(12, 3 + level);
    }

    static int hugeAsteroids(int level) {
        return Math.min(3, level / 3);
    }

    static double speedFactor(int level) {
        return Math.min(2, 1 + 0.1 * (level - 1));
    }

    static List<Asteroid> create(long seed, int level) {
        SeededRandom random = SeededRandom.derived(seed, RANDOM_STREAM, level);
        List<Asteroid> asteroids = new ArrayList<>();
        for (int i = 0; i < largeAsteroids(level); i++) {
            asteroids.add(create(AsteroidSize.LARGE, LARGE_SPEED * speedFactor(level), random));
        }
        for (int i = 0; i < hugeAsteroids(level); i++) {
            asteroids.add(create(AsteroidSize.HUGE, HUGE_SPEED * speedFactor(level), random));
        }
        return asteroids;
    }

    private static Asteroid create(AsteroidSize size, double maxSpeed, SeededRandom random) {
        double velocityX = Asteroid.between(random, -maxSpeed, maxSpeed);
        double velocityY = Asteroid.between(random, -maxSpeed, maxSpeed);
        double spin = Asteroid.between(random, -1, 1);
        // The place depends on the outline, so it is chosen afterwards.
        Asteroid asteroid = new Asteroid(size, 0, 0, velocityX, velocityY, spin, random);
        do {
            asteroid.moveTo(random.nextDouble() * Field.WIDTH, random.nextDouble() * Field.HEIGHT);
        } while (distanceFromStart(asteroid) < SAFE_DISTANCE + asteroid.outerRadius());
        return asteroid;
    }

    private static double distanceFromStart(Asteroid asteroid) {
        return new Vector(Field.deltaX(START_X, asteroid.x()), Field.deltaY(START_Y, asteroid.y())).length();
    }
}
