package lu.unreal.asteroids;

import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

/**
 * Speed of games without a window on one thread, in steps per second. Divided by 60, that is seconds of game time per
 * second.
 */
@State(Scope.Thread)
public class GameBenchmark {
    private static final int STEPS = 600;
    private static final int CROWDED_LEVEL = 9;
    /** So many that the processor cannot learn them by heart. */
    private static final int CROWDED_WORLDS = 64;

    private final Player spinner = new SpinAndFirePlayer();
    private final Games spinAndFireGames = new Games(new SpinAndFirePlayer());
    private final Games brainGames = new Games(Games.brainPlayer());
    private final Senses senses = new Senses(InputSet.BASIC);
    private final double[] inputs = new double[InputSet.BASIC.count()];
    private final Senses dangerSenses = new Senses(InputSet.DANGER);
    private final double[] dangerInputs = new double[InputSet.DANGER.count()];
    private final Senses toughnessSenses = new Senses(InputSet.TOUGHNESS);
    private final double[] toughnessInputs = new double[InputSet.TOUGHNESS.count()];
    private final Senses healthSenses = new Senses(InputSet.HEALTH);
    private final double[] healthInputs = new double[InputSet.HEALTH.count()];
    private final World[] crowdedWorlds = new World[CROWDED_WORLDS];
    private int next;

    @Setup
    public void setUp() {
        for (int i = 0; i < CROWDED_WORLDS; i++) {
            // Between 0 and 10 seconds into the game, so that they have asteroids of all sizes.
            crowdedWorlds[i] = playCrowded(i, STEPS * i / CROWDED_WORLDS);
        }
    }

    /** Whole games of a player without a network. */
    @Benchmark
    @OperationsPerInvocation(STEPS)
    public World spinAndFire() {
        return spinAndFireGames.play(STEPS);
    }

    /** Whole games of a player with a network. */
    @Benchmark
    @OperationsPerInvocation(STEPS)
    public World brain() {
        return brainGames.play(STEPS);
    }

    /** The first 10 seconds of level 9, always shielded, without a network. */
    @Benchmark
    @OperationsPerInvocation(STEPS)
    public World crowded() {
        next = (next + 1) % CROWDED_WORLDS;
        return playCrowded(next, STEPS);
    }

    /** Only reads what a network senses, in level 9. */
    @Benchmark
    public double[] sensesOnly() {
        next = (next + 1) % CROWDED_WORLDS;
        senses.read(crowdedWorlds[next], inputs);
        return inputs;
    }

    /** The same with the inputs about the most urgent danger. */
    @Benchmark
    public double[] sensesWithDanger() {
        next = (next + 1) % CROWDED_WORLDS;
        dangerSenses.read(crowdedWorlds[next], dangerInputs);
        return dangerInputs;
    }

    /** The same with the inputs about armour, although no asteroid here has any. */
    @Benchmark
    public double[] sensesWithToughness() {
        next = (next + 1) % CROWDED_WORLDS;
        toughnessSenses.read(crowdedWorlds[next], toughnessInputs);
        return toughnessInputs;
    }

    /** The same with the inputs about hit points. */
    @Benchmark
    public double[] sensesWithHealth() {
        next = (next + 1) % CROWDED_WORLDS;
        healthSenses.read(crowdedWorlds[next], healthInputs);
        return healthInputs;
    }

    private World playCrowded(long seed, int steps) {
        World world = Worlds.crowded(seed, CROWDED_LEVEL, 0, Worlds.RULES);
        for (int i = 0; i < steps; i++) {
            Worlds.raiseShield(world);
            world.step(spinner.decide(world));
        }
        return world;
    }
}
