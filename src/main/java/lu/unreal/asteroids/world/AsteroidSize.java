package lu.unreal.asteroids.world;

/** The sizes of asteroids, from large to small. */
public enum AsteroidSize {
    HUGE(75, 150, 50), LARGE(50, 75, 75), MEDIUM(25, 40, 100), SMALL(12.5, 25, 125), TINY(5, 10, 150);

    private static final AsteroidSize[] ALL = values();

    private final double radius;
    private final int hp;
    private final int points;

    AsteroidSize(double radius, int hp, int points) {
        this.radius = radius;
        this.hp = hp;
        this.points = points;
    }

    /** The smallest distance of a corner from the centre. Corners are up to half as far again. */
    public double radius() {
        return radius;
    }

    /** The damage that destroys the asteroid. */
    public int hp() {
        return hp;
    }

    /** The score for destroying it. */
    public int points() {
        return points;
    }

    /** The size of the two parts it breaks into, or {@code null} if it leaves none. */
    public AsteroidSize smaller() {
        return this == TINY ? null : ALL[ordinal() + 1];
    }
}
