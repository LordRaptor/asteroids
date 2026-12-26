package lu.unreal.asteroids.world;

/** The playfield. Whatever leaves it on one side comes back on the opposite side. */
public final class Field {
    public static final double WIDTH = 1280;
    public static final double HEIGHT = 900;

    static final double FULL_TURN = 2 * Math.PI;

    private Field() {
    }

    /** Returns the matching position in [0, {@link #WIDTH}). */
    static double wrapX(double x) {
        return wrap(x, WIDTH);
    }

    /** Returns the matching position in [0, {@link #HEIGHT}). */
    static double wrapY(double y) {
        return wrap(y, HEIGHT);
    }

    /** Returns the same angle in [0, 2 pi). */
    static double wrapAngle(double angle) {
        return wrap(angle, FULL_TURN);
    }

    /**
     * Returns the shortest way from one position to another, which may lead across the edge. It is negative if it
     * leads to the left. The positions must not be more than one and a half widths apart.
     */
    public static double deltaX(double from, double to) {
        return shortest(to - from, WIDTH);
    }

    /** Like {@link #deltaX}, but vertical: negative if it leads upwards. */
    public static double deltaY(double from, double to) {
        return shortest(to - from, HEIGHT);
    }

    private static double wrap(double value, double size) {
        if (value >= 0 && value < size) {
            return value;
        }
        double wrapped = value - Math.floor(value / size) * size;
        // Rounding can end exactly on the upper limit.
        return wrapped >= 0 && wrapped < size ? wrapped : 0;
    }

    private static double shortest(double delta, double size) {
        if (delta > size / 2) {
            return delta - size;
        }
        return delta < -size / 2 ? delta + size : delta;
    }
}
