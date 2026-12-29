package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.Genome;
import org.junit.jupiter.api.Test;

class EvaluationTest {
    // Not the rules of the other tests, to see that these are used. Without the shield, few games would last long.
    private static final Rules RULES = Worlds.rulesWith("asteroids.large.points = 777", "ship.startShieldSeconds = 60");
    private static final Genome GENOME = NeatDefaults.newTrainer(settings(3)).genomes().getFirst();
    private static final PlayerRecord PLAYER = new GenerationRecord(0, GENOME, 1, 1, 1, 1);

    private static RunSettings settings(int gameMinutes) {
        return new RunSettings("run", 5, 2, 1, gameMinutes, World.RULES_VERSION, RULES, Evolution.DEFAULT,
                Instant.EPOCH);
    }

    @Test
    void comparesBothPlayersInTheEvaluationGames() {
        List<Integer> progress = new ArrayList<>();
        Evaluation evaluation = Evaluation.of(PLAYER, settings(3), progress::add, () -> false);
        assertEquals(List.of(comparison(3)), evaluation.comparisons());
        assertTrue(evaluation.comparisons().getFirst().isCommon());
        assertEquals(Evaluation.GAMES, progress.size());
        assertEquals(1, progress.getFirst());
        assertEquals(Evaluation.GAMES, progress.getLast());
    }

    @Test
    void otherLengthsAreShownBesideTheCommonOne() {
        Evaluation shorter = Evaluation.of(PLAYER, settings(1), _ -> { }, () -> false);
        assertEquals(List.of(comparison(1), comparison(3)), shorter.comparisons());
        assertFalse(shorter.comparisons().getFirst().isCommon());
        assertNotEquals(shorter.comparisons().getFirst().spinAndFire(), shorter.comparisons().getLast().spinAndFire());
        List<Integer> progress = new ArrayList<>();
        Evaluation longer = Evaluation.of(PLAYER, settings(4), progress::add, () -> false);
        assertEquals(List.of(comparison(3), comparison(4)), longer.comparisons());
        assertEquals(Evaluation.GAMES, progress.size());
    }

    /** Plays the games one by one with only this length. */
    private static Evaluation.Comparison comparison(int minutes) {
        return new Evaluation.Comparison(minutes, result(new BrainPlayer(GENOME, Evolution.DEFAULT.inputs()), minutes),
                result(new SpinAndFirePlayer(), minutes));
    }

    private static Evaluation.Result result(Player player, int minutes) {
        double points = 0;
        double seconds = 0;
        long fired = 0;
        long hit = 0;
        for (int game = 0; game < Seeds.EVALUATION_GAMES; game++) {
            GameResult result = TrainingGame.play(Seeds.evaluation(game), RULES, player, settings(minutes).maxSteps(),
                    () -> false);
            points += result.score();
            seconds += result.seconds();
            fired += result.shotsFired();
            hit += result.shotsHit();
        }
        return new Evaluation.Result(points / Seeds.EVALUATION_GAMES, seconds / Seeds.EVALUATION_GAMES,
                fired == 0 ? 0 : (double) hit / fired);
    }

    @Test
    void ratioNeedsPointsOfTheScript() {
        Evaluation.Result two = new Evaluation.Result(2, 0, 0);
        Evaluation.Result none = new Evaluation.Result(0, 0, 0);
        assertEquals(OptionalDouble.of(2), new Evaluation.Comparison(3, two, new Evaluation.Result(1, 0, 0)).ratio());
        assertTrue(new Evaluation.Comparison(3, two, none).ratio().isEmpty());
    }

    @Test
    void canBeCancelled() {
        AtomicInteger games = new AtomicInteger();
        assertThrows(CancellationException.class,
                () -> Evaluation.of(PLAYER, settings(3), games::set, () -> games.get() == 3));
        assertEquals(3, games.get());
    }
}
