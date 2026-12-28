package lu.unreal.asteroids.training;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lu.unreal.omnius.genome.ConnectionGene;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.genome.NodeGene;
import lu.unreal.omnius.genome.NodeType;
import lu.unreal.omnius.genome.SplitOrigin;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.training.Trainer;
import lu.unreal.omnius.training.TrainerSettings;

/** Starts a training whose first generation is one player and mutated copies of it. */
final class Descendants {
    private Descendants() {
    }

    /**
     * Creates the trainer.
     *
     * @param neat a new one, which has not given any numbers yet
     * @param player is the first genome of the first generation; at most the origins of its hidden nodes change, which
     *        make no difference to how it plays
     */
    static Trainer trainer(Neat neat, TrainerSettings settings, Genome player) {
        // Omnius only breeds genomes whose connections and hidden nodes have numbers from its own Neat. The Neat of the
        // other run may be unreadable or have forgotten them, so a new one learns them from the player, by way of its
        // documented save format.
        JsonArray connections = new JsonArray();
        Set<Integer> numbers = new HashSet<>();
        int nextNumber = 0;
        for (ConnectionGene connection : player.connections()) {
            connections.add(connection(connection.innovation(), connection.source(), connection.target()));
            numbers.add(connection.innovation());
            nextNumber = Math.max(nextNumber, connection.innovation() + 1);
        }
        JsonArray hiddenNodes = new JsonArray();
        List<NodeGene> nodes = new ArrayList<>();
        int nextNode = neat.settings().inputs() + 1 + neat.settings().outputs();
        for (NodeGene node : player.nodes()) {
            if (node.type() == NodeType.HIDDEN) {
                if (!numbers.contains(node.origin().connection())) {
                    // The player has lost the connection that was once split for this node, and nobody knows its ends
                    // any more. One from the node to itself takes its place: no network without memory can ever have it.
                    node = new NodeGene(node.id(), node.type(), node.activation(), new SplitOrigin(nextNumber, 0));
                    connections.add(connection(nextNumber, node.id(), node.id()));
                    nextNumber++;
                }
                hiddenNodes.add(hiddenNode(node));
                nextNode = node.id() + 1; // They are sorted.
            }
            nodes.add(node);
        }
        JsonObject history = new JsonObject();
        history.addProperty("nextInnovation", nextNumber);
        history.addProperty("nextNodeId", nextNode);
        history.add("connections", connections);
        history.add("hiddenNodes", hiddenNodes);
        JsonObject saved = JsonParser.parseString(neat.toJson()).getAsJsonObject();
        saved.add("history", history);
        // The copies change as every child does later. Most of them still aim as well as the player, although they score
        // less, and about one in seven plays exactly alike. Smaller changes keep more points in this generation, but little of
        // that is left in the next one.
        return Trainer.create(Neat.fromJson(saved.toString()), settings,
                List.of(Genome.of(player.brainKind(), nodes, player.connections())));
    }

    private static JsonObject connection(int number, int source, int target) {
        JsonObject connection = new JsonObject();
        connection.addProperty("innovation", number);
        connection.addProperty("source", source);
        connection.addProperty("target", target);
        return connection;
    }

    private static JsonObject hiddenNode(NodeGene node) {
        JsonObject origin = new JsonObject();
        origin.addProperty("connection", node.origin().connection());
        origin.addProperty("occurrence", node.origin().occurrence());
        JsonObject hidden = new JsonObject();
        hidden.addProperty("id", node.id());
        hidden.add("origin", origin);
        return hidden;
    }
}
