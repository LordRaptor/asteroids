package lu.unreal.asteroids.player;

import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import lu.unreal.omnius.brain.Brain;
import lu.unreal.omnius.genome.Genome;

/** Lets a network control the ship. Not thread-safe. */
public final class BrainPlayer implements Player {
    private static final double TURN_THRESHOLD = 0.3;

    private final Senses senses = new Senses();
    private final double[] inputs = new double[Senses.INPUTS];
    private final double[] outputs = new double[Senses.OUTPUTS];
    private final Brain brain;

    /**
     * Creates a player.
     *
     * @throws IllegalArgumentException if the genome has other inputs or outputs than {@link Senses} describes
     */
    public BrainPlayer(Genome genome) {
        if (genome.inputs() != Senses.INPUTS || genome.outputs() != Senses.OUTPUTS) {
            throw new IllegalArgumentException("genome must have " + Senses.INPUTS + " inputs and "
                    + Senses.OUTPUTS + " outputs: " + genome.inputs() + " and " + genome.outputs());
        }
        brain = Brain.of(genome);
    }

    @Override
    public Controls decide(World world) {
        senses.read(world, inputs);
        brain.tick(inputs, outputs);
        Turn turn = Turn.NONE;
        if (outputs[0] < -TURN_THRESHOLD) {
            turn = Turn.LEFT;
        } else if (outputs[0] > TURN_THRESHOLD) {
            turn = Turn.RIGHT;
        }
        return Controls.of(turn, outputs[1] > 0, outputs[2] > 0);
    }

    /** Makes the network forget the last game. */
    @Override
    public void reset() {
        brain.reset();
    }

    /** The running network, for showing its state. */
    public Brain brain() {
        return brain;
    }
}
