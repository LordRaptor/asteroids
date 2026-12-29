package lu.unreal.asteroids.training;

import lu.unreal.omnius.neat.SeededRandom;

/** The seeds of all games that belong to training. Saved runs depend on them, so they must never change. */
public final class Seeds {
    /** The number of test games of each player that evolved. */
    public static final int TEST_GAMES = 10;

    /**
     * The number of test games of each player of a run with PPO: all of the others, and more, because it has few
     * players.
     */
    public static final int PPO_TEST_GAMES = 100;

    /** The number of games that compare finished players. */
    public static final int EVALUATION_GAMES = 100;

    private static final long TEST_SEED = 0x7E57_5EEDL;
    private static final long EVALUATION_SEED = 0xE7A1_5EEDL;
    private static final long START_LEVEL_SEED = 0x57A7_5EEDL;
    private static final long EXTRA_SEED = 0xE87A_5EEDL;

    private Seeds() {
    }

    /**
     * The seed of a game that all players of a generation play. Both numbers start with 0. Runs can play those of the first
     * generation again and again, see {@link RunSettings#trainingSeed}.
     */
    public static long training(long runSeed, int generation, int game) {
        return SeededRandom.derived(runSeed, generation, game).nextLong();
    }

    /**
     * The seed of a game that only the best players of a generation play, from 0 to {@link Selection#EXTRA_GAMES} - 1.
     * Runs use it through {@link RunSettings#extraSeed}.
     */
    static long extra(long runSeed, int generation, int game) {
        return SeededRandom.derived(EXTRA_SEED, runSeed, generation, game).nextLong();
    }

    /**
     * The seed of a game that decides whether the start level rises, from 0 to {@link StartLevels#GAMES} - 1. Every
     * generation gets others, so that no player can be chosen for its luck in them, and a level can't be passed by
     * learning ten games.
     */
    static long startLevel(long runSeed, int generation, int game) {
        return SeededRandom.derived(START_LEVEL_SEED, runSeed, generation, game).nextLong();
    }

    /**
     * The seed of a game that compares a finished player with another one, from 0 to {@link #EVALUATION_GAMES} - 1.
     * Nothing else may use these games: a player that was chosen by its score in some games was also lucky in them.
     */
    public static long evaluation(int game) {
        return SeededRandom.derived(EVALUATION_SEED, game).nextLong();
    }

    /** The seed of a test game, from 0 to {@link TrainingSettings#testGames} - 1. They are the same in all runs. */
    public static long test(int game) {
        return SeededRandom.derived(TEST_SEED, game).nextLong();
    }
}
