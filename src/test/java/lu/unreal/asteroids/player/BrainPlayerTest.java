package lu.unreal.asteroids.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.Activation;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.genome.ConnectionGene;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.genome.NodeGene;
import lu.unreal.omnius.genome.NodeType;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.neat.Settings;
import org.junit.jupiter.api.Test;

class BrainPlayerTest {
    @Test
    void outputsBecomeControls() {
        assertControls(Turn.LEFT, false, true, -0.31, -0.01, 0.01);
        assertControls(Turn.NONE, true, false, -0.29, 0.01, -0.01);
        assertControls(Turn.NONE, false, false, 0.29, 0, 0);
        assertControls(Turn.RIGHT, true, true, 0.31, 1, 1);
    }

    @Test
    void rejectsGenomesWithOtherInputsOrOutputs() {
        assertThrows(IllegalArgumentException.class, () -> new BrainPlayer(randomGenome(27, 3), InputSet.BASIC));
        assertThrows(IllegalArgumentException.class, () -> new BrainPlayer(randomGenome(28, 2), InputSet.BASIC));
    }

    @Test
    void showsTheBrainOfItsGenome() {
        Genome genome = randomGenome(InputSet.BASIC.count(), Senses.OUTPUTS);
        assertSame(genome, new BrainPlayer(genome, InputSet.BASIC).brain().genome());
    }

    @Test
    void brainPlayerRepeatsAGameExactly() {
        // Every step adds to the outputs, so turning starts in the fourth step, but at once without a reset.
        BrainPlayer player = new BrainPlayer(genome(BrainKind.withMemory(), 0.09, 0.01, 0.01), InputSet.BASIC);
        String first = play(player);
        player.reset();
        assertEquals(first, play(player));
    }

    private static String play(Player player) {
        World world = new World(5, 3, Worlds.RULES);
        while (!world.gameOver() && world.seconds() < 60) {
            world.step(player.decide(world));
        }
        assertTrue(world.steps() > 180);
        return Worlds.describe(world);
    }

    private static Genome randomGenome(int inputs, int outputs) {
        return Neat.create(Settings.builder(inputs, outputs, BrainKind.withMemory())
                .outputActivation(Activation.TANH).build(), 3).newGenome();
    }

    private static void assertControls(Turn turn, boolean thrust, boolean fire, double... outputs) {
        Controls controls = new BrainPlayer(genome(BrainKind.withoutMemory(), outputs), InputSet.BASIC)
                .decide(new World(1, 0, Worlds.RULES));
        assertEquals(new Controls(turn, thrust, fire), controls);
    }

    /** A network whose outputs are always the given values. With memory, they grow by these values in every step. */
    private static Genome genome(BrainKind kind, double... outputs) {
        List<NodeGene> nodes = new ArrayList<>();
        for (int i = 0; i < InputSet.BASIC.count(); i++) {
            nodes.add(new NodeGene(i, NodeType.INPUT, Activation.IDENTITY, null));
        }
        nodes.add(new NodeGene(InputSet.BASIC.count(), NodeType.BIAS, Activation.IDENTITY, null));
        List<ConnectionGene> connections = new ArrayList<>();
        for (int i = 0; i < outputs.length; i++) {
            int id = InputSet.BASIC.count() + 1 + i;
            nodes.add(new NodeGene(id, NodeType.OUTPUT, Activation.IDENTITY, null));
            connections.add(new ConnectionGene(i, InputSet.BASIC.count(), id, outputs[i], true));
            if (kind.equals(BrainKind.withMemory())) {
                connections.add(new ConnectionGene(outputs.length + i, id, id, 1, true));
            }
        }
        return Genome.of(kind, nodes, connections);
    }
}
