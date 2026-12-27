package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LevelTest {
    @Test
    void levelsGetHarder() {
        assertLevel(1, 4, 0, 1.0);
        assertLevel(3, 6, 1, 1.2);
        assertLevel(9, 12, 3, 1.8);
        assertLevel(20, 12, 3, 2.0);
    }

    @Test
    void createsTheStatedNumbers() {
        List<Asteroid> asteroids = Level.create(RULES, 5, 3);
        assertEquals(6, asteroids.stream().filter(a -> a.size() == AsteroidSize.LARGE).count());
        assertEquals(1, asteroids.stream().filter(a -> a.size() == AsteroidSize.HUGE).count());
        assertEquals(7, asteroids.size());
    }

    @Test
    void sameSeedAndLevelGiveTheSameAsteroids() {
        assertEquals(Worlds.describe(Level.create(RULES, 7, 4)), Worlds.describe(Level.create(RULES, 7, 4)));
    }

    @Test
    void aGameCanStartAtALaterLevel() {
        World world = new World(7, 0, RULES, 4);
        assertEquals(4, world.level());
        assertEquals(Worlds.describe(Level.create(RULES, 7, 4)), Worlds.describe(world.asteroids()));
        while (world.level() == 4) {
            Worlds.raiseShield(world);
            world.step(Controls.of(Turn.RIGHT, false, true));
        }
        assertEquals(5, world.level());
        assertEquals(Worlds.describe(Level.create(RULES, 7, 5)), Worlds.describe(world.asteroids()));
        assertThrows(IllegalArgumentException.class, () -> new World(7, 0, RULES, 0));
    }

    @Test
    void otherLevelOrSeedDiffers() {
        String first = Worlds.describe(Level.create(RULES, 7, 9).subList(0, 4));
        assertNotEquals(first, Worlds.describe(Level.create(RULES, 7, 10).subList(0, 4)));
        assertNotEquals(first, Worlds.describe(Level.create(RULES, 8, 9).subList(0, 4)));
    }

    @Test
    void nothingStartsNearTheShip() {
        for (int seed = 0; seed < 200; seed++) {
            for (Asteroid asteroid : Level.create(RULES, seed, 9)) {
                for (int i = 0; i < asteroid.corners(); i++) {
                    double x = Field.deltaX(640, asteroid.x() + asteroid.cornerX(i));
                    double y = Field.deltaY(450, asteroid.y() + asteroid.cornerY(i));
                    assertTrue(new Vector(x, y).length() >= 200 - 1e-9);
                }
            }
        }
    }

    @Test
    void asteroidsMoveInAllDirections() {
        int[] counts = new int[4];
        int all = 0;
        for (int seed = 0; seed < 200; seed++) {
            for (Asteroid asteroid : Level.create(RULES, seed, 1)) {
                assertTrue(Math.abs(asteroid.velocityX()) <= 55 && Math.abs(asteroid.velocityY()) <= 55);
                counts[(asteroid.velocityX() > 0 ? 1 : 0) + (asteroid.velocityY() > 0 ? 2 : 0)]++;
                all++;
            }
        }
        for (int count : counts) {
            assertEquals(0.25, (double) count / all, 0.05);
        }
    }

    private static void assertLevel(int level, int large, int huge, double speedFactor) {
        assertEquals(large, Level.largeAsteroids(RULES, level));
        assertEquals(huge, Level.hugeAsteroids(RULES, level));
        assertEquals(speedFactor, Level.speedFactor(RULES, level), 1e-12);
    }

    @Test
    void asteroidsGetFaster() {
        assertEquals(55, fastest(1, AsteroidSize.LARGE), 1);
        assertEquals(110, fastest(11, AsteroidSize.LARGE), 1);
        assertEquals(50 * 1.2, fastest(3, AsteroidSize.HUGE), 1);
        assertEquals(100, fastest(11, AsteroidSize.HUGE), 1);
    }

    /** The highest horizontal or vertical speed in many games, which comes close to the limit. */
    private static double fastest(int level, AsteroidSize size) {
        double fastest = 0;
        for (int seed = 0; seed < 500; seed++) {
            for (Asteroid asteroid : Level.create(RULES, seed, level)) {
                if (asteroid.size() == size) {
                    fastest = Math.max(fastest, Math.abs(asteroid.velocityX()));
                    fastest = Math.max(fastest, Math.abs(asteroid.velocityY()));
                }
            }
        }
        return fastest;
    }
}
