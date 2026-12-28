package lu.unreal.asteroids.training;

import java.util.List;

/**
 * How much the hit rate counts in the fitness of a player, so that aiming can be worth more than its points. This is
 * only for training: points, test games and evaluations never use it. The formula was chosen in
 * {@code docs/benchmarks/hit-rate-reward.md}.
 *
 * <p>The fitness is the average points of a player's games, multiplied by its hit rate to the {@link #power}, plus the
 * average seconds survived. In survival games, the points include those for time. The seconds are not multiplied, so
 * that players without any hit still differ. The hit rate is that of all its games together, because a single game can
 * have few shots and much luck.
 *
 * <p>The hit rate is the share of single shots that hit an asteroid. Every shot of a volley counts on its own, and
 * disappears when it hits, so no weapon can have more hits than shots. Shots that are still flying at the end of a
 * level or game count as misses.
 *
 * @param power 0 to leave the hit rate out, 1 to multiply by it, 2 by its square, up to {@link #LARGEST_POWER}
 * @param extraMisses how many misses are added in each game, from 1 to 1000, so that a few lucky shots are no high hit
 *        rate
 */
public record HitRateReward(double power, int extraMisses) {
    public static final double LARGEST_POWER = 3;

    /** The hit rate does not count. */
    public static final HitRateReward OFF = ofPower(0);

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public HitRateReward {
        if (!(power >= 0 && power <= LARGEST_POWER)) {
            throw new IllegalArgumentException("Must be from 0 to " + LARGEST_POWER + ": " + power);
        }
        if (extraMisses < 1 || extraMisses > 1_000) {
            throw new IllegalArgumentException("The extra misses must be from 1 to 1000: " + extraMisses);
        }
        power += 0.0; // Turns -0.0 into 0.0, which would otherwise not be equal.
    }

    /** What new runs use with this power. */
    public static HitRateReward ofPower(double power) {
        return new HitRateReward(power, 10);
    }

    /** Whether the hit rate counts, so that fitness can't be compared with points. */
    public boolean isOn() {
        return power > 0;
    }

    /** The fitness of a player from all its training games. */
    double fitness(List<GameResult> games) {
        // Always adds in the order of the games, because another order could be rounded differently.
        if (!isOn()) {
            double sum = 0;
            for (GameResult game : games) {
                sum += game.fitness();
            }
            return sum / games.size();
        }
        double points = 0;
        double seconds = 0;
        long fired = 0;
        long hit = 0;
        for (GameResult game : games) {
            points += game.score();
            seconds += game.seconds();
            fired += game.shotsFired();
            hit += game.shotsHit();
        }
        double hitRate = hit / (double) (fired + (long) extraMisses * games.size());
        return (points * StrictMath.pow(hitRate, power) + seconds) / games.size();
    }
}
