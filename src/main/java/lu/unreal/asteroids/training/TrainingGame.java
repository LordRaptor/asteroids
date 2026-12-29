package lu.unreal.asteroids.training;

import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/**
 * A game with one ship and a limited length, with levels or of survival. Training, tests and replays all use it, so a
 * replay ends exactly where the original game did. Not thread-safe.
 */
public final class TrainingGame {
    /**
     * The longest time without hitting an asteroid in games with levels: 20 seconds. Survival games need no such limit,
     * because the asteroids that nobody destroys end them.
     */
    public static final int MAX_STEPS_WITHOUT_HIT = 1_200;

    private static final int STEPS_BETWEEN_CHECKS = 600;

    private final World world;
    private final Player player;
    private final int maxSteps;
    private final int maxStepsWithoutHit;
    private final int startLevel;

    /**
     * Starts a game of a run and resets the player.
     *
     * @param settings decide the rules and the mode
     * @param maxSteps when the game ends at the latest, usually {@link TrainingSettings#maxSteps}
     */
    public TrainingGame(long seed, TrainingSettings settings, Player player, int maxSteps) {
        this(seed, settings, player, maxSteps, 1);
    }

    /** Starts a game of a run at a later level. */
    TrainingGame(long seed, TrainingSettings settings, Player player, int maxSteps, int startLevel) {
        this(settings.mode() == GameMode.SURVIVAL ? World.survival(seed, settings.rules())
                : new World(seed, 0, settings.rules(), startLevel), player, maxSteps,
                settings.mode() == GameMode.SURVIVAL ? Integer.MAX_VALUE : MAX_STEPS_WITHOUT_HIT);
    }

    /**
     * Starts a game with levels and resets the player.
     *
     * @param maxSteps when the game ends at the latest, see {@link TrainingSettings#maxSteps}
     */
    public TrainingGame(long seed, Rules rules, Player player, int maxSteps) {
        this(seed, rules, player, maxSteps, MAX_STEPS_WITHOUT_HIT, 1);
    }

    /** Starts a game with levels at a later one. */
    TrainingGame(long seed, Rules rules, Player player, int maxSteps, int maxStepsWithoutHit, int startLevel) {
        this(new World(seed, 0, rules, startLevel), player, maxSteps, maxStepsWithoutHit);
    }

    private TrainingGame(World world, Player player, int maxSteps, int maxStepsWithoutHit) {
        this.world = world;
        startLevel = world.level();
        this.player = player;
        this.maxSteps = maxSteps;
        this.maxStepsWithoutHit = maxStepsWithoutHit;
        player.reset();
    }

    /** The number of steps in some minutes. */
    static int steps(int minutes) {
        return minutes * 60 * 60;
    }

    /**
     * Plays a whole game with levels.
     *
     * @param cancelled asked before the game and every 10 seconds of game time
     * @throws CancellationException if the game was cancelled
     */
    public static GameResult play(long seed, Rules rules, Player player, int maxSteps, BooleanSupplier cancelled) {
        return new TrainingGame(seed, rules, player, maxSteps).play(cancelled);
    }

    GameResult play(BooleanSupplier cancelled) {
        return playUntil(maxSteps, cancelled);
    }

    /** Plays on to the given step, or to the end if that comes first. Returns the result so far. */
    GameResult playUntil(int step, BooleanSupplier cancelled) {
        while (!finished() && world.steps() < step) {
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

    /** Whether the time limit has ended the game. */
    public boolean outOfTime() {
        return !world.gameOver() && world.steps() >= maxSteps;
    }

    /**
     * Whether the player has cleared the level at which the game started, or survived until the time limit. The latter
     * counts too, because later levels take longer than a game. Being stopped for too long without a hit does not.
     */
    public boolean mastered() {
        return world.level() > startLevel
                || outOfTime() && world.steps() - world.lastHitStep() < maxStepsWithoutHit;
    }

    /** Lets the player make one step. Does nothing once the game is finished. */
    public void step() {
        if (!finished()) {
            world.step(player.decide(world));
        }
    }

    /** The result so far. */
    public GameResult result() {
        return new GameResult(world.score(), world.seconds(), world.shotsFired(), world.shotsHit(), mastered());
    }
}
