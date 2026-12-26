package lu.unreal.asteroids.training;

import java.util.Objects;
import lu.unreal.omnius.neat.InitialConnections;

/**
 * How the networks of a run start and grow. A run keeps these values, also when the ones for new runs change.
 *
 * @param startingConnections the connections of the first networks
 * @param addNode the probability that a child gets a new hidden node, from 0 to 1
 * @param addConnection the probability that a child gets a new connection, from 0 to 1
 */
public record Evolution(InitialConnections startingConnections, double addNode, double addConnection) {
    /** What new runs use unless the user chooses something else. */
    public static final Evolution DEFAULT = new Evolution(InitialConnections.ALL, 0.03, 0.05);

    /** What all runs used before the values were stored with them. It must never change. */
    static final Evolution BEFORE_STORED = new Evolution(InitialConnections.ALL, 0.03, 0.05);

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public Evolution {
        Objects.requireNonNull(startingConnections, "startingConnections");
        checkProbability(addNode);
        checkProbability(addConnection);
        if (startingConnections == InitialConnections.NONE && addConnection == 0) {
            throw new IllegalArgumentException("Must be more than 0 if networks start with none");
        }
    }

    private static void checkProbability(double value) {
        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException("The probability must be from 0 to 1: " + value);
        }
    }
}
