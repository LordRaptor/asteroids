package lu.unreal.asteroids.player;

import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;

/** Spins to the right and holds fire. The yardstick for evolved players. */
public final class SpinAndFirePlayer implements Player {
    private static final Controls SPIN_AND_FIRE = Controls.of(Turn.RIGHT, false, true);

    @Override
    public Controls decide(World world) {
        return SPIN_AND_FIRE;
    }
}
