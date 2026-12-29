package lu.unreal.asteroids.ppo;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.omnius.ppo.PpoSettings;
import lu.unreal.omnius.ppo.Schedule;

/**
 * How a policy learns, as far as people can choose it. Everything else has the usual value of Omnius. The reasons for
 * the usual values are in {@code docs/benchmarks/ppo.md}.
 *
 * @param worlds how many games are played side by side
 * @param stepsPerRound how many decisions each of them brings in a round
 * @param layers the number of nodes in each hidden layer of the policy, and of the network that estimates how a game
 *        goes on
 * @param learningRate how far the weights move at first
 * @param plannedRounds during so many rounds, the learning rate and the entropy bonus fall evenly to a tenth and then
 *        stay there; with 0 they never change
 * @param discount how much a reward still counts one decision earlier
 * @param advantageDecay how far ahead real rewards are used instead of estimates, from 0 to 1
 * @param entropyBonus how much it pays to try things out
 * @param epochs how often the network learns from the same decisions
 * @param minibatches into how many parts they are divided
 */
public record PpoLearning(int worlds, int stepsPerRound, List<Integer> layers, double learningRate, int plannedRounds,
                          double discount, double advantageDecay, double entropyBonus, int epochs, int minibatches) {
    /**
     * With 15 decisions a second, the discount lets a reward after the 2 seconds of a shot still count 86%, and after
     * 13 seconds more than a third.
     */
    public static final PpoLearning DEFAULT =
            new PpoLearning(128, 128, List.of(64, 64), 3e-4, 0, 0.995, 0.95, 0.01, 4, 16);

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public PpoLearning {
        layers = List.copyOf(layers);
        whole("The games side by side", worlds, 1, 1024);
        whole("The decisions per game and round", stepsPerRound, 1, 4096);
        if (layers.isEmpty() || layers.size() > 5 || layers.stream().anyMatch(size -> size < 1 || size > 512)) {
            throw new IllegalArgumentException("Up to 5 hidden layers must have 1 to 512 nodes each, such as 64,64: "
                    + text(layers));
        }
        if (!(learningRate > 0 && learningRate <= 0.1)) {
            throw new IllegalArgumentException("The learning rate must be above 0, up to 0.1: " + learningRate);
        }
        whole("The planned rounds", plannedRounds, 0, 1_000_000);
        share("The discount", discount);
        share("The advantage decay", advantageDecay);
        share("The entropy bonus", entropyBonus);
        whole("The passes over each round", epochs, 1, 100);
        whole("The minibatches", minibatches, 1, 1024);
        if (worlds * stepsPerRound < 2 * minibatches) {
            throw new IllegalArgumentException("A round has only " + worlds * stepsPerRound
                    + " decisions, but each of the minibatches needs 2: " + minibatches);
        }
    }

    private static void whole(String name, int value, int lowest, int highest) {
        if (value < lowest || value > highest) {
            throw new IllegalArgumentException(name + " must be from " + lowest + " to " + highest + ": " + value);
        }
    }

    private static void share(String name, double value) {
        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException(name + " must be from 0 to 1: " + value);
        }
    }

    /** Writes a setting as a person would, 0.0003 and not 3.0E-4. */
    public static String text(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    /**
     * Reads the sizes of layers.
     *
     * @param text such as {@code 64,64}
     * @throws IllegalArgumentException if it is something else
     */
    public static List<Integer> layers(String text) {
        try {
            return Arrays.stream(text.split(",", -1)).map(size -> Integer.valueOf(size.strip())).toList();
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Hidden layers must be numbers with commas between, such as 64,64: "
                    + text, e);
        }
    }

    /** Writes the sizes of layers, as {@link #layers(String)} reads them. */
    public static String text(List<Integer> layers) {
        return layers.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    public PpoLearning withLayers(List<Integer> newLayers) {
        return new PpoLearning(worlds, stepsPerRound, newLayers, learningRate, plannedRounds, discount, advantageDecay,
                entropyBonus, epochs, minibatches);
    }

    public PpoLearning withRates(double newLearningRate, int newPlannedRounds, double newEntropyBonus) {
        return new PpoLearning(worlds, stepsPerRound, layers, newLearningRate, newPlannedRounds, discount,
                advantageDecay, newEntropyBonus, epochs, minibatches);
    }

    public PpoLearning withRewards(double newDiscount, double newAdvantageDecay) {
        return new PpoLearning(worlds, stepsPerRound, layers, learningRate, plannedRounds, newDiscount,
                newAdvantageDecay, entropyBonus, epochs, minibatches);
    }

    public PpoLearning withRound(int newWorlds, int newStepsPerRound, int newEpochs, int newMinibatches) {
        return new PpoLearning(newWorlds, newStepsPerRound, layers, learningRate, plannedRounds, discount,
                advantageDecay, entropyBonus, newEpochs, newMinibatches);
    }

    /** The number of decisions that a round learns from. */
    public int decisionsPerRound() {
        return worlds * stepsPerRound;
    }

    PpoSettings settings(InputSet inputs) {
        return PpoSettings.builder(inputs.count(), Decisions.SPACE, worlds).stepsPerRound(stepsPerRound)
                .policyLayers(layers).valueLayers(layers).learningRate(falling(learningRate)).discount(discount)
                .advantageDecay(advantageDecay).entropyBonus(falling(entropyBonus)).epochs(epochs)
                .minibatches(minibatches).build();
    }

    private Schedule falling(double value) {
        return plannedRounds == 0 ? Schedule.constant(value) : Schedule.linear(value, value / 10, plannedRounds);
    }

    /** The settings of a saved training. */
    static PpoLearning of(PpoSettings settings) {
        return new PpoLearning(settings.worlds(), settings.stepsPerRound(), settings.policyLayers(),
                settings.learningRate().from(), settings.learningRate().rounds(), settings.discount(),
                settings.advantageDecay(), settings.entropyBonus().from(), settings.epochs(), settings.minibatches());
    }
}
