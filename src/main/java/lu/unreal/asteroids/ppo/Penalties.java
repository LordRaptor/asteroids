package lu.unreal.asteroids.ppo;

import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.World;

/**
 * What a decision costs the policy in training, in points. This is the only place that says what a decision is worth to
 * the policy. Points that anybody sees, in logs, test games, evaluations and replays, stay those of the game.
 *
 * @param shipLost for losing the ship, but not for a game that is cut off by the time limit or a save
 * @param turnChange for each direct change between turning left and right
 * @param closeness for each second in which the ship touches an asteroid. It falls evenly to 0 at the distance below.
 * @param closenessDistance the free space between ship and asteroid from which on it costs nothing, in units of the
 *        playfield. Always 0 if closeness costs nothing.
 * @param afterRound how many rounds are trained without them first. Until then, a training is the same as one that has
 *        none. Always 0 if there are no penalties.
 */
public record Penalties(int shipLost, int turnChange, int closeness, int closenessDistance, int afterRound) {
    /**
     * Omnius divides rewards by the deviation of the discounted points, and cuts them off at 10 deviations. That was
     * 11,700 points at the end of a long training, so a larger penalty would not count more.
     * For players that earn less, the limit is lower: about 3,000 in a trial with penalties from the start.
     */
    public static final int LARGEST_FOR_SHIP = 10_000;
    public static final int LARGEST_FOR_TURN = 1_000;
    public static final int LARGEST_FOR_CLOSENESS = 1_000;

    public static final int USUAL_DISTANCE = 100;
    public static final int SHORTEST_DISTANCE = 10;
    /** Farther away than this, an asteroid is hardly ever the nearest one, because the playfield wraps. */
    public static final int LONGEST_DISTANCE = 400;

    /**
     * When penalties usually begin. A beginner earns so little that large ones teach it to flee and not to shoot. In the
     * long training, most of the progress came before this round.
     */
    public static final int USUAL_AFTER_ROUND = 500;
    public static final int LAST_AFTER_ROUND = 1_000_000;

    public static final Penalties NONE = new Penalties(0, 0, 0, 0, 0);

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public Penalties {
        check("losing the ship", shipLost, LARGEST_FOR_SHIP);
        check("changing between left and right", turnChange, LARGEST_FOR_TURN);
        check("being close to an asteroid", closeness, LARGEST_FOR_CLOSENESS);
        boolean noDistance = closeness == 0 && closenessDistance == 0;
        if (!noDistance && (closenessDistance < SHORTEST_DISTANCE || closenessDistance > LONGEST_DISTANCE)) {
            throw new IllegalArgumentException("The distance from which closeness costs nothing must be from "
                    + SHORTEST_DISTANCE + " to " + LONGEST_DISTANCE + ": " + closenessDistance);
        }
        if (closeness == 0) {
            closenessDistance = 0; // It means nothing then, so it must not make settings differ.
        }
        if (afterRound < 0 || afterRound > LAST_AFTER_ROUND) {
            throw new IllegalArgumentException("The rounds before penalties count must be from 0 to " + LAST_AFTER_ROUND
                    + ": " + afterRound);
        }
        if (shipLost == 0 && turnChange == 0 && closeness == 0) {
            afterRound = 0; // The same.
        }
    }

    /** Penalties without one for closeness. */
    public Penalties(int shipLost, int turnChange, int afterRound) {
        this(shipLost, turnChange, 0, 0, afterRound);
    }

    private static void check(String what, int points, int largest) {
        if (points < 0 || points > largest) {
            throw new IllegalArgumentException("The penalty for " + what + " must be from 0 to " + largest + ": "
                    + points);
        }
    }

    /**
     * The penalties that count in the next round.
     *
     * @param round the number of finished rounds
     */
    Penalties next(int round) {
        return round >= afterRound ? this : NONE;
    }

    /**
     * What a decision is worth.
     *
     * @param points the points that it brought in the game
     * @param world the game after the decision
     * @param steps for how many steps of the game it lasted. A game can end within a decision.
     * @param turnChanged whether the ship turned the other way in the decision before
     */
    double reward(int points, World world, int steps, boolean turnChanged) {
        return points - (world.gameOver() ? shipLost : 0) - (turnChanged ? turnChange : 0)
                - (closeness == 0 ? 0 : closenessPerSecond(world) * steps * World.STEP_SECONDS);
    }

    /** What the place of the ship costs in a second. Nothing while it has a shield, because ramming is fine then. */
    double closenessPerSecond(World world) {
        Ship ship = world.ship();
        if (closeness == 0 || ship.shielded() || ship.holdsShield()) {
            return 0;
        }
        return closeness * Math.max(0, 1 - freeSpace(world) / closenessDistance);
    }

    /**
     * The space between the ship and the nearest asteroid, both taken as circles around all their corners, or infinity
     * without asteroids. Not below 0. What is still outside the playfield does not count.
     */
    static double freeSpace(World world) {
        Ship ship = world.ship();
        double least = Double.POSITIVE_INFINITY;
        for (Asteroid asteroid : world.asteroids()) {
            if (asteroid.visible()) {
                double x = asteroid.wayX(ship.x());
                double y = asteroid.wayY(ship.y());
                least = Math.min(least, Math.sqrt(x * x + y * y) - asteroid.outerRadius());
            }
        }
        return Math.max(0, least - Ship.HULL_RADIUS);
    }
}
