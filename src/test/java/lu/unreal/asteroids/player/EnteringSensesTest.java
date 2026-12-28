package lu.unreal.asteroids.player;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** An asteroid comes in over the left edge. At angle 0 the ship's right is at smaller x. */
class EnteringSensesTest {
    @ParameterizedTest
    @EnumSource
    void nothingIsSensedBeforeItIsVisible(InputSet set) {
        Asteroid asteroid = entering(0);
        assertFalse(asteroid.visible());
        for (double x : new double[] {30, 1260}) {
            Ship ship = Worlds.unshieldedShip(x, 450);
            assertArrayEquals(read(set, Worlds.with(0, ship)), read(set, Worlds.with(0, ship, asteroid)), 0);
        }
    }

    @Test
    void isSensedOnTheSideWhereItIsVisible() {
        Asteroid asteroid = entering(30);
        assertTrue(asteroid.visible() && asteroid.enteringX());
        double[] inputs = read(InputSet.BASIC, Worlds.with(0, Worlds.unshieldedShip(1200, 450), asteroid));
        assertEquals(200 / (200 + 1200 - asteroid.x() - asteroid.outerRadius()), inputs[4], 1e-9, "right");
        assertEquals(0, inputs[12], "left");
    }

    @Test
    void isNoDangerAcrossTheEdge() {
        Asteroid asteroid = entering(30);
        // For all others, the ship would already touch it across the edge.
        double[] inputs = read(InputSet.DANGER, Worlds.with(0, Worlds.unshieldedShip(1270, 450), asteroid));
        assertArrayEquals(new double[] {0, 0, 0}, new double[] {inputs[28], inputs[29], inputs[30]});
        inputs = read(InputSet.DANGER, Worlds.with(0, Worlds.unshieldedShip(100, 450), asteroid));
        assertTrue(inputs[28] > 0);
    }

    private static Asteroid entering(int steps) {
        return Worlds.entering(AsteroidSize.LARGE, 450, 100, steps);
    }

    private static double[] read(InputSet set, World world) {
        double[] inputs = new double[set.count()];
        new Senses(set).read(world, inputs);
        return inputs;
    }
}
