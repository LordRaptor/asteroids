package lu.unreal.asteroids.player;

import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import lu.unreal.omnius.neat.SeededRandom;

/** Presses random keys and changes them every 10 steps. The same seed always presses the same keys. */
public final class RandomPlayer implements Player {
    private static final int STEPS_BETWEEN_CHANGES = 10;
    private static final Turn[] TURNS = Turn.values();

    private final long seed;
    private SeededRandom random;
    private Controls controls;
    private int stepsLeft;

    public RandomPlayer(long seed) {
        this.seed = seed;
        reset();
    }

    @Override
    public Controls decide(World world) {
        if (stepsLeft == 0) {
            controls = Controls.of(TURNS[random.nextInt(TURNS.length)], random.nextInt(4) == 0,
                    random.nextInt(4) > 0);
            stepsLeft = STEPS_BETWEEN_CHANGES;
        }
        stepsLeft--;
        return controls;
    }

    @Override
    public void reset() {
        random = new SeededRandom(seed);
        stepsLeft = 0;
    }
}
