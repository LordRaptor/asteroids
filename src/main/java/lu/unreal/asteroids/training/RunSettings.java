package lu.unreal.asteroids.training;

import java.time.Instant;
import java.util.Objects;
import lu.unreal.asteroids.world.Rules;

/**
 * What a training run was started with. It never changes.
 *
 * @param name what the owner calls the run; its folder can be named differently
 * @param seed decides everything that is random in the run
 * @param population the number of players in each generation, from 2 to 10,000
 * @param gamesPerPlayer the number of games that every player plays, from 1 to 100
 * @param gameMinutes the longest time of a game, from 1 to {@link #LONGEST_GAME_MINUTES}; training, test games and
 *        replays all have it
 * @param risingStartLevels whether training games also start at later levels once the players have mastered the earlier
 *        ones, see {@link StartLevels}. Then every player needs at least 2 games.
 * @param rulesVersion the value of {@link lu.unreal.asteroids.world.World#RULES_VERSION} at the start
 * @param rules the balance of all games of the run, also after {@code balance.json} has changed
 * @param evolution how the networks start and grow
 */
public record RunSettings(String name, long seed, int population, int gamesPerPlayer, int gameMinutes,
                          boolean risingStartLevels, int rulesVersion, Rules rules, Evolution evolution, Instant created) {
    public static final int DEFAULT_POPULATION = 150;
    public static final int DEFAULT_GAMES_PER_PLAYER = 5;
    public static final int DEFAULT_GAME_MINUTES = 3;
    public static final int LONGEST_GAME_MINUTES = 60;

    /** Settings with the usual evolution and length of games. */
    public RunSettings(String name, long seed, int population, int gamesPerPlayer, int rulesVersion, Rules rules,
                       Instant created) {
        this(name, seed, population, gamesPerPlayer, DEFAULT_GAME_MINUTES, rulesVersion, rules, Evolution.DEFAULT,
                created);
    }

    /** Settings whose games all start at level 1. */
    public RunSettings(String name, long seed, int population, int gamesPerPlayer, int gameMinutes, int rulesVersion,
                       Rules rules, Evolution evolution, Instant created) {
        this(name, seed, population, gamesPerPlayer, gameMinutes, false, rulesVersion, rules, evolution, created);
    }

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public RunSettings {
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(evolution, "evolution");
        Objects.requireNonNull(created, "created");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("The name must not be empty");
        }
        if (population < 2 || population > 10_000) {
            throw new IllegalArgumentException("The population must be from 2 to 10000: " + population);
        }
        if (gamesPerPlayer < 1 || gamesPerPlayer > 100) {
            throw new IllegalArgumentException("The games per player must be from 1 to 100: " + gamesPerPlayer);
        }
        if (risingStartLevels && gamesPerPlayer < 2) {
            throw new IllegalArgumentException("The games per player must be at least 2 to also start at later levels: "
                    + gamesPerPlayer);
        }
        if (gameMinutes < 1 || gameMinutes > LONGEST_GAME_MINUTES) {
            throw new IllegalArgumentException("The minutes of a game must be from 1 to " + LONGEST_GAME_MINUTES + ": "
                    + gameMinutes);
        }
    }

    /** The number of steps after which a game ends at the latest. */
    public int maxSteps() {
        return TrainingGame.steps(gameMinutes);
    }
}
