package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.RandomPlayer;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.genome.ConnectionGene;
import lu.unreal.omnius.genome.Genome;
import org.junit.jupiter.api.Test;

class OriginTest {
    private static final Origin BASIC = OldRuns.player(OldRuns.FORMAT_7, 95);
    private static final Origin TOUGH = OldRuns.player(OldRuns.FORMAT_8, 281);

    @Test
    void inputsWithTheSameNameSenseTheSame() {
        for (InputSet from : InputSet.values()) {
            for (InputSet to : InputSet.values()) {
                double[] before = new double[from.count()];
                double[] after = new double[to.count()];
                World world = new World(3, 0, Worlds.armouredRules());
                RandomPlayer player = new RandomPlayer(3);
                for (int step = 0; step < 3000 && !world.gameOver(); step++) {
                    new Senses(from).read(world, before);
                    new Senses(to).read(world, after);
                    for (String label : from.labels()) {
                        int position = to.labels().indexOf(label);
                        if (position >= 0) {
                            assertEquals(before[from.labels().indexOf(label)], after[position], label);
                        }
                    }
                    world.step(player.decide(world));
                }
            }
        }
    }

    @Test
    void playsTheSameWithMoreInputs() {
        List<GameResult> expected = play(BASIC.player(), InputSet.BASIC);
        for (InputSet set : InputSet.values()) {
            Genome player = BASIC.withInputs(set);
            assertEquals(set.count(), player.inputs());
            assertEquals(BASIC.player().connections().size(), player.connections().size());
            assertTrue(player.connections().stream().noneMatch(connection ->
                    connection.source() >= InputSet.BASIC.count() && connection.source() < set.count()));
            assertEquals(expected, play(player, set), set.label());
        }
        assertEquals(BASIC.player(), BASIC.withInputs(InputSet.BASIC));
    }

    @Test
    void inputsThatAreNotUsedCanGo() {
        for (InputSet set : new InputSet[] {InputSet.DANGER, InputSet.TOUGHNESS, InputSet.HEALTH}) {
            Origin wider = new Origin("run", 0, set, BASIC.withInputs(set));
            assertEquals(BASIC.player(), wider.withInputs(InputSet.BASIC));
        }
    }

    @Test
    void inputsThatAreUsedCanNotGo() {
        for (InputSet set : new InputSet[] {InputSet.BASIC, InputSet.DANGER, InputSet.HEALTH}) {
            String message = assertThrows(IllegalArgumentException.class, () -> TOUGH.withInputs(set)).getMessage();
            assertTrue(message.startsWith("Choose the inputs toughness") && message.contains(": toughness\u201d")
                    && message.contains(set.label()), message);
            assertThrows(IllegalArgumentException.class, () -> settings(set, TOUGH));
        }
    }

    @Test
    void disabledConnectionsOfOtherInputsAreDropped() {
        Genome tough = TOUGH.player();
        int basic = InputSet.BASIC.count();
        Genome disabled = Genome.of(tough.brainKind(), tough.nodes(), tough.connections().stream()
                .map(one -> one.source() < basic || one.source() >= tough.inputs() ? one : new ConnectionGene(
                        one.innovation(), one.source(), one.target(), one.weight(), false)).toList());
        Genome player = new Origin("run", 0, InputSet.TOUGHNESS, disabled).withInputs(InputSet.BASIC);
        assertTrue(player.connections().size() < disabled.connections().size());
        assertEquals(play(disabled, InputSet.TOUGHNESS), play(player, InputSet.BASIC));
    }

    @Test
    void networksOfAnotherKindAreRefused() {
        Genome basic = BASIC.player();
        assertThrows(IllegalArgumentException.class, () -> new Origin("run", 0, InputSet.DANGER, basic));
        assertThrows(IllegalArgumentException.class, () -> new Origin("run", -1, InputSet.BASIC, basic));
        Genome memory = Genome.of(BrainKind.withMemory(1), basic.nodes(), basic.connections());
        assertThrows(IllegalArgumentException.class, () -> new Origin("run", 0, InputSet.BASIC, memory));
    }

    static List<GameResult> play(Genome genome, InputSet inputs) {
        RunSettings settings = new RunSettings("run", 0, 10, 1, 1, World.RULES_VERSION, Worlds.armouredRules(),
                new Evolution(inputs, 0, 0.1, 0.2, 0.6), Instant.EPOCH);
        return IntStream.range(0, 5).mapToObj(game -> new TrainingGame(Seeds.test(game), settings,
                new BrainPlayer(genome, inputs), settings.maxSteps()).play(() -> false)).toList();
    }

    static RunSettings settings(InputSet inputs, Origin origin) {
        Rules rules = Worlds.armouredRules();
        RunSettings usual = new RunSettings("run", 42, 20, 2, World.RULES_VERSION, rules, Instant.EPOCH);
        return new RunSettings("run", 42, 20, 2, 3, usual.mode(), false, World.RULES_VERSION, rules,
                new Evolution(inputs, 6, 0.1, 0.2, 0.6), Instant.EPOCH, Optional.of(origin));
    }
}
