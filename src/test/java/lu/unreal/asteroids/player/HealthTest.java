package lu.unreal.asteroids.player;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.List;
import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Vector;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

/**
 * At angle 0 the nose points down the screen, to larger y. The ship's right is then at smaller x. Hit points are those
 * of the test rules: 10 for a tiny asteroid, 75 for a large one and 600 for an armoured one.
 */
class HealthTest {
    private static final int BASIC = InputSet.BASIC.count();
    private static final int NEAREST = 8;
    private static final double[] NONE = new double[9];

    private final Senses senses = new Senses(InputSet.HEALTH);

    @Test
    void itsLabelsComeAfterTheBasicOnes() {
        assertEquals(37, InputSet.HEALTH.count());
        assertEquals(InputSet.BASIC.labels(), InputSet.HEALTH.labels().subList(0, BASIC));
        assertEquals(List.of("ahead: health", "ahead right: health", "right: health", "behind right: health",
                "behind: health", "behind left: health", "left: health", "ahead left: health", "asteroid: health"),
                InputSet.HEALTH.labels().subList(BASIC, 37));
    }

    @Test
    void emptySectorsHaveNone() {
        assertArrayEquals(NONE, health());
        for (int sector = 0; sector < 8; sector++) {
            // Far enough away to cover only one sector.
            Vector place = new Vector(640, 450).plus(new Vector(0, 300).rotated(sector * Math.PI / 4));
            double[] expected = new double[9];
            expected[sector] = 75.0 / 175;
            expected[NEAREST] = 75.0 / 175;
            assertArrayEquals(expected, health(Worlds.resting(AsteroidSize.LARGE, place.x(), place.y())), 1e-12,
                    "sector " + sector);
        }
    }

    @Test
    void itGrowsWithTheHitPoints() {
        assertEquals(10.0 / 110, health(Worlds.resting(AsteroidSize.TINY, 640, 600))[NEAREST], 1e-12);
        assertEquals(75.0 / 175, health(Worlds.resting(AsteroidSize.LARGE, 640, 600))[NEAREST], 1e-12);
        assertEquals(600.0 / 700, health(Worlds.armoured(640, 600, 0))[NEAREST], 1e-12);
    }

    @Test
    void damageLowersIt() {
        for (int damage = 0; damage < 75; damage++) {
            double left = 75 - damage;
            double[] health = health(Worlds.damaged(AsteroidSize.LARGE, 640, 750, damage));
            assertEquals(left / (left + 100), health[0], 1e-12);
            assertEquals(health[0], health[NEAREST]);
        }
        assertEquals(200.0 / 300, health(Worlds.armoured(640, 750, 400))[0], 1e-12);
    }

    @Test
    void armourItselfMakesNoDifference() {
        assertArrayEquals(health(Worlds.resting(AsteroidSize.LARGE, 640, 750)),
                health(Worlds.armoured(640, 750, 525)));
    }

    @Test
    void onlyTheNearestAsteroidOfASectorCounts() {
        Asteroid armoured = Worlds.armoured(640, 800, 0);
        Asteroid inFront = Worlds.resting(AsteroidSize.TINY, 640, 600);
        double[] expected = {10.0 / 110, 0, 0, 0, 0, 0, 0, 0, 10.0 / 110};
        assertArrayEquals(expected, health(armoured, inFront), 1e-12);
        assertArrayEquals(expected, health(inFront, armoured), 1e-12);
    }

    @Test
    void theNearestOfAllCanBeInAnotherSector() {
        Asteroid armoured = Worlds.armoured(640, 750, 0);
        Asteroid nearer = Worlds.resting(AsteroidSize.TINY, 540, 450);
        double[] expected = {600.0 / 700, 0, 10.0 / 110, 0, 0, 0, 0, 0, 10.0 / 110};
        assertArrayEquals(expected, health(armoured, nearer), 1e-12);
        assertArrayEquals(expected, health(nearer, armoured), 1e-12);
    }

    @Test
    void agreesWithTheOtherInputsInWholeGames() {
        Senses basicSenses = new Senses(InputSet.BASIC);
        double[] basic = new double[BASIC];
        int checked = 0;
        for (int seed = 0; seed < 10; seed++) {
            World world = new World(seed, 1000, Worlds.armouredRules());
            RandomPlayer player = new RandomPlayer(seed);
            for (int step = 0; step < 3600; step++) {
                double[] inputs = read(world);
                basicSenses.read(world, basic);
                assertArrayEquals(basic, Arrays.copyOf(inputs, BASIC), 0);
                if (step % 20 == 0) {
                    checked += checkSectors(world, inputs);
                }
                world.step(player.decide(world));
            }
        }
        assertTrue(checked > 100, checked + " sectors with an asteroid");
    }

    /** Looks at every asteroid alone to find out which one each sector describes. */
    private int checkSectors(World world, double[] inputs) {
        double[] near = new double[8];
        double[] expected = new double[8];
        for (Asteroid asteroid : world.asteroids()) {
            double[] alone = read(Worlds.with(0, world.ship(), asteroid));
            for (int sector = 0; sector < 8; sector++) {
                if (alone[2 * sector] > near[sector]) {
                    near[sector] = alone[2 * sector];
                    expected[sector] = asteroid.hitPoints() / (asteroid.hitPoints() + 100.0);
                }
            }
        }
        int checked = 0;
        for (int sector = 0; sector < 8; sector++) {
            // At 1 the ship is inside, perhaps of several asteroids.
            if (near[sector] < 1) {
                assertEquals(expected[sector], inputs[BASIC + sector], 1e-12);
                checked += expected[sector] > 0 ? 1 : 0;
            }
        }
        return checked;
    }

    @Test
    void forgetsWhatItReadBefore() {
        double[] inputs = new double[InputSet.HEALTH.count()];
        Arrays.fill(inputs, 7);
        senses.read(Worlds.with(0, Worlds.ship(640, 450)), inputs);
        assertArrayEquals(NONE, Arrays.copyOfRange(inputs, BASIC, 37));
    }

    @Test
    void readingCreatesNoObjectsOfItsOwn() {
        World world = Worlds.with(0, Worlds.ship(640, 450), Worlds.armoured(640, 600, 100),
                Worlds.resting(AsteroidSize.HUGE, 300, 300));
        double[] inputs = new double[InputSet.HEALTH.count()];
        ThreadMXBean threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        senses.read(world, inputs);
        threads.getCurrentThreadAllocatedBytes();
        long before = threads.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < 10_000; i++) {
            senses.read(world, inputs);
        }
        long allocated = threads.getCurrentThreadAllocatedBytes() - before;
        // StrictMath.sin and cos each create an array of 32 bytes, unless the compiler removes it.
        assertTrue(allocated < 10_000 * 65, allocated + " bytes in 10,000 reads");
    }

    /** The new inputs for a ship at rest in the middle. */
    private double[] health(Asteroid... asteroids) {
        return Arrays.copyOfRange(read(Worlds.with(0, Worlds.ship(640, 450), asteroids)), BASIC, 37);
    }

    private double[] read(World world) {
        double[] inputs = new double[InputSet.HEALTH.count()];
        senses.read(world, inputs);
        return inputs;
    }
}
