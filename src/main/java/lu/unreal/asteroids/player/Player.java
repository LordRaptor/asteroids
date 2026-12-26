package lu.unreal.asteroids.player;

import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.World;

/** Controls the ship: a person, a script or a network. */
public interface Player {
    /**
     * Decides what to do in the next step. Called once before each step.
     *
     * @param world the game as it is now; must not be changed
     */
    Controls decide(World world);

    /** Forgets everything about the last game. Called before each new game. */
    default void reset() {
    }
}
