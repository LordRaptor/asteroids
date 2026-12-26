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
        assertThrows(IllegalArgumentException.class, () -> new BrainPlayer(randomGenome(27, 3)));
        assertThrows(IllegalArgumentException.class, () -> new BrainPlayer(randomGenome(28, 2)));
    }

    @Test
    void showsTheBrainOfItsGenome() {
        Genome genome = randomGenome(Senses.INPUTS, Senses.OUTPUTS);
        assertSame(genome, new BrainPlayer(genome).brain().genome());
    }

    @Test
    void brainPlayerRepeatsAGameExactly() {
        // With memory, so that a missing reset would show.
        BrainPlayer player = new BrainPlayer(randomGenome(Senses.INPUTS, Senses.OUTPUTS));
        String first = play(player);
        assertTrue(player.brain().nodeValues()[0] != 0);
        player.reset();
        assertEquals(first, play(player));
    }

    private static String play(Player player) {
        World world = new World(5, World.NORMAL_EXTRA_SHIPS);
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
        Controls controls = new BrainPlayer(constantGenome(outputs)).decide(new World(1, 0));
        assertEquals(new Controls(turn, thrust, fire), controls);
    }

    /** A network whose outputs are always the given values. */
    private static Genome constantGenome(double... outputs) {
        List<NodeGene> nodes = new ArrayList<>();
        for (int i = 0; i < Senses.INPUTS; i++) {
            nodes.add(new NodeGene(i, NodeType.INPUT, Activation.IDENTITY, null));
        }
        nodes.add(new NodeGene(Senses.INPUTS, NodeType.BIAS, Activation.IDENTITY, null));
        List<ConnectionGene> connections = new ArrayList<>();
        for (int i = 0; i < outputs.length; i++) {
            int id = Senses.INPUTS + 1 + i;
            nodes.add(new NodeGene(id, NodeType.OUTPUT, Activation.IDENTITY, null));
            connections.add(new ConnectionGene(i, Senses.INPUTS, id, outputs[i], true));
        }
        return Genome.of(BrainKind.withoutMemory(), nodes, connections);
    }
}
