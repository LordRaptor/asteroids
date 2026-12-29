package lu.unreal.asteroids.training;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;

/**
 * What a run that evolves networks was started with. It never changes.
 *
 * @param name what the owner calls the run; its folder can be named differently
 * @param seed decides everything that is random in the run
 * @param population the number of players in each generation, from 2 to 10,000
 * @param gamesPerPlayer the number of games that every player plays, from 1 to 100
 * @param gameMinutes the longest time of a game, from 1 to {@link #LONGEST_GAME_MINUTES}; training, test games and
 *        replays all have it
 * @param mode what all games of the run are about
 * @param risingStartLevels whether training games also start at later levels once the players have mastered the earlier
 *        ones, see {@link StartLevels}. Then every player needs at least 2 games, and the games must have levels.
 * @param rulesVersion the value of {@link lu.unreal.asteroids.world.World#RULES_VERSION} at the start
 * @param rules the balance of all games of the run, also after {@code balance.json} has changed
 * @param evolution how the networks start and grow, and which are chosen
 * @param origin the player that all networks descend from, or nothing if the first ones are random. With it,
 *        {@link Evolution#startingConnections} means nothing.
 */
public record RunSettings(String name, long seed, int population, int gamesPerPlayer, int gameMinutes,
                          GameMode mode, boolean risingStartLevels, int rulesVersion, Rules rules,
                          Evolution evolution, Instant created, Optional<Origin> origin) implements TrainingSettings {
    public static final int DEFAULT_POPULATION = 150;
    public static final int DEFAULT_GAMES_PER_PLAYER = 5;
    public static final int LONGEST_GAME_MINUTES = 60;

    /**
     * The usual longest time of a game. In survival games it only stops a player that would never lose its ship:
     * others end by themselves, and those that take long are good ones and worth the time.
     */
    public static int defaultGameMinutes(GameMode mode) {
        return switch (mode) {
            case LEVELS -> 3;
            case SURVIVAL -> 15;
        };
    }

    /** Settings for games with levels, with the usual evolution and length of games. */
    public RunSettings(String name, long seed, int population, int gamesPerPlayer, int rulesVersion, Rules rules,
                       Instant created) {
        this(name, seed, population, gamesPerPlayer, defaultGameMinutes(GameMode.LEVELS), rulesVersion, rules,
                Evolution.DEFAULT, created);
    }

    /** Settings whose games all start at level 1. */
    public RunSettings(String name, long seed, int population, int gamesPerPlayer, int gameMinutes, int rulesVersion,
                       Rules rules, Evolution evolution, Instant created) {
        this(name, seed, population, gamesPerPlayer, gameMinutes, GameMode.LEVELS, false, rulesVersion, rules,
                evolution, created);
    }

    /** Settings of a run that starts with random networks. */
    public RunSettings(String name, long seed, int population, int gamesPerPlayer, int gameMinutes, GameMode mode,
                       boolean risingStartLevels, int rulesVersion, Rules rules, Evolution evolution,
                       Instant created) {
        this(name, seed, population, gamesPerPlayer, gameMinutes, mode, risingStartLevels, rulesVersion, rules,
                evolution, created, Optional.empty());
    }

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public RunSettings {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(evolution, "evolution");
        Objects.requireNonNull(created, "created");
        check(name, gameMinutes);
        if (population < 2 || population > 10_000) {
            throw new IllegalArgumentException("The population must be from 2 to 10000: " + population);
        }
        if (gamesPerPlayer < 1 || gamesPerPlayer > 100) {
            throw new IllegalArgumentException("The games per player must be from 1 to 100: " + gamesPerPlayer);
        }
        if (risingStartLevels && mode != GameMode.LEVELS) {
            throw new IllegalArgumentException("Survival games have no levels, so they can't start at later ones");
        }
        if (risingStartLevels && gamesPerPlayer < 2) {
            throw new IllegalArgumentException("The games per player must be at least 2 to also start at later levels: "
                    + gamesPerPlayer);
        }
        if (evolution.selection().playersWithExtraGames() > population) {
            throw new IllegalArgumentException("Must be 0, or from 2 to all " + population + " players: "
                    + evolution.selection().playersWithExtraGames());
        }
        origin.ifPresent(player -> player.withInputs(evolution.inputs())); // Fails if that is impossible.
    }

    /** Checks what every run has. */
    static void check(String name, int gameMinutes) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("The name must not be empty");
        }
        if (gameMinutes < 1 || gameMinutes > LONGEST_GAME_MINUTES) {
            throw new IllegalArgumentException("The minutes of a game must be from 1 to " + LONGEST_GAME_MINUTES + ": "
                    + gameMinutes);
        }
    }

    @Override
    public Method method() {
        return Method.NEAT;
    }

    @Override
    public InputSet inputs() {
        return evolution.inputs();
    }

    @Override
    public int testGames() {
        return Seeds.TEST_GAMES;
    }

    /** How many training games the best player of each generation plays, with the extra ones of the selection. */
    public int gamesOfTheBest() {
        return gamesPerPlayer + (evolution.selection().hasExtraGames() ? Selection.EXTRA_GAMES : 0);
    }

    /** The seed of a training game that all players of a generation play. Both numbers start with 0. */
    public long trainingSeed(int generation, int game) {
        return Seeds.training(seed, evolution.selection().seedGeneration(generation), game);
    }

    /** The seed of a training game that only the best players of a generation play. Both numbers start with 0. */
    long extraSeed(int generation, int game) {
        return Seeds.extra(seed, evolution.selection().seedGeneration(generation), game);
    }
}
