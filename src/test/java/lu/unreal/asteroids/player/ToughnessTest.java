package lu.unreal.asteroids.player;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Vector;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

/** At angle 0 the nose points down the screen, to larger y. The ship's right is then at smaller x. */
class ToughnessTest {
    private static final int NEAREST = 8;
    private static final double[] NONE = new double[9];

    private final Senses senses = new Senses(InputSet.TOUGHNESS);

    @Test
    void everyInputHasItsOwnLabelAfterTheBasicOnes() {
        assertEquals(37, InputSet.TOUGHNESS.count());
        for (InputSet set : InputSet.values()) {
            assertEquals(set.count(), set.labels().size());
            assertEquals(set.count(), new HashSet<>(set.labels()).size());
        }
        assertEquals(InputSet.BASIC.labels(), InputSet.TOUGHNESS.labels().subList(0, 28));
        assertEquals(List.of("ahead: toughness", "ahead right: toughness", "right: toughness",
                "behind right: toughness", "behind: toughness", "behind left: toughness", "left: toughness",
                "ahead left: toughness", "asteroid: toughness"), InputSet.TOUGHNESS.labels().subList(28, 37));
    }

    @Test
    void theOtherSetsStayAsTheyWere() {
        List<String> danger = List.of("ahead: near", "ahead: closing", "ahead right: near", "ahead right: closing",
                "right: near", "right: closing", "behind right: near", "behind right: closing", "behind: near",
                "behind: closing", "behind left: near", "behind left: closing", "left: near", "left: closing",
                "ahead left: near", "ahead left: closing", "asteroid: right", "asteroid: ahead", "asteroid: near",
                "asteroid: sideways", "asteroid: size", "speed ahead", "speed right", "shield", "weapon ready",
                "pickup: right", "pickup: ahead", "pickup: near", "danger: right", "danger: ahead", "danger: soon");
        assertEquals(danger, InputSet.DANGER.labels());
        assertEquals(danger.subList(0, 28), InputSet.BASIC.labels());
    }

    @Test
    void normalAsteroidsHaveNone() {
        assertArrayEquals(NONE, toughness());
        for (AsteroidSize size : AsteroidSize.values()) {
            assertArrayEquals(NONE, toughness(Worlds.resting(size, 640, 600)), size.name());
        }
    }

    @Test
    void armourIsInTheSectorOfItsAsteroid() {
        for (int sector = 0; sector < 8; sector++) {
            // Far enough away to cover only one sector.
            Vector place = new Vector(640, 450).plus(new Vector(0, 300).rotated(sector * Math.PI / 4));
            double[] expected = new double[9];
            expected[sector] = 1;
            expected[NEAREST] = 1;
            assertArrayEquals(expected, toughness(Worlds.armoured(place.x(), place.y(), 0)), "sector " + sector);
        }
    }

    @Test
    void wideAsteroidIsToughInAllItsSectors() {
        double[] expected = {1, 1, 0, 0, 0, 0, 0, 1, 1};
        assertArrayEquals(expected, toughness(Worlds.armoured(640, 550, 0)));
        double[] everywhere = new double[9];
        Arrays.fill(everywhere, 1);
        assertArrayEquals(everywhere, toughness(Worlds.armoured(640, 450, 0)));
    }

    @Test
    void onlyTheNearestAsteroidOfASectorCounts() {
        Asteroid armoured = Worlds.armoured(640, 800, 0);
        Asteroid inFront = Worlds.resting(AsteroidSize.TINY, 640, 600);
        assertArrayEquals(NONE, toughness(armoured, inFront));
        assertArrayEquals(NONE, toughness(inFront, armoured));

        Asteroid behind = Worlds.resting(AsteroidSize.TINY, 640, 800);
        armoured = Worlds.armoured(640, 700, 0);
        double[] expected = {1, 0, 0, 0, 0, 0, 0, 0, 1};
        assertArrayEquals(expected, toughness(armoured, behind));
        assertArrayEquals(expected, toughness(behind, armoured));
    }

