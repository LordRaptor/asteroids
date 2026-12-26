package lu.unreal.asteroids;

import lu.unreal.asteroids.world.World;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Threads;

/**
 * Speed of games with a network on several threads, in steps per second of all threads together. Every thread plays
 * its own games, as in training. Seven threads leave one free on a computer with eight.
 */
@State(Scope.Thread)
public class ParallelBenchmark {
    private static final int STEPS = 600;

    private final Games games = new Games(Games.brainPlayer());

    @Benchmark
    @Threads(1)
    @OperationsPerInvocation(STEPS)
    public World threads1() {
        return games.play(STEPS);
    }

    @Benchmark
    @Threads(2)
    @OperationsPerInvocation(STEPS)
    public World threads2() {
        return games.play(STEPS);
    }

    @Benchmark
    @Threads(4)
    @OperationsPerInvocation(STEPS)
    public World threads4() {
        return games.play(STEPS);
    }

    @Benchmark
    @Threads(7)
    @OperationsPerInvocation(STEPS)
    public World threads7() {
        return games.play(STEPS);
    }
}
