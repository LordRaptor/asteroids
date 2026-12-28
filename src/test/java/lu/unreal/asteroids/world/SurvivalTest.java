package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static lu.unreal.asteroids.world.Worlds.armouredRules;
import static lu.unreal.asteroids.world.Worlds.rulesWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import lu.unreal.omnius.neat.SeededRandom;
import org.junit.jupiter.api.Test;

class SurvivalTest {
    private static final String SAFE = "ship.startShieldSeconds = 3600";

    @Test
    void asteroidsKeepComingHoweverManyThereAre() {
        World world = World.survival(1, rulesWith(SAFE, "survival.asteroidsAtStart = 3",
                "survival.secondsBetweenAsteroids = 0.5"));
        assertEquals(3, world.asteroids().size());
        Worlds.step(world, Controls.IDLE, 29);
        assertEquals(3, world.asteroids().size());
        Worlds.step(world, Controls.IDLE, 1);
        assertEquals(4, world.asteroids().size());
        Worlds.step(world, Controls.IDLE, 60 * 60 - 30);
        assertEquals(3 + 120, world.asteroids().size());
    }

    @Test
    void anEmptyFieldIsNoNewLevel() {
        World world = World.survival(1, rulesWith(SAFE, "survival.asteroidsAtStart = 0",
                "survival.secondsBetweenAsteroids = 10"));
        Ship ship = world.ship();
        Worlds.step(world, Controls.IDLE, 599);
        assertEquals(0, world.asteroids().size());
        assertEquals(1, world.level());
        assertEquals(ship, world.ship());
        Worlds.step(world, Controls.IDLE, 1);
        assertEquals(1, world.asteroids().size());
    }

    @Test
    void everySecondGivesPoints() {
        World world = World.survival(1, rulesWith(SAFE, "survival.pointsPerSecond = 7"));
        Worlds.step(world, Controls.IDLE, 59);
        assertEquals(0, world.score());
        Worlds.step(world, Controls.IDLE, 1);
        assertEquals(7, world.score());
        Worlds.step(world, Controls.IDLE, 179);
        assertEquals(21, world.score());
    }

    @Test
    void theFirstLostShipEndsTheGame() {
        World world = World.survival(1, rulesWith("ship.extraShips = 3", "survival.secondsBetweenAsteroids = 0.1"));
        assertEquals(0, world.extraShips());
        for (int i = 0; i < 100_000 && !world.gameOver(); i++) {
            world.step(Controls.IDLE);
        }
        assertTrue(world.gameOver());
        int score = world.score();
        Worlds.step(world, Controls.IDLE, 120);
        assertEquals(score, world.score());
    }

    @Test
    void theFirstAsteroidsAreOnAnEdgeFarFromTheShip() {
        SeededRandom random = new SeededRandom(1);
        Rules rules = rulesWith("survival.safeDistance = 400");
        for (double shipX : new double[] {0, 5, 640, 1275}) {
            for (double shipY : new double[] {0, 5, 450, 895}) {
                for (int i = 0; i < 100; i++) {
                    Asteroid asteroid = Level.onEdge(rules, new Ship(rules, shipX, shipY), random);
                    assertTrue(asteroid.x() == 0 || asteroid.y() == 0);
                    double distance = Math.hypot(Field.deltaX(asteroid.x(), shipX),
                            Field.deltaY(asteroid.y(), shipY));
                    assertTrue(distance - asteroid.outerRadius() >= 400);
                }
            }
        }
    }

    @Test
    void armouredAsteroidsKeepComingToo() {
        World world = World.survival(1, armouredRules(SAFE, "levels.armouredAsteroids.firstLevel = 5",
                "levels.armouredAsteroids.perLevel = 2", "levels.armouredAsteroids.firstAfterSeconds = 1",
                "levels.armouredAsteroids.secondsBetween = 2"));
        Worlds.step(world, Controls.IDLE, 10 * 60);
        assertEquals(5, world.asteroids().stream().filter(Asteroid::armoured).count());
        World without = World.survival(1, rulesWith(SAFE));
        Worlds.step(without, Controls.IDLE, 10 * 60);
        assertEquals(0, without.asteroids().stream().filter(Asteroid::armoured).count());
    }

    @Test
    void theSeedDecidesTheGame() {
        assertEquals(play(1), play(1));
        assertNotEquals(play(1), play(2));
    }

    private static String play(long seed) {
        World world = World.survival(seed, RULES);
        Worlds.step(world, Controls.of(Turn.RIGHT, false, true), 600);
        return Worlds.describe(world);
    }

    @Test
    void wrongValuesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> rulesWith("survival.secondsBetweenAsteroids = 0"));
        assertThrows(IllegalArgumentException.class, () -> rulesWith("survival.safeDistance = 600"));
    }
}