    @Test
    void theNearestOfAllCanBeAnotherOne() {
        Asteroid armoured = Worlds.armoured(640, 750, 0);
        Asteroid nearer = Worlds.resting(AsteroidSize.TINY, 540, 450);
        double[] expected = {1, 0, 0, 0, 0, 0, 0, 0, 0};
        assertArrayEquals(expected, toughness(armoured, nearer));
        assertArrayEquals(expected, toughness(nearer, armoured));
    }

    @Test
    void damageMakesItLessTough() {
        double last = 1;
        Asteroid asteroid = Worlds.armoured(640, 700, 0);
        while (asteroid.hitPointShare() > 0.01) {
            assertEquals(0.2 + 0.8 * asteroid.hitPointShare(), toughness(asteroid)[NEAREST], 1e-12);
            asteroid = damaged(asteroid);
            double now = toughness(asteroid)[NEAREST];
            assertTrue(now < last, now + " after " + last);
            assertEquals(now, toughness(asteroid)[0]);
            last = now;
        }
        assertTrue(last >= 0.2, "almost broken, but still armoured: " + last);
    }

    /** The same asteroid after some more hits. The last one leaves almost nothing. */
    private static Asteroid damaged(Asteroid asteroid) {
        double share = asteroid.hitPointShare();
        int damage = 0;
        Asteroid next;
        do {
            damage++;
            next = Worlds.armoured(asteroid.x(), asteroid.y(), damage);
        } while (next.hitPointShare() > share * 0.8);
        return next;
    }

    @Test
    void agreesWithTheOtherInputsInWholeGames() {
        Senses basicSenses = new Senses(InputSet.BASIC);
        double[] basic = new double[InputSet.BASIC.count()];
        int tough = 0;
        for (int seed = 0; seed < 10; seed++) {
            World world = new World(seed, 1000, Worlds.armouredRules());
            RandomPlayer player = new RandomPlayer(seed);
            for (int step = 0; step < 3600; step++) {
                double[] inputs = read(world);
                basicSenses.read(world, basic);
                assertArrayEquals(basic, Arrays.copyOf(inputs, 28), 0);
                if (step % 20 == 0) {
                    tough += checkSectors(world, inputs);
                }
                world.step(player.decide(world));
            }
        }
        assertTrue(tough > 100, "armoured in " + tough + " sectors");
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
                    expected[sector] = asteroid.armoured() ? 0.2 + 0.8 * asteroid.hitPointShare() : 0;
                }
            }
        }
        int tough = 0;
        for (int sector = 0; sector < 8; sector++) {
            // At 1 the ship is inside, perhaps of several asteroids.
            if (near[sector] < 1) {
                assertEquals(expected[sector], inputs[28 + sector], 1e-12);
                tough += expected[sector] > 0 ? 1 : 0;
            }
        }
        return tough;
    }

    @Test
    void forgetsWhatItReadBefore() {
        double[] inputs = new double[InputSet.TOUGHNESS.count()];
        Arrays.fill(inputs, 7);
        senses.read(Worlds.with(0, Worlds.ship(640, 450)), inputs);
        assertArrayEquals(NONE, Arrays.copyOfRange(inputs, 28, 37));
    }

    @Test
    void readingCreatesNoObjectsOfItsOwn() {
        World world = Worlds.with(0, Worlds.ship(640, 450), Worlds.armoured(640, 600, 100),
                Worlds.resting(AsteroidSize.HUGE, 300, 300));
        double[] inputs = new double[InputSet.TOUGHNESS.count()];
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
    private double[] toughness(Asteroid... asteroids) {
        return Arrays.copyOfRange(read(Worlds.with(0, Worlds.ship(640, 450), asteroids)), 28, 37);
    }

    private double[] read(World world) {
        double[] inputs = new double[InputSet.TOUGHNESS.count()];
        senses.read(world, inputs);
        return inputs;
    }
}
