package lu.unreal.asteroids.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.IntUnaryOperator;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.omnius.genome.Activation;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.genome.ConnectionGene;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.genome.NodeGene;
import lu.unreal.omnius.genome.NodeType;

/**
 * The player of another run that a run starts from, see {@link Descendants}. The run stores all of it, so it does not
 * need the other run any more.
 *
 * @param run the name of the other run
 * @param generation the generation there whose best player it was
 * @param inputs what the player senses
 * @param player its network, exactly as it was
 */
public record Origin(String run, int generation, InputSet inputs, Genome player) {
    /** @throws IllegalArgumentException if this version of the game can't use the player; the message says why */
    public Origin {
        Objects.requireNonNull(run, "run");
        Objects.requireNonNull(inputs, "inputs");
        if (generation < 0) {
            throw new IllegalArgumentException("The generation must not be negative: " + generation);
        }
        if (player.inputs() != inputs.count() || player.outputs() != Senses.OUTPUTS) {
            throw new IllegalArgumentException("The player's network has " + player.inputs() + " inputs and "
                    + player.outputs() + " outputs, but this version of the game needs " + inputs.count() + " and "
                    + Senses.OUTPUTS + " for the inputs " + inputs.label());
        }
        if (!player.brainKind().equals(BrainKind.withoutMemory())) {
            throw new IllegalArgumentException("The player's network has a memory, which this version of the game"
                    + " doesn't support");
        }
    }

    /**
     * Returns the player for another set of inputs. It plays exactly as before: inputs that both sets have stay
     * connected as they were, and new ones have no connections.
     *
     * @throws IllegalArgumentException if the player uses an input that the other set does not have; the message can be
     *         shown to the user
     */
    public Genome withInputs(InputSet other) {
        List<String> labels = inputs.labels();
        List<ConnectionGene> connections = new ArrayList<>();
        // The bias, the outputs and the hidden nodes come after the inputs, in the same order as before. So all sums of
        // the network are added up in the same order too, and rounded alike.
        IntUnaryOperator newId = id -> id < inputs.count() ? other.labels().indexOf(labels.get(id))
                : id - inputs.count() + other.count();
        for (ConnectionGene connection : player.connections()) {
            int source = newId.applyAsInt(connection.source());
            if (source >= 0) {
                connections.add(new ConnectionGene(connection.innovation(), source,
                        newId.applyAsInt(connection.target()), connection.weight(), connection.enabled()));
            } else if (connection.enabled()) {
                throw new IllegalArgumentException("Choose the inputs " + inputs.label() + ": the player uses \u201c"
                        + labels.get(connection.source()) + "\u201d, which " + other.label() + " doesn't have");
            }
        }
        List<NodeGene> nodes = new ArrayList<>();
        for (int id = 0; id < other.count(); id++) {
            nodes.add(new NodeGene(id, NodeType.INPUT, Activation.IDENTITY, null));
        }
        for (NodeGene node : player.nodes().subList(inputs.count(), player.nodes().size())) {
            nodes.add(new NodeGene(newId.applyAsInt(node.id()), node.type(), node.activation(), node.origin()));
        }
        return Genome.of(player.brainKind(), nodes, connections);
    }
}
