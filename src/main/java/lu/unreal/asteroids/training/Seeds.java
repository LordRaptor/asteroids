package lu.unreal.asteroids.training;

import lu.unreal.omnius.neat.SeededRandom;

/** The seeds of all games that belong to training. Saved runs depend on them, so they must never change. */
public final class Seeds {
    /** The number of test games. */
    public static final int TEST_GAMES = 10;

    private static final long TEST_SEED = 0x7E57_5EEDL;

    private Seeds() {
    }

    /** The seed of a game that all players of a generation play. Both numbers start with 0. */
    public static long training(long runSeed, int generation, int game) {
        return SeededRandom.derived(runSeed, generation, game).nextLong();
    }

    /** The seed of a test game, from 0 to {@link #TEST_GAMES} - 1. They are the same in all runs. */
    public static long test(int game) {
        return SeededRandom.derived(TEST_SEED, game).nextLong();
    }
}
