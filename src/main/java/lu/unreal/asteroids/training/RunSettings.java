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
 * @param rulesVersion the value of {@link lu.unreal.asteroids.world.World#RULES_VERSION} at the start
 * @param rules the balance of all games of the run, also after {@code balance.json} has changed
 * @param evolution how the networks start and grow
 */
public record RunSettings(String name, long seed, int population, int gamesPerPlayer, int rulesVersion,
                          Rules rules, Evolution evolution, Instant created) {
    public static final int DEFAULT_POPULATION = 150;
    public static final int DEFAULT_GAMES_PER_PLAYER = 5;

    /** Settings with the usual evolution. */
    public RunSettings(String name, long seed, int population, int gamesPerPlayer, int rulesVersion, Rules rules,
                       Instant created) {
        this(name, seed, population, gamesPerPlayer, rulesVersion, rules, Evolution.DEFAULT, created);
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
    }
}
