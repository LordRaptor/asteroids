package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

class AsteroidTest {
    private final SeededRandom random = new SeededRandom(1);

    @Test
    void cornersFollowTheShapeRules() {
        for (int i = 0; i < 500; i++) {
            Asteroid asteroid = asteroid(AsteroidSize.MEDIUM);
            assertTrue(asteroid.corners() >= 6 && asteroid.corners() <= 16);
            double farthest = 0;
            for (int corner = 0; corner < asteroid.corners(); corner++) {
                double distance = new Vector(asteroid.cornerX(corner), asteroid.cornerY(corner)).length();
                assertTrue(distance >= 25 - 1e-9 && distance <= 37.5 + 1e-9);
                farthest = Math.max(farthest, distance);
            }
            assertEquals(farthest, asteroid.outerRadius(), 1e-9);
        }
    }

    @Test
    void movesSpinsAndCrossesTheEdge() {
        Asteroid asteroid = new Asteroid(RULES, AsteroidSize.LARGE, 1279.5, 450, 60, -30, 0.6, random);
        Vector corner = new Vector(asteroid.cornerX(0), asteroid.cornerY(0));
        asteroid.step();
        assertEquals(0.5, asteroid.x(), 1e-9);
        assertEquals(449.5, asteroid.y(), 1e-9);
        assertEquals(0.01, asteroid.angle(), 1e-12);
        assertEquals(corner.rotated(0.01).x(), asteroid.cornerX(0), 1e-9);
        assertEquals(corner.rotated(0.01).y(), asteroid.cornerY(0), 1e-9);
        assertArrayEquals(new double[] {asteroid.cornerX(0), asteroid.cornerY(0)},
                new double[] {asteroid.outlineX()[0], asteroid.outlineY()[0]});
    }

    @Test
    void breaksWhenItsHitPointsAreUsedUp() {
        Asteroid asteroid = asteroid(AsteroidSize.MEDIUM);
        assertFalse(asteroid.damage(39));
        assertTrue(asteroid.damage(1));
    }

    @Test
    void splitsIntoTwoSmallerOnes() {
        for (int i = 0; i < 100; i++) {
            Asteroid parent = new Asteroid(RULES, AsteroidSize.HUGE, 1, 1, 20, -10, 0, random);
            List<Asteroid> parts = new ArrayList<>();
            parent.split(random, parts);
            assertEquals(2, parts.size());
            for (Asteroid part : parts) {
                assertEquals(AsteroidSize.LARGE, part.size());
                Vector offset = new Vector(Field.deltaX(1, part.x()), Field.deltaY(1, part.y()));
                Vector push = new Vector(part.velocityX() - 20, part.velocityY() + 10);
                assertEquals(10, offset.length(), 1e-9);
                assertTrue(push.length() < 65);
                // Outwards: in the same direction as the offset.
                assertEquals(10 * push.length(), offset.x() * push.x() + offset.y() * push.y(), 1e-6);
            }
            assertEquals(20, new Vector(Field.deltaX(parts.get(0).x(), parts.get(1).x()),
                    Field.deltaY(parts.get(0).y(), parts.get(1).y())).length(), 1e-9);
        }

        List<Asteroid> none = new ArrayList<>();
        asteroid(AsteroidSize.TINY).split(random, none);
        assertTrue(none.isEmpty());
    }

    private Asteroid asteroid(AsteroidSize size) {
        return new Asteroid(RULES, size, 100, 100, 0, 0, 0, random);
    }
}
