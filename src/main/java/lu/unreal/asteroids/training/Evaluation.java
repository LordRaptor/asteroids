package lu.unreal.asteroids.training;

import java.util.OptionalDouble;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.omnius.genome.Genome;

/**
 * Compares a player with {@link SpinAndFirePlayer} in {@link Seeds#EVALUATION_GAMES} games that training has never
 * used.
 */
public record Evaluation(Result player, Result spinAndFire) {
    /** The games of an evaluation, for both players together. */
    public static final int GAMES = 2 * Seeds.EVALUATION_GAMES;

    /**
     * How one player did.
     *
     * @param score the average points of a game
     * @param hitRate the share of all shots that hit, from 0 to 1
     */
    public record Result(double score, double hitRate) {
    }

    /**
     * Plays all games on the calling thread, which takes some seconds. It has nothing to do with a running training,
     * so both can go on at the same time.
     *
     * @param rules the rules of the run that the player comes from
     * @param progress told the number of finished games, up to {@link #GAMES}, after each one
     * @param cancelled asked often
     * @throws CancellationException if it was cancelled
     */
    public static Evaluation of(Genome genome, Rules rules, IntConsumer progress, BooleanSupplier cancelled) {
        Result player = play(new BrainPlayer(genome), rules, 0, progress, cancelled);
        return new Evaluation(player,
                play(new SpinAndFirePlayer(), rules, Seeds.EVALUATION_GAMES, progress, cancelled));
    }

    private static Result play(Player player, Rules rules, int gamesBefore, IntConsumer progress,
                               BooleanSupplier cancelled) {
        double score = 0;
        long fired = 0;
        long hit = 0;
        for (int game = 0; game < Seeds.EVALUATION_GAMES; game++) {
            GameResult result = TrainingGame.play(Seeds.evaluation(game), rules, player, cancelled);
            score += result.score();
            fired += result.shotsFired();
            hit += result.shotsHit();
            progress.accept(gamesBefore + game + 1);
        }
        return new Result(score / Seeds.EVALUATION_GAMES, fired == 0 ? 0 : (double) hit / fired);
    }

    /** How many times the points of the script the player has, or nothing if the script has none. */
    public OptionalDouble ratio() {
        return spinAndFire.score == 0 ? OptionalDouble.empty()
                : OptionalDouble.of(player.score / spinAndFire.score);
    }
}
