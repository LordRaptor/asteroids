package lu.unreal.asteroids.training;

import java.time.Instant;
import java.util.Objects;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.ppo.Penalties;
import lu.unreal.asteroids.ppo.PpoLearning;
import lu.unreal.asteroids.ppo.PpoSetup;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/**
 * What a run with PPO was started with.
 *
 * @param gameMinutes the longest time of a game, from 1 to {@link RunSettings#LONGEST_GAME_MINUTES}
 * @param stepsPerDecision for how many steps of the game a decision counts, from 1 to 60
 * @param roundsBetweenSaves after how many rounds the run is saved. Running games can't be saved, so all are cut off
 *        then, and it can't be changed later: that would change the results
 * @param learning how the network learns
 * @param penalties what decisions cost in training only
 */
public record PpoRunSettings(String name, long seed, InputSet inputs, GameMode mode, int gameMinutes,
                          int stepsPerDecision, int roundsBetweenSaves, PpoLearning learning, Penalties penalties,
                          int rulesVersion, Rules rules, Instant created) implements TrainingSettings {
    /** 15 decisions a second. */
    public static final int DEFAULT_STEPS_PER_DECISION = 4;

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public PpoRunSettings {
        Objects.requireNonNull(learning, "learning");
        Objects.requireNonNull(created, "created");
        RunSettings.check(name, gameMinutes);
        // Checks the others.
        new PpoSetup(seed, inputs, mode, stepsPerDecision, 1, roundsBetweenSaves, rules, penalties);
    }

    /** Settings that a run has unless the user chooses others. It starts now, with the rules of today. */
    public static PpoRunSettings usual(String name, long seed, GameMode mode) {
        return new PpoRunSettings(name, seed, InputSet.BASIC, mode, RunSettings.defaultGameMinutes(mode),
                DEFAULT_STEPS_PER_DECISION, defaultRoundsBetweenSaves(mode), PpoLearning.DEFAULT, Penalties.NONE,
                World.RULES_VERSION, Rules.standard(), Instant.now());
    }

    public PpoRunSettings withName(String newName) {
        return new PpoRunSettings(newName, seed, inputs, mode, gameMinutes, stepsPerDecision, roundsBetweenSaves,
                learning, penalties, rulesVersion, rules, created);
    }

    public PpoRunSettings withPenalties(Penalties newPenalties) {
        return new PpoRunSettings(name, seed, inputs, mode, gameMinutes, stepsPerDecision, roundsBetweenSaves,
                learning, newPenalties, rulesVersion, rules, created);
    }

    public PpoRunSettings withTimes(int newGameMinutes, int newStepsPerDecision, int newRoundsBetweenSaves) {
        return new PpoRunSettings(name, seed, inputs, mode, newGameMinutes, newStepsPerDecision,
                newRoundsBetweenSaves, learning, penalties, rulesVersion, rules, created);
    }

    /**
     * How often runs are saved unless the user chooses something else. With the usual settings, each place plays 7
     * minutes in 50 rounds, and 28 in 200: longer than the longest game, so that the ends of games are seen too.
     */
    public static int defaultRoundsBetweenSaves(GameMode mode) {
        return switch (mode) {
            case LEVELS -> 50;
            case SURVIVAL -> 200;
        };
    }

    @Override
    public Method method() {
        return Method.PPO;
    }

    @Override
    public int testGames() {
        return Seeds.PPO_TEST_GAMES;
    }

    /** @param maxSteps the length of the games, usually {@link #maxSteps()} */
    PpoSetup setup(int maxSteps) {
        return new PpoSetup(seed, inputs, mode, stepsPerDecision, maxSteps, roundsBetweenSaves, rules, penalties);
    }

    /** For how many minutes all training games together were played in some rounds, about. */
    public double minutesPlayed(int rounds) {
        return (double) rounds * learning.decisionsPerRound() * stepsPerDecision / TrainingGame.steps(1);
    }
}
