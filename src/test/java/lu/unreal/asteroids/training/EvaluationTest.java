package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicInteger;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.Genome;
import org.junit.jupiter.api.Test;

class EvaluationTest {
    // Not the rules of the other tests, to see that these are used.
    private static final Rules RULES = Worlds.rulesWith("asteroids.large.points = 777");
    private static final Genome GENOME = NeatDefaults.newTrainer(
            new RunSettings("run", 5, 2, 1, World.RULES_VERSION, RULES, Instant.EPOCH)).genomes().getFirst();

    @Test
    void comparesBothPlayersInTheEvaluationGames() {
        double points = 0;
        long fired = 0;
        long hit = 0;
        double scriptedPoints = 0;
        for (int game = 0; game < Seeds.EVALUATION_GAMES; game++) {
            GameResult result = TrainingGame.play(Seeds.evaluation(game), RULES, new BrainPlayer(GENOME), () -> false);
            points += result.score();
            fired += result.shotsFired();
            hit += result.shotsHit();
            scriptedPoints += TrainingGame.play(Seeds.evaluation(game), RULES, new SpinAndFirePlayer(), () -> false)
                    .score();
        }
        List<Integer> progress = new ArrayList<>();
        Evaluation evaluation = Evaluation.of(GENOME, RULES, progress::add, () -> false);
        assertEquals(points / Seeds.EVALUATION_GAMES, evaluation.player().score());
        assertEquals(fired == 0 ? 0 : (double) hit / fired, evaluation.player().hitRate());
        assertEquals(scriptedPoints / Seeds.EVALUATION_GAMES, evaluation.spinAndFire().score());
        assertEquals(Evaluation.GAMES, progress.size());
        assertEquals(1, progress.getFirst());
        assertEquals(Evaluation.GAMES, progress.getLast());
    }

    @Test
    void ratioNeedsPointsOfTheScript() {
        Evaluation.Result two = new Evaluation.Result(2, 0);
        Evaluation.Result none = new Evaluation.Result(0, 0);
        assertEquals(OptionalDouble.of(2), new Evaluation(two, new Evaluation.Result(1, 0)).ratio());
        assertTrue(new Evaluation(two, none).ratio().isEmpty());
    }

    @Test
    void canBeCancelled() {
        AtomicInteger games = new AtomicInteger();
        assertThrows(CancellationException.class,
                () -> Evaluation.of(GENOME, RULES, games::set, () -> games.get() == 3));
        assertEquals(3, games.get());
    }
}
