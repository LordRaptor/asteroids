package lu.unreal.asteroids.training;

import java.util.Objects;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.omnius.genome.Genome;

/**
 * The result of one generation.
 *
 * @param generation its number, starting with 0
 * @param best the player with the highest fitness; with extra games, the best of those that play them
 * @param bestFitness the fitness of that player, averaged over all its training games, also the extra ones of a
 *        {@link Selection}. If the run has a {@link HitRateReward}, no
 *        fitness can be compared with points.
 * @param averageFitness the average fitness of all players in the games that all of them play
 * @param testScore the average points of the best player in the test games
 * @param species the number of species
 * @param startLevel the highest level at which training games of this generation started, see {@link StartLevels}
 * @param startLevelScore the average points of the best player in the {@link StartLevels#GAMES} games from that level
 *        which decide whether it rises. Every generation has other games, and later levels give other points, so
 *        compare averages of several generations with the same start level. Without rising start levels, it is the
 *        test score.
 */
public record GenerationRecord(int generation, Genome best, double bestFitness, double averageFitness,
                               double testScore, int species, int startLevel, double startLevelScore)
        implements PlayerRecord {
    /** A generation whose games all started at level 1. */
    public GenerationRecord(int generation, Genome best, double bestFitness, double averageFitness, double testScore,
                            int species) {
        this(generation, best, bestFitness, averageFitness, testScore, species, 1, testScore);
    }

    public GenerationRecord {
        Objects.requireNonNull(best, "best");
        if (generation < 0) {
            throw new IllegalArgumentException("generation must not be negative: " + generation);
        }
        if (startLevel < 1) {
            throw new IllegalArgumentException("startLevel must be at least 1: " + startLevel);
        }
        if (!Double.isFinite(bestFitness) || !Double.isFinite(averageFitness) || !Double.isFinite(testScore)
                || !Double.isFinite(startLevelScore)) {
            throw new IllegalArgumentException("scores must be finite: " + bestFitness + ", " + averageFitness
                    + ", " + testScore + ", " + startLevelScore);
        }
    }

    @Override
    public int number() {
        return generation;
    }

    @Override
    public double trainingAverage() {
        return averageFitness;
    }

    @Override
    public BrainPlayer newPlayer(TrainingSettings settings) {
        return new BrainPlayer(best, settings.inputs());
    }
}
