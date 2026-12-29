package lu.unreal.asteroids.ppo;

import java.util.Objects;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/**
 * What the games of a training are like. How the policy learns from them is in {@link PpoLearning}.
 *
 * @param seed decides everything that is random
 * @param stepsPerDecision for how many steps of the game a decision counts
 * @param maxSteps the number of steps after which a game is cut off
 * @param roundsBetweenSaves after how many rounds the training can be saved. All games are cut off then, because they
 *        can't be saved, so it should take much longer than a game
 * @param penalties what decisions cost in training, besides the points of the game
 */
public record PpoSetup(long seed, InputSet inputs, GameMode mode, int stepsPerDecision, int maxSteps,
                       int roundsBetweenSaves, Rules rules, Penalties penalties) {
    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public PpoSetup {
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(rules, "rules");
        Objects.requireNonNull(penalties, "penalties");
        if (maxSteps < 1) {
            throw new IllegalArgumentException("maxSteps must be at least 1: " + maxSteps);
        }
        if (stepsPerDecision < 1 || stepsPerDecision > 60) {
            throw new IllegalArgumentException("The steps per decision must be from 1 to 60: " + stepsPerDecision);
        }
        if (roundsBetweenSaves < 1 || roundsBetweenSaves > 10_000) {
            throw new IllegalArgumentException("The rounds between saves must be from 1 to 10000: "
                    + roundsBetweenSaves);
        }
    }

    /** Starts a game with one ship. */
    World newWorld(long worldSeed) {
        return mode == GameMode.SURVIVAL ? World.survival(worldSeed, rules) : new World(worldSeed, 0, rules);
    }
}
