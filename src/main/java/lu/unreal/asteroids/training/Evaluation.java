package lu.unreal.asteroids.training;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.omnius.genome.Genome;

/**
 * Compares a player with {@link SpinAndFirePlayer} in {@link Seeds#EVALUATION_GAMES} games that training has never
 * used.
 *
 * @param comparisons the shortest games first: one after {@link #COMMON_MINUTES} for every run, and one with the
 *        length of the run's own games if that is another one
 */
public record Evaluation(List<Comparison> comparisons) {
    /** The games of an evaluation, for both players together. */
    public static final int GAMES = 2 * Seeds.EVALUATION_GAMES;

    /**
     * Longer games give more points, so runs with games of different lengths can only be compared after the same
     * time. All earlier evaluations had this one, so it must never change. Players of games with levels can't be
     * compared with those of survival games at all.
     */
    public static final int COMMON_MINUTES = 3;

    public Evaluation {
        comparisons = List.copyOf(comparisons);
    }

    /**
     * How both players did in games of the same length.
     *
     * @param minutes the longest time of a game
     */
    public record Comparison(int minutes, Result player, Result spinAndFire) {
        /** How many times the points of the script the player has, or nothing if the script has none. */
        public OptionalDouble ratio() {
            return spinAndFire.score == 0 ? OptionalDouble.empty()
                    : OptionalDouble.of(player.score / spinAndFire.score);
        }

        /** Whether other runs of the same mode can be compared with this, whatever the length of their games is. */
        public boolean isCommon() {
            return minutes == COMMON_MINUTES;
        }
    }

    /**
     * How one player did.
     *
     * @param score the average points of a game
     * @param seconds the average time that a game lasted
     * @param hitRate the share of all shots that hit, from 0 to 1
     */
    public record Result(double score, double seconds, double hitRate) {
    }

    /**
     * Plays all games on the calling thread, which takes some seconds. It has nothing to do with a running training,
     * so both can go on at the same time.
     *
     * @param settings those of the run that the player comes from
     * @param progress told the number of finished games, up to {@link #GAMES}, after each one
     * @param cancelled asked often
     * @throws CancellationException if it was cancelled
     */
    public static Evaluation of(Genome genome, RunSettings settings, IntConsumer progress, BooleanSupplier cancelled) {
        int[] minutes = IntStream.of(COMMON_MINUTES, settings.gameMinutes()).sorted().distinct().toArray();
        List<Result> player = play(new BrainPlayer(genome, settings.evolution().inputs()), settings, minutes, 0,
                progress, cancelled);
        List<Result> spinAndFire = play(new SpinAndFirePlayer(), settings, minutes, Seeds.EVALUATION_GAMES, progress,
                cancelled);
        return new Evaluation(IntStream.range(0, minutes.length)
                .mapToObj(i -> new Comparison(minutes[i], player.get(i), spinAndFire.get(i))).toList());
    }

    /** Plays every game once and notes the results after each of the given times, which must be in ascending order. */
    private static List<Result> play(Player player, RunSettings settings, int[] minutes, int gamesBefore,
                                     IntConsumer progress, BooleanSupplier cancelled) {
        double[] score = new double[minutes.length];
        double[] seconds = new double[minutes.length];
        long[] fired = new long[minutes.length];
        long[] hit = new long[minutes.length];
        for (int number = 0; number < Seeds.EVALUATION_GAMES; number++) {
            TrainingGame game = new TrainingGame(Seeds.evaluation(number), settings, player,
                    TrainingGame.steps(minutes[minutes.length - 1]));
            for (int i = 0; i < minutes.length; i++) {
                GameResult result = game.playUntil(TrainingGame.steps(minutes[i]), cancelled);
                score[i] += result.score();
                seconds[i] += result.seconds();
                fired[i] += result.shotsFired();
                hit[i] += result.shotsHit();
            }
            progress.accept(gamesBefore + number + 1);
        }
        List<Result> results = new ArrayList<>();
        for (int i = 0; i < minutes.length; i++) {
            results.add(new Result(score[i] / Seeds.EVALUATION_GAMES, seconds[i] / Seeds.EVALUATION_GAMES,
                    fired[i] == 0 ? 0 : (double) hit[i] / fired[i]));
        }
        return results;
    }
}
