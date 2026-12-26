package lu.unreal.asteroids.training;

import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/**
 * A game with one ship and a limited length. Training, tests and replays all use it, so a replay ends exactly where
 * the original game did. Not thread-safe.
 */
public final class TrainingGame {
    /** The longest game: 3 minutes. */
    public static final int MAX_STEPS = 10_800;
    /** The longest time without hitting an asteroid: 20 seconds. */
    public static final int MAX_STEPS_WITHOUT_HIT = 1_200;

    private static final int STEPS_BETWEEN_CHECKS = 600;

    private final World world;
    private final Player player;
    private final int maxSteps;
    private final int maxStepsWithoutHit;

    /** Starts a game and resets the player. */
    public TrainingGame(long seed, Rules rules, Player player) {
        this(seed, rules, player, MAX_STEPS, MAX_STEPS_WITHOUT_HIT);
    }

    /** Starts a game with other limits, for tests. */
    TrainingGame(long seed, Rules rules, Player player, int maxSteps, int maxStepsWithoutHit) {
        world = new World(seed, 0, rules);
        this.player = player;
        this.maxSteps = maxSteps;
        this.maxStepsWithoutHit = maxStepsWithoutHit;
        player.reset();
    }

    /**
     * Plays a whole game.
     *
     * @param cancelled asked before the game and every 10 seconds of game time
     * @throws CancellationException if the game was cancelled
     */
    public static GameResult play(long seed, Rules rules, Player player, BooleanSupplier cancelled) {
        return new TrainingGame(seed, rules, player).play(cancelled);
    }

    GameResult play(BooleanSupplier cancelled) {
        while (!finished()) {
            if (world.steps() % STEPS_BETWEEN_CHECKS == 0 && cancelled.getAsBoolean()) {
                throw new CancellationException("the game was cancelled");
            }
            step();
        }
        return result();
    }

    /** The game itself, for drawing it. */
    public World world() {
        return world;
    }

    /** Whether the ship is lost or a limit is reached. */
    public boolean finished() {
        return world.gameOver() || world.steps() >= maxSteps
                || world.steps() - world.lastHitStep() >= maxStepsWithoutHit;
    }

    /** Lets the player make one step. Does nothing once the game is finished. */
    public void step() {
        if (!finished()) {
            world.step(player.decide(world));
        }
    }

    /** The result so far. */
    public GameResult result() {
        return new GameResult(world.score(), world.seconds(), world.shotsFired(), world.shotsHit());
    }
}
