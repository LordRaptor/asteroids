package lu.unreal.asteroids.ppo;

/**
 * What a decision costs the policy in training, in points. This is the only place that says what a decision is worth to
 * the policy. Points that anybody sees, in logs, test games, evaluations and replays, stay those of the game.
 *
 * @param shipLost for losing the ship, but not for a game that is cut off by the time limit or a save
 * @param turnChange for each direct change between turning left and right
 */
public record Penalties(int shipLost, int turnChange) {
    /**
     * Omnius divides rewards by the deviation of the discounted points, and cuts them off at 10 deviations. That was
     * 11,700 points at the end of a long training, so a larger penalty would not count more.
     */
    public static final int LARGEST_FOR_SHIP = 10_000;
    public static final int LARGEST_FOR_TURN = 1_000;

    public static final Penalties NONE = new Penalties(0, 0);

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public Penalties {
        check("losing the ship", shipLost, LARGEST_FOR_SHIP);
        check("changing between left and right", turnChange, LARGEST_FOR_TURN);
    }

    private static void check(String what, int points, int largest) {
        if (points < 0 || points > largest) {
            throw new IllegalArgumentException("The penalty for " + what + " must be from 0 to " + largest + ": "
                    + points);
        }
    }

    /**
     * What a decision is worth.
     *
     * @param points the points that it brought in the game
     * @param lost whether the ship was lost
     * @param turnChanged whether the ship turned the other way in the decision before
     */
    double reward(int points, boolean lost, boolean turnChanged) {
        return points - (lost ? shipLost : 0) - (turnChanged ? turnChange : 0);
    }
}
