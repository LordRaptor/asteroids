package lu.unreal.asteroids.world;

/**
 * The points for a pickup that the ship took.
 *
 * @param x where the pickup was
 * @param y where the pickup was
 * @param step the value of {@link World#steps()} after the step in which it was taken
 */
public record PickupPoints(PickupType type, double x, double y, int points, long step) {
}
