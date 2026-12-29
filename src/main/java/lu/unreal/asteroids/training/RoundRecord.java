package lu.unreal.asteroids.training;

import java.util.Objects;
import lu.unreal.asteroids.ppo.PolicyPilot;
import lu.unreal.omnius.ppo.Policy;

/**
 * What the network of a run with PPO was like after some rounds.
 *
 * @param round the number of rounds; 0 is the untrained network
 * @param policy decides what to do
 * @param testScore the average points in the test games, in which it always does what it finds best
 * @param pointsPerMinute the points per minute of play in the training games since the player before, in which it also
 *        tries things out; NaN if not known. The average points of games would jump after every save, because all games
 *        start anew then and short ones end first
 */
public record RoundRecord(int round, Policy policy, double testScore, double pointsPerMinute)
        implements PlayerRecord {
    public RoundRecord {
        Objects.requireNonNull(policy, "policy");
        if (round < 0) {
            throw new IllegalArgumentException("round must not be negative: " + round);
        }
        if (!Double.isFinite(testScore) || Double.isInfinite(pointsPerMinute)) {
            throw new IllegalArgumentException("scores must be finite: " + testScore + ", " + pointsPerMinute);
        }
    }

    @Override
    public int number() {
        return round;
    }

    @Override
    public double trainingAverage() {
        return pointsPerMinute;
    }

    @Override
    public PolicyPilot newPlayer(TrainingSettings settings) {
        return newPlayer(settings, false);
    }

    /** @param sampling whether to try things out as in training, instead of always doing what it finds best */
    public PolicyPilot newPlayer(TrainingSettings settings, boolean sampling) {
        if (!(settings instanceof PpoRunSettings ppo)) {
            throw new IllegalArgumentException("the settings belong to another method");
        }
        return new PolicyPilot(policy, ppo.inputs(), ppo.stepsPerDecision(), sampling);
    }
}
