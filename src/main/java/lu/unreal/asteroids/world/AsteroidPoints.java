package lu.unreal.asteroids.world;

/**
 * The points for an asteroid that was destroyed.
 *
 * @param x where the asteroid was, or the nearest place inside if it was still entering
 * @param y where the asteroid was, or the nearest place inside if it was still entering
 * @param step the value of {@link World#steps()} after the step in which it was destroyed
 */
public record AsteroidPoints(double x, double y, int points, long step) {
}
