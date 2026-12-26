package lu.unreal.asteroids.world;

/**
 * What a player does during one step.
 *
 * @param turn where to steer
 * @param thrust whether the engine is on
 * @param fire whether the trigger is held
 */
public record Controls(Turn turn, boolean thrust, boolean fire) {
    private static final Controls[] ALL = new Controls[12];

    static {
        for (Turn turn : Turn.values()) {
            for (int flags = 0; flags < 4; flags++) {
                ALL[turn.ordinal() * 4 + flags] = new Controls(turn, (flags & 2) != 0, (flags & 1) != 0);
            }
        }
    }

    /** Does nothing. */
    public static final Controls IDLE = of(Turn.NONE, false, false);

    /** Returns a shared instance, so that deciding creates no objects. */
    public static Controls of(Turn turn, boolean thrust, boolean fire) {
        return ALL[turn.ordinal() * 4 + (thrust ? 2 : 0) + (fire ? 1 : 0)];
    }
}
