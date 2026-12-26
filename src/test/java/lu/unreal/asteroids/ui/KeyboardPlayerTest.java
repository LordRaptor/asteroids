package lu.unreal.asteroids.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.event.KeyEvent;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import org.junit.jupiter.api.Test;

class KeyboardPlayerTest {
    private final World world = new World(1, 0);
    private final KeyboardPlayer player = new KeyboardPlayer();

    @Test
    void releasingOneTurnKeyReturnsToTheOther() {
        player.pressed(KeyEvent.VK_LEFT);
        player.pressed(KeyEvent.VK_RIGHT);
        player.pressed(KeyEvent.VK_LEFT); // repeated by the keyboard, not pressed anew
        assertEquals(Turn.RIGHT, player.decide(world).turn());
        player.released(KeyEvent.VK_RIGHT);
        assertEquals(Turn.LEFT, player.decide(world).turn());
        player.released(KeyEvent.VK_LEFT);
        assertEquals(Turn.NONE, player.decide(world).turn());
    }

    @Test
    void releaseAllForgetsHeldKeys() {
        player.pressed(KeyEvent.VK_LEFT);
        player.pressed(KeyEvent.VK_UP);
        player.pressed(KeyEvent.VK_SPACE);
        player.releaseAll();
        assertEquals(Controls.IDLE, player.decide(world));
    }

    @Test
    void arrowsAndLettersDoTheSame() {
        assertKeys(Controls.of(Turn.LEFT, false, false), KeyEvent.VK_LEFT, KeyEvent.VK_A);
        assertKeys(Controls.of(Turn.RIGHT, false, false), KeyEvent.VK_RIGHT, KeyEvent.VK_D);
        assertKeys(Controls.of(Turn.NONE, true, false), KeyEvent.VK_UP, KeyEvent.VK_W);
        assertKeys(Controls.of(Turn.NONE, false, true), KeyEvent.VK_SPACE);
    }

    private void assertKeys(Controls expected, int... keyCodes) {
        for (int keyCode : keyCodes) {
            player.pressed(keyCode);
            assertEquals(expected, player.decide(world));
            player.released(keyCode);
        }
    }
}
