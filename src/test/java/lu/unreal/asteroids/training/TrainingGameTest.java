package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

class TrainingGameTest {
    private static final Player IDLE = world -> Controls.IDLE;
    private static final int STEPS = settings(3).maxSteps();

    @Test
    void gamesLastAtMostAsLongAsTheSettingsSay() {
        // The ship cannot be lost, and there is always something to hit.
        Rules rules = Worlds.rulesWith("ship.startShieldSeconds = 3600", "asteroids.large.hitPoints = 1000000");
        TrainingGame game = new TrainingGame(1, rules, new SpinAndFirePlayer(), settings(4).maxSteps());
        finish(game);
        assertFalse(game.world().gameOver());
        assertTrue(game.outOfTime());
        assertEquals(240, game.world().seconds(), 1e-6);
    }

    @Test
    void gamesEndTwentySecondsAfterTheLastHit() {
        Rules rules = Worlds.rulesWith("ship.startShieldSeconds = 3600");
        TrainingGame game = new TrainingGame(1, rules, IDLE, STEPS);
        finish(game);
        assertFalse(game.outOfTime());
        assertEquals(20, game.world().seconds(), 1e-6);
    }

    @Test
    void idlePlayerEndsAtTheLimitWithoutHits() {
        int full = 0;
        for (long seed = 0; seed < 20; seed++) {
            TrainingGame game = new TrainingGame(seed, Worlds.RULES, IDLE, STEPS);
            finish(game);
            assertTrue(game.world().steps() <= TrainingGame.MAX_STEPS_WITHOUT_HIT);
            if (!game.world().gameOver()) {
                assertEquals(TrainingGame.MAX_STEPS_WITHOUT_HIT, game.world().steps());
                full++;
            }
        }
        assertTrue(full > 0, "no idle player survived until the limit");
    }

    @Test
    void hittingResetsTheLimit() {
        int longer = 0;
        for (long seed = 0; seed < 20; seed++) {
            TrainingGame game = new TrainingGame(seed, Worlds.RULES, new SpinAndFirePlayer(), 100_000, 200, 1);
            finish(game);
            World world = game.world();
            if (!world.gameOver()) {
                assertEquals(200, world.steps() - world.lastHitStep());
                longer += world.steps() > 200 ? 1 : 0;
            }
        }
        assertTrue(longer > 0, "no game went on after a hit");
    }

    @Test
    void neverLongerThanTheLimit() {
        TrainingGame game = new TrainingGame(1, Worlds.RULES, IDLE, 30, 1_200, 1);
        finish(game);
        assertEquals(30, game.world().steps());
        assertFalse(game.world().gameOver());
        game.step();
        assertEquals(30, game.world().steps());
        assertEquals(0.5, game.result().seconds(), 1e-9);
    }

    @Test
    void gamesCanStartAtALaterLevel() {
        TrainingGame game = new TrainingGame(5, Worlds.RULES, IDLE, STEPS, 1_200, 3);
        assertEquals(3, game.world().level());
        assertEquals(0, game.world().score());
        assertEquals(7, game.world().asteroids().size());
        assertFalse(game.mastered());
    }

    @Test
    void survivingUntilTheTimeLimitMastersALevel() {
        Rules rules = Worlds.rulesWith("ship.startShieldSeconds = 3600", "asteroids.large.hitPoints = 1000000");
        TrainingGame game = new TrainingGame(1, rules, new SpinAndFirePlayer(), STEPS, 1_200, 2);
        assertFalse(game.mastered());
        finish(game);
        assertTrue(game.outOfTime());
        assertEquals(2, game.world().level());
        assertTrue(game.mastered());
    }

    @Test
    void clearingALevelMastersItWhateverComesNext() {
        Rules rules = Worlds.rulesWith("ship.startShieldSeconds = 3600");
        TrainingGame game = new TrainingGame(1, rules, new SpinAndFirePlayer(), 1_000_000, 100_000, 2);
        while (game.world().level() == 2) {
            assertFalse(game.mastered());
            assertFalse(game.finished());
            game.step();
        }
        assertTrue(game.mastered());
        assertTrue(game.result().mastered());
    }

