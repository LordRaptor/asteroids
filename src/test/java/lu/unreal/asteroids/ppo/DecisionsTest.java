package lu.unreal.asteroids.ppo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import org.junit.jupiter.api.Test;

class DecisionsTest {
    @Test
    void everyOptionMeansWhatSavedPoliciesExpect() {
        assertEquals(List.of(3, 2, 2), Decisions.SPACE.options());
        assertEquals(Controls.of(Turn.LEFT, false, false), Decisions.controls(0, 0, 0));
        assertEquals(Controls.of(Turn.NONE, false, false), Decisions.controls(1, 0, 0));
        assertEquals(Controls.of(Turn.RIGHT, false, false), Decisions.controls(2, 0, 0));
        assertEquals(Controls.of(Turn.NONE, true, false), Decisions.controls(1, 1, 0));
        assertEquals(Controls.of(Turn.NONE, false, true), Decisions.controls(1, 0, 1));
    }

    @Test
    void allControlsCanBeChosen() {
        Set<Controls> all = new HashSet<>();
        for (int turn = 0; turn < 3; turn++) {
            for (int thrust = 0; thrust < 2; thrust++) {
                for (int fire = 0; fire < 2; fire++) {
                    all.add(Decisions.controls(turn, thrust, fire));
                }
            }
        }
        assertEquals(12, all.size());
    }
}
