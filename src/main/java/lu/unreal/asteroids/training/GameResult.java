package lu.unreal.asteroids.training;

/**
 * How a training or test game ended.
 *
 * @param seconds the game time played
 */
public record GameResult(int score, double seconds, long shotsFired, long shotsHit) {
    /** What evolution aims for: the points, plus one for every second survived. */
    public double fitness() {
        return score + seconds;
    }
}
