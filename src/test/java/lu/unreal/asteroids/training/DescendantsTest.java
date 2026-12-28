package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.omnius.genome.ConnectionGene;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.genome.NodeGene;
import lu.unreal.omnius.genome.NodeType;
import lu.unreal.omnius.genome.SplitOrigin;
import lu.unreal.omnius.training.Trainer;
import org.junit.jupiter.api.Test;

class DescendantsTest {
    private static final Origin PLAYER = OldRuns.player(OldRuns.FORMAT_7, 95);

    @Test
    void onePlaysTheSameAndTheOthersVary() {
        for (InputSet set : InputSet.values()) {
            List<Genome> first = trainer(set, PLAYER).genomes();
            assertEquals(20, first.size());
            assertEquals(OriginTest.play(PLAYER.player(), InputSet.BASIC), OriginTest.play(first.getFirst(), set));
            assertTrue(new HashSet<>(first).size() > 10, "too few differ");
        }
    }

    /** With several players, because some have lost connections that were once split. */
    @Test
    void theTrainingGoesOnAsUsual() {
        for (Origin origin : List.of(OldRuns.player(OldRuns.FORMAT_7, 0), PLAYER, OldRuns.player(OldRuns.FORMAT_7, 400),
                OldRuns.player(OldRuns.FORMAT_8, 281), OldRuns.player(OldRuns.FORMAT_8, 500),
                OldRuns.player(OldRuns.FORMAT_9, 161), OldRuns.player(OldRuns.FORMAT_9, 400))) {
            Trainer trainer = trainer(origin.inputs(), origin);
            assertEquals(42, trainer.neat().seed());
            assertEquals(0, trainer.generation());
            Trainer opened = Trainer.fromJson(trainer.toJson());
            for (int i = 0; i < 20; i++) {
                evolve(trainer);
                evolve(opened);
                opened = Trainer.fromJson(opened.toJson());
            }
            assertEquals(trainer.toJson(), opened.toJson());
        }
    }

    @Test
    void aLostSplitGetsAnother() {
        Genome player = PLAYER.player();
        NodeGene hidden = player.nodes().stream().filter(node -> node.type() == NodeType.HIDDEN).findFirst()
                .orElseThrow();
        int lost = 1_000_000;
        List<NodeGene> nodes = player.nodes().stream().map(node -> node == hidden ? new NodeGene(node.id(), node.type(),
                node.activation(), new SplitOrigin(lost, 3)) : node).toList();
        Genome damaged = Genome.of(player.brainKind(), nodes, player.connections());
        Trainer trainer = trainer(InputSet.BASIC, new Origin("run", 0, InputSet.BASIC, damaged));
        Genome first = trainer.genomes().getFirst();
        assertEquals(player.connections(), first.connections());
        NodeGene repaired = first.nodes().stream().filter(node -> node.id() == hidden.id()).findFirst().orElseThrow();
        assertNotEquals(lost, repaired.origin().connection());
        assertEquals(hidden.activation(), repaired.activation());
        for (int i = 0; i < 5; i++) {
            evolve(trainer);
        }
        Trainer.fromJson(trainer.toJson());
    }

    @Test
    void aPlayerWithoutHiddenNodesOrConnectionsWorks() {
        Genome player = PLAYER.player();
        List<NodeGene> nodes = player.nodes().stream().filter(node -> node.type() != NodeType.HIDDEN).toList();
        Genome empty = Genome.of(player.brainKind(), nodes, List.of());
        Trainer trainer = trainer(InputSet.TOUGHNESS, new Origin("run", 0, InputSet.BASIC, empty));
        assertEquals(List.of(), trainer.genomes().getFirst().connections());
        for (int i = 0; i < 30; i++) {
            evolve(trainer);
        }
        assertEquals(30, trainer.generation());
    }

    private static Trainer trainer(InputSet inputs, Origin origin) {
        return NeatDefaults.newTrainer(OriginTest.settings(inputs, origin));
    }

    private static void evolve(Trainer trainer) {
        trainer.evolveTogether((genomes, _) -> genomes.stream()
                .mapToDouble(genome -> genome.connections().stream().mapToDouble(ConnectionGene::weight).sum() + 1000)
                .toArray());
    }
}
