package lu.unreal.asteroids.world;

/** The sizes of asteroids, from large to small. */
public enum AsteroidSize {
    HUGE(75), LARGE(50), MEDIUM(25), SMALL(12.5), TINY(5);

    private static final AsteroidSize[] ALL = values();

    private final double radius;

    AsteroidSize(double radius) {
        this.radius = radius;
    }

    /** The smallest distance of a corner from the centre. Corners are up to half as far again. */
    public double radius() {
        return radius;
    }

    /** The largest possible distance of a corner from the centre. */
    double largestRadius() {
        return 1.5 * radius;
    }

    /** The size of the two parts it breaks into, or {@code null} if it leaves none. */
    public AsteroidSize smaller() {
        return this == TINY ? null : ALL[ordinal() + 1];
    }
}