    @Test
    void idleOrLostPlayersMasterNothing() {
        Rules rules = Worlds.rulesWith("ship.startShieldSeconds = 3600");
        for (int maxSteps : new int[] {STEPS, 1_200}) { // With 1200, both limits end the game in the same step.
            TrainingGame idle = new TrainingGame(1, rules, IDLE, maxSteps);
            finish(idle);
            assertEquals(1_200, idle.world().steps());
            assertFalse(idle.mastered());
        }
        int lost = 0;
        for (long seed = 0; seed < 20; seed++) {
            TrainingGame game = new TrainingGame(seed, Worlds.RULES, new SpinAndFirePlayer(), STEPS);
            finish(game);
            if (game.world().gameOver() && game.world().level() == 1) {
                assertFalse(game.mastered());
                lost++;
            }
        }
        assertTrue(lost > 0, "no ship was lost");
    }

    @Test
    void thePlayerHasOneShip() {
        assertEquals(0, new TrainingGame(1, Worlds.RULES, IDLE, STEPS).world().extraShips());
    }

    @Test
    void fitnessAddsPointsAndSeconds() {
        assertEquals(342.5, new GameResult(300, 42.5, 9, 3, false).fitness());
    }

    @Test
    void resultDescribesTheGame() {
        TrainingGame game = new TrainingGame(3, Worlds.RULES, new SpinAndFirePlayer(), STEPS);
        finish(game);
        World world = game.world();
        assertTrue(world.shotsHit() > 0);
        GameResult expected = new GameResult(world.score(), world.seconds(), world.shotsFired(), world.shotsHit(),
                game.mastered());
        assertEquals(expected, game.result());
        assertEquals(expected, TrainingGame.play(3, Worlds.RULES, new SpinAndFirePlayer(), STEPS, () -> false));
    }

    @Test
    void resetsThePlayer() {
        AtomicInteger resets = new AtomicInteger();
        new TrainingGame(1, Worlds.RULES, new Player() {
            @Override
            public Controls decide(World world) {
                return Controls.IDLE;
            }

            @Override
            public void reset() {
                resets.incrementAndGet();
            }
        }, STEPS);
        assertEquals(1, resets.get());
    }

    @Test
    void canBeCancelled() {
        AtomicInteger decisions = new AtomicInteger();
        Player counting = world -> {
            decisions.incrementAndGet();
            return Controls.IDLE;
        };
        assertThrows(CancellationException.class, () -> TrainingGame.play(1, Worlds.RULES, counting, STEPS, () -> true));
        assertEquals(0, decisions.get());
        assertThrows(CancellationException.class,
                () -> TrainingGame.play(1, Worlds.RULES, counting, STEPS, () -> decisions.get() > 0));
        assertTrue(decisions.get() <= 600);
    }

    @Test
    void resultsOnTheWayAreThoseOfShorterGames() {
        int later = 0;
        for (long seed = 0; seed < 20; seed++) {
            TrainingGame game = new TrainingGame(seed, Worlds.RULES, new SpinAndFirePlayer(), STEPS);
            for (int steps : new int[] {900, 1800, STEPS}) {
                GameResult shorter = TrainingGame.play(seed, Worlds.RULES, new SpinAndFirePlayer(), steps, () -> false);
                GameResult soFar = game.playUntil(steps, () -> false);
                // Only the shorter game can have mastered its level by reaching the time limit.
                assertEquals(shorter, new GameResult(soFar.score(), soFar.seconds(), soFar.shotsFired(),
                        soFar.shotsHit(), shorter.mastered()));
            }
            later += game.world().steps() > 1800 ? 1 : 0;
        }
        assertTrue(later > 0, "no game was long enough");
    }

    private static RunSettings settings(int gameMinutes) {
        return new RunSettings("run", 1, 10, 1, gameMinutes, World.RULES_VERSION, Worlds.RULES, Evolution.DEFAULT,
                Instant.EPOCH);
    }

    private static void finish(TrainingGame game) {
        while (!game.finished()) {
            game.step();
        }
    }
}
