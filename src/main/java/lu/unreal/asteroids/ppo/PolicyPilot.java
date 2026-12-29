package lu.unreal.asteroids.ppo;

import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.World;
import lu.unreal.omnius.neat.SeededRandom;
import lu.unreal.omnius.network.NetworkPass;
import lu.unreal.omnius.ppo.Policy;
import lu.unreal.omnius.ppo.PolicyPlayer;

/** Lets a policy control the ship, and keeps each decision for some steps, as in training. Not thread-safe. */
public final class PolicyPilot implements Player {
    private static final long STREAM = 0x5A3B_1EL;

    private final PolicyPlayer player;
    private final int stepsPerDecision;
    private final boolean sampling;
    private final Senses senses;
    private final double[] inputs;
    /** Draws the decisions of this game, or {@code null} before its first one. */
    private SeededRandom random;
    private Controls controls = Controls.IDLE;
    /** For how many more steps the last decision counts. */
    private int stepsLeft;

    /**
     * Creates a player.
     *
     * @param set what the policy senses
     * @param sampling whether decisions are drawn as in training; otherwise the most likely one is taken
     * @throws IllegalArgumentException if the policy has another number of inputs or decides about something else
     */
    public PolicyPilot(Policy policy, InputSet set, int stepsPerDecision, boolean sampling) {
        if (policy.inputs() != set.count() || !policy.actions().equals(Decisions.SPACE)) {
            throw new IllegalArgumentException("the policy must have " + set.count() + " inputs and " + Decisions.SPACE
                    + ": " + policy.inputs() + " and " + policy.actions());
        }
        senses = new Senses(set);
        inputs = new double[set.count()];
        player = policy.newPlayer();
        this.stepsPerDecision = stepsPerDecision;
        this.sampling = sampling;
    }

    @Override
    public Controls decide(World world) {
        if (stepsLeft == 0) {
            if (random == null) {
                random = SeededRandom.derived(STREAM, world.seed());
            }
            senses.read(world, inputs);
            controls = Decisions.controls(sampling ? player.sample(inputs, random) : player.best(inputs));
            stepsLeft = stepsPerDecision;
        }
        stepsLeft--;
        return controls;
    }

    @Override
    public void reset() {
        random = null;
        stepsLeft = 0;
    }

    /** The values of the network in the last decision, for showing them. The inputs are layer 0. */
    public NetworkPass network() {
        return player.pass();
    }

    /**
     * How likely each option was in the last decision, for showing it.
     *
     * @param option its position in {@link Decisions#LABELS}
     */
    public double probability(int option) {
        return option < 3 ? player.probability(0, option) : player.probability(option - 2, 1);
    }
}
