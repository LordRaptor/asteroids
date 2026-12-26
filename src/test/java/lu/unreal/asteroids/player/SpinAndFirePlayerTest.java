package lu.unreal.asteroids.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

class SpinAndFirePlayerTest {
    @Test
    void spinsFiresAndScores() {
        Player player = new SpinAndFirePlayer();
        World world = new World(1, 3, Worlds.RULES);
        while (!world.gameOver() && world.seconds() < 60) {
            Controls controls = player.decide(world);
            assertEquals(Controls.of(Turn.RIGHT, false, true), controls);
            world.step(controls);
        }
        assertTrue(world.score() > 0);
    }
}
