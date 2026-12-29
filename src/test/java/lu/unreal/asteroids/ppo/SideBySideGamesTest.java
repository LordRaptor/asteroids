package lu.unreal.asteroids.ppo;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.ppo.StepEnd;
import org.junit.jupiter.api.Test;

/** A scripted player must get the same in these games as in a world of its own. */
class SideBySideGamesTest {
    private static final Controls SPIN_AND_FIRE = Controls.of(Turn.RIGHT, false, true);
    /** Loses no ship. */
    private static final Rules SAFE = Worlds.rulesWith("ship.startShieldSeconds = 3600");
    /** Loses its ship soon, because the asteroids are many and fast. */
    private static final Rules DEADLY = Worlds.rulesWith("ship.startShieldSeconds = 0.1",
            "levels.largeAsteroids.inFirstLevel = 12", "levels.largeAsteroids.startSpeed = 300");
    private static final int STEPS_PER_DECISION = 4;

    private static PpoSetup setup(Rules rules, int seconds) {
        return setup(rules, seconds, Penalties.NONE);
    }

    private static PpoSetup setup(Rules rules, int seconds, Penalties penalties) {
        return new PpoSetup(5, InputSet.BASIC, GameMode.LEVELS, STEPS_PER_DECISION, 60 * seconds, 10, rules,
                penalties);
    }

    @Test
    void lostShipsEndGamesAndAllPointsAreRewarded() {
        PpoSetup setup = setup(DEADLY, 3600);
        SideBySideGames games = new SideBySideGames(setup, 2);
        games.startAll(30);
        int[] number = new int[2];
        double[] rewards = new double[2];
        int withPoints = 0;
        for (int decision = 0; number[0] < 8 || number[1] < 8; decision++) {
            assertTrue(decision < 100_000);
            games.play(_ -> SPIN_AND_FIRE, false);
            for (int place = 0; place < 2; place++) {
                rewards[place] += games.rewards()[place];
                if (games.ends()[place] != StepEnd.RUNNING) {
                    assertEquals(StepEnd.ENDED, games.ends()[place]);
                    World same = new World(SideBySideGames.seed(setup, 30, place, number[place]++), 0, DEADLY);
                    while (!same.gameOver()) {
                        same.step(SPIN_AND_FIRE);
                    }
                    assertEquals(same.score(), rewards[place]);
                    withPoints += rewards[place] > 0 ? 1 : 0;
                    rewards[place] = 0;
                    World next = new World(SideBySideGames.seed(setup, 30, place, number[place]), 0, DEADLY);
                    assertArrayEquals(inputs(next), games.observations()[place]);
                }
            }
        }
        assertTrue(withPoints > 0);
    }

    @Test
    void theTimeLimitCutsGamesOffAndShowsTheirLastMoment() {
        PpoSetup setup = setup(SAFE, 10);
        SideBySideGames games = new SideBySideGames(setup, 2);
        games.startAll(0);
        // The first game of the first of two places has half the time. A decision may be cut short at the limit.
        double all = 0;
        int[][] limits = {{300, 600, 600}, {600, 600, 600}};
        for (int place = 0; place < 2; place++) {
            games.startAll(0);
            for (int number = 0; number < 3; number++) {
                World same = new World(SideBySideGames.seed(setup, 0, place, number), 0, SAFE);
                double rewards = 0;
                while (same.steps() < limits[place][number]) {
                    assertArrayEquals(inputs(same), games.observations()[place]);
                    games.play(_ -> SPIN_AND_FIRE, false);
                    Worlds.step(same, SPIN_AND_FIRE, STEPS_PER_DECISION);
                    rewards += games.rewards()[place];
                    assertEquals(same.steps() == limits[place][number] ? StepEnd.CUT_OFF : StepEnd.RUNNING,
                            games.ends()[place]);
                }
                assertArrayEquals(inputs(same), games.lastObservations()[place]);
                assertEquals(same.score(), rewards);
                all += rewards;
            }
        }
        assertTrue(all > 0);
    }

    @Test
    void limitWithinADecisionShortensIt() {
        PpoSetup setup = new PpoSetup(5, InputSet.BASIC, GameMode.LEVELS, 7, 60, 10, SAFE, Penalties.NONE);
        SideBySideGames games = new SideBySideGames(setup, 1);
        games.startAll(0);
        for (int decision = 0; decision < 9; decision++) {
            games.play(_ -> Controls.IDLE, false);
            assertEquals(decision == 8 ? StepEnd.CUT_OFF : StepEnd.RUNNING, games.ends()[0]);
        }
        assertEquals(60, games.takeTotals().steps());
    }

    @Test
    void savingCutsAllGamesOff() {
        SideBySideGames games = new SideBySideGames(setup(SAFE, 3600), 3);
        games.startAll(0);
        games.play(_ -> SPIN_AND_FIRE, false);
        games.play(_ -> SPIN_AND_FIRE, true);
        assertArrayEquals(new StepEnd[] {StepEnd.CUT_OFF, StepEnd.CUT_OFF, StepEnd.CUT_OFF}, games.ends());
        assertEquals(0, games.takeTotals().finished());
    }

    @Test
    void aLostShipIsNeverCalledCutOff() {
        PpoSetup setup = setup(DEADLY, 3600);
        World same = new World(SideBySideGames.seed(setup, 0, 0, 0), 0, DEADLY);
        while (!same.gameOver()) {
            same.step(Controls.IDLE);
        }
        SideBySideGames games = new SideBySideGames(setup, 1);
        games.startAll(0);
        int decisions = Math.ceilDiv((int) same.steps(), STEPS_PER_DECISION);
        for (int i = 1; i <= decisions; i++) {
            games.play(_ -> Controls.IDLE, i == decisions);
        }
        assertEquals(StepEnd.ENDED, games.ends()[0]);
    }

