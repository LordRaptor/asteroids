package lu.unreal.asteroids.ppo;

import java.util.List;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.omnius.ppo.Action;
import lu.unreal.omnius.ppo.ActionSpace;

/** What a policy decides: where to turn, whether to thrust and whether to fire. */
public final class Decisions {
    /** Saved policies depend on the order of the choices and of their options, so it must never change. */
    static final ActionSpace SPACE = ActionSpace.choices(3, 2, 2);

    /** What {@link PolicyPilot#probability} tells about: the options, without those of doing nothing. */
    public static final List<String> LABELS = List.of("turn left", "no turn", "turn right", "thrust", "fire");

    private static final List<Turn> TURNS = List.of(Turn.LEFT, Turn.NONE, Turn.RIGHT);

    private Decisions() {
    }

    static Controls controls(Action action) {
        return controls(action.choice(0), action.choice(1), action.choice(2));
    }

    static Controls controls(int turn, int thrust, int fire) {
        return Controls.of(TURNS.get(turn), thrust == 1, fire == 1);
    }
}
