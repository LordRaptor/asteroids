package lu.unreal.asteroids.training;

/**
 * How a training or test game ended.
 *
 * @param seconds the game time played
 * @param mastered whether the player was good enough for the level at which the game started, see
 *        {@link TrainingGame#mastered}. A game that is not over yet can still change it.
 */
public record GameResult(int score, double seconds, long shotsFired, long shotsHit, boolean mastered) {
    /**
     * What evolution aims for: the points, plus one for every second survived. {@link HitRateReward} can make the
     * hit rate count too, in all games of a player together.
     */
    public double fitness() {
        return score + seconds;
    }
}
