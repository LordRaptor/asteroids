package lu.unreal.asteroids.ui;

import java.awt.event.KeyEvent;
import java.util.LinkedHashSet;
import java.util.Set;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;

/** A person at the keyboard: arrow keys or WASD to fly, Space to fire. */
public final class KeyboardPlayer implements Player {
    /** The keys held down, in the order in which they were pressed. Repeated presses don't change the order. */
    private final Set<Integer> held = new LinkedHashSet<>();

    void pressed(int keyCode) {
        held.add(keyCode);
    }

    void released(int keyCode) {
        held.remove(keyCode);
    }

    /** Forgets all held keys, for when their release may go unnoticed. */
    void releaseAll() {
        held.clear();
    }

    /** Of several turn keys, the one pressed last counts. */
    @Override
    public Controls decide(World world) {
        Turn turn = Turn.NONE;
        boolean thrust = false;
        boolean fire = false;
        for (int key : held) {
            switch (key) {
                case KeyEvent.VK_LEFT, KeyEvent.VK_A -> turn = Turn.LEFT;
                case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> turn = Turn.RIGHT;
                case KeyEvent.VK_UP, KeyEvent.VK_W -> thrust = true;
                case KeyEvent.VK_SPACE -> fire = true;
                default -> { }
            }
        }
        return Controls.of(turn, thrust, fire);
    }
}