    @Test
    void onlyALostShipCostsItsPenalty() {
        SideBySideGames games = new SideBySideGames(setup(DEADLY, 3600, new Penalties(1000, 0, 0)), 2);
        SideBySideGames free = new SideBySideGames(setup(DEADLY, 3600), 2);
        games.startAll(0);
        free.startAll(0);
        int lost = 0;
        while (lost < 5) {
            games.play(_ -> SPIN_AND_FIRE, false);
            free.play(_ -> SPIN_AND_FIRE, false);
            for (int place = 0; place < 2; place++) {
                boolean ended = games.ends()[place] == StepEnd.ENDED;
                lost += ended ? 1 : 0;
                assertEquals(free.rewards()[place] - (ended ? 1000 : 0), games.rewards()[place]);
            }
        }
        assertEquals(free.takeTotals(), games.takeTotals(), "what people see has no penalties");
    }

    @Test
    void gamesThatAreCutOffCostNothing() {
        PpoSetup setup = setup(SAFE, 1, new Penalties(1000, 0, 0));
        SideBySideGames games = new SideBySideGames(setup, 1);
        games.startAll(0);
        for (int decision = 1; decision <= 20; decision++) {
            games.play(_ -> Controls.IDLE, decision == 20); // The time limit is reached after 15.
            assertEquals(decision % 15 == 0 || decision == 20 ? StepEnd.CUT_OFF : StepEnd.RUNNING, games.ends()[0]);
            assertEquals(0, games.rewards()[0]);
        }
    }

    @Test
    void onlyDirectTurnChangesInAGameCostTheirPenalty() {
        SideBySideGames games = new SideBySideGames(setup(SAFE, 3600, new Penalties(0, 7, 0)), 1);
        games.startAll(0);
        List<Turn> turns = List.of(Turn.LEFT, Turn.LEFT, Turn.RIGHT, Turn.LEFT, Turn.NONE, Turn.RIGHT, Turn.RIGHT);
        List<Integer> costs = List.of(0, 0, 7, 7, 0, 0, 0);
        for (int i = 0; i < turns.size(); i++) {
            Turn turn = turns.get(i);
            games.play(_ -> Controls.of(turn, false, false), i == turns.size() - 1);
            assertEquals(-costs.get(i), games.rewards()[0], 0, "decision " + i);
        }
        games.startAll(1);
        games.play(_ -> Controls.of(Turn.LEFT, false, false), false);
        assertEquals(0, games.rewards()[0], 0, "a new game");
    }

    @Test
    void closenessCostsWhatItDoesAfterEachDecision() {
        Penalties close = new Penalties(0, 0, 600, 400, 0);
        PpoSetup setup = setup(DEADLY, 3600, close);
        SideBySideGames games = new SideBySideGames(setup, 1);
        games.startAll(0);
        int cutShort = 0;
        double costs = 0;
        for (int number = 0; number < 20; number++) {
            World same = new World(SideBySideGames.seed(setup, 0, 0, number), 0, DEADLY);
            while (!same.gameOver()) {
                long before = same.steps();
                int points = same.score();
                Worlds.step(same, SPIN_AND_FIRE, STEPS_PER_DECISION);
                double cost = close.closenessPerSecond(same) * (same.steps() - before) / 60;
                games.play(_ -> SPIN_AND_FIRE, false);
                assertEquals(same.score() - points - cost, games.rewards()[0], 1e-9);
                cutShort += same.steps() - before < STEPS_PER_DECISION ? 1 : 0;
                costs += cost;
            }
        }
        assertTrue(costs > 0);
        assertTrue(cutShort > 0, "some games end within a decision");
    }

    @Test
    void penaltiesHaveLimits() {
        assertThrows(IllegalArgumentException.class, () -> new Penalties(-1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Penalties(Penalties.LARGEST_FOR_SHIP + 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Penalties(0, Penalties.LARGEST_FOR_TURN + 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Penalties(1, 0, -1));
        assertEquals(Penalties.NONE, new Penalties(0, 0, 30), "without penalties, their beginning means nothing");
    }

    @Test
    void penaltiesCanBeginLater() {
        SideBySideGames games = new SideBySideGames(setup(SAFE, 3600, new Penalties(0, 7, 3)), 1);
        games.startAll(0);
        Turn turn = Turn.LEFT;
        for (int round = 0; round < 5; round++) {
            games.beginRound(round);
            for (int i = 0; i < 3; i++) {
                Turn next = turn = turn == Turn.LEFT ? Turn.RIGHT : Turn.LEFT;
                games.play(_ -> Controls.of(next, false, false), false);
                assertEquals(round < 3 ? 0 : -7, games.rewards()[0], 0, "round " + round);
            }
        }
        games.startAll(3);
        games.play(_ -> Controls.of(Turn.LEFT, false, false), false);
        games.play(_ -> Controls.of(Turn.RIGHT, false, false), false);
        assertEquals(-7, games.rewards()[0], 0, "after a save");
    }

    private static double[] inputs(World world) {
        double[] inputs = new double[InputSet.BASIC.count()];
        new Senses(InputSet.BASIC).read(world, inputs);
        return inputs;
    }
}
