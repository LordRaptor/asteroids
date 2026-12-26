package lu.unreal.asteroids.training;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lu.unreal.omnius.genome.Genome;

/**
 * The result of one generation.
 *
 * @param generation its number, starting with 0
 * @param best the player with the highest fitness
 * @param bestFitness the fitness of that player, averaged over its games
 * @param averageFitness the average fitness of all players
 * @param testScore the average points of the best player in the test games
 * @param species the number of species
 */
public record GenerationRecord(int generation, Genome best, double bestFitness, double averageFitness,
                               double testScore, int species) {
    public GenerationRecord {
        Objects.requireNonNull(best, "best");
        if (generation < 0) {
            throw new IllegalArgumentException("generation must not be negative: " + generation);
        }
        if (!Double.isFinite(bestFitness) || !Double.isFinite(averageFitness) || !Double.isFinite(testScore)) {
            throw new IllegalArgumentException("scores must be finite: " + bestFitness + ", " + averageFitness
                    + ", " + testScore);
        }
    }

    /** The record with the best player so far: the highest test score, the earliest one on a tie. */
    public static Optional<GenerationRecord> champion(List<GenerationRecord> history) {
        GenerationRecord champion = null;
        for (GenerationRecord record : history) {
            if (champion == null || record.testScore > champion.testScore) {
                champion = record;
            }
        }
        return Optional.ofNullable(champion);
    }
}
