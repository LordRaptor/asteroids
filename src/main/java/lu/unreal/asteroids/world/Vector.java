package lu.unreal.asteroids.world;

/**
 * A point or direction. Immutable.
 *
 * @param x to the right
 * @param y downwards on the screen
 */
public record Vector(double x, double y) {
    public Vector plus(Vector other) {
        return new Vector(x + other.x, y + other.y);
    }

    public Vector minus(Vector other) {
        return new Vector(x - other.x, y - other.y);
    }

    public Vector times(double factor) {
        return new Vector(x * factor, y * factor);
    }

    public double length() {
        return Math.sqrt(x * x + y * y);
    }

    /** Turns this vector around (0, 0). Positive angles turn clockwise on the screen, because y points down. */
    public Vector rotated(double angle) {
        double sin = StrictMath.sin(angle);
        double cos = StrictMath.cos(angle);
        return new Vector(x * cos - y * sin, x * sin + y * cos);
    }
}
