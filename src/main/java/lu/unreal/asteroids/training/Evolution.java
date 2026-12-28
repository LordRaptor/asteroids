package lu.unreal.asteroids.training;

import java.util.Objects;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.Senses;

/**
 * How the networks of a run start and grow, and which are chosen. A run keeps these values, also when the ones for new
 * runs change.
 *
 * @param inputs what the networks sense
 * @param startingConnections how many connections from inputs or the bias to outputs each of the first networks has:
 *        random ones, different in each network, or all, see {@link #allConnections}
 * @param addNode the probability that a child gets a new hidden node, from 0 to 1
 * @param addConnection the probability that a child gets a new connection, from 0 to 1
 * @param weightNudge how far a mutation moves each weight: the standard deviation, from 0 to {@link #LARGEST_NUDGE}
 * @param hitRateReward how much the hit rate counts in the fitness
 * @param selection how carefully the best players are chosen
 */
public record Evolution(InputSet inputs, int startingConnections, double addNode, double addConnection,
                        double weightNudge, HitRateReward hitRateReward, Selection selection) {
    /** No weight is further from 0 than this. */
    public static final double LARGEST_NUDGE = 5;

    /** What new runs use unless the user chooses something else. See {@code docs/benchmarks/training.md}. */
    public static final Evolution DEFAULT = new Evolution(InputSet.BASIC, 6, 0.1, 0.2, 0.6);

    /** Values with which the hit rate does not count, and the usual selection. */
    public Evolution(InputSet inputs, int startingConnections, double addNode, double addConnection,
                     double weightNudge) {
        this(inputs, startingConnections, addNode, addConnection, weightNudge, HitRateReward.OFF, Selection.DEFAULT);
    }

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public Evolution {
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(hitRateReward, "hitRateReward");
        Objects.requireNonNull(selection, "selection");
        if (startingConnections < 0 || startingConnections > allConnections(inputs)) {
            throw new IllegalArgumentException("Must be from 0 to " + allConnections(inputs) + ": "
                    + startingConnections);
        }
        checkProbability(addNode);
        checkProbability(addConnection);
        if (!(weightNudge >= 0 && weightNudge <= LARGEST_NUDGE)) {
            throw new IllegalArgumentException("Must be from 0 to " + LARGEST_NUDGE + ": " + weightNudge);
        }
        if (startingConnections == 0 && addConnection == 0) {
            throw new IllegalArgumentException("Must be more than 0 if networks start with none");
        }
    }

    /** The same values with another selection. */
    public Evolution with(Selection other) {
        return new Evolution(inputs, startingConnections, addNode, addConnection, weightNudge, hitRateReward, other);
    }

    /** The number of connections from every input and the bias to every output. */
    public static int allConnections(InputSet inputs) {
        return (inputs.count() + 1) * Senses.OUTPUTS;
    }

    /** Whether every input is connected to every output at the start. */
    public boolean startsWithAll() {
        return startingConnections == allConnections(inputs);
    }

    private static void checkProbability(double value) {
        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException("The probability must be from 0 to 1: " + value);
        }
    }
}
