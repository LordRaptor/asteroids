package lu.unreal.asteroids.training;

import java.time.Instant;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/** What a run was started with, whatever its method is. It never changes. */
public sealed interface TrainingSettings permits RunSettings, PpoRunSettings {
    Method method();

    /** What the owner calls the run; its folder can be named differently. */
    String name();

    /** Decides everything that is random in the run. */
    long seed();

    /** What the networks sense. */
    InputSet inputs();

    /** What all games of the run are about. */
    GameMode mode();

    /** The longest time of a game in training, tests and replays. */
    int gameMinutes();

    /** The value of {@link World#RULES_VERSION} at the start. */
    int rulesVersion();

    /** The balance of all games of the run, also after {@code balance.json} has changed. */
    Rules rules();

    Instant created();

    /** In how many games every player is tested. They are always the same, see {@link Seeds#test}. */
    int testGames();

    /** The number of steps after which a game ends at the latest. */
    default int maxSteps() {
        return TrainingGame.steps(gameMinutes());
    }

    /**
     * Whether the balance in {@code balance.json} is another one than that of this run. The run keeps its own, so
     * this is no problem, but its players learn another game than the one that is played from the menu.
     */
    default boolean balanceChanged() {
        return !rules().equals(Rules.standard());
    }

    /**
     * Whether the run was started by a version of the game that plays differently, so that replays of old players can
     * differ from their games.
     */
    default boolean rulesChanged() {
        return rulesVersion() != World.RULES_VERSION;
    }
}
