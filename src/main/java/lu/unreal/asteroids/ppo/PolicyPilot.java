package lu.unreal.asteroids.ppo;

import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.World;
import lu.unreal.omnius.neat.SeededRandom;
import lu.unreal.omnius.ppo.Policy;
import lu.unreal.omnius.ppo.PolicyPlayer;

/** Lets a policy control the ship, and keeps each decision for some steps, as in training. Not thread-safe. */
final class PolicyPilot implements Player {
    private static final long STREAM = 0x5A3B_1EL;

    private final PolicyPlayer player;
    private final int stepsPerDecision;
    private final boolean sampling;
    private final Senses senses = new Senses(InputSet.BASIC);
    private final double[] inputs = new double[InputSet.BASIC.count()];
    /** Draws the decisions of this game, or {@code null} before its first one. */
    private SeededRandom random;
    private Controls controls = Controls.IDLE;
    /** For how many more steps the last decision counts. */
    private int stepsLeft;

    /**
     * Creates a player.
     *
     * @param sampling whether decisions are drawn as in training; otherwise the most likely one is taken
     */
    PolicyPilot(Policy policy, int stepsPerDecision, boolean sampling) {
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
}
