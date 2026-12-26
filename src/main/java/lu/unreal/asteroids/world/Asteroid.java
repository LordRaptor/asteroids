package lu.unreal.asteroids.world;

import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;

/** An asteroid with a random outline. */
public final class Asteroid {
    private static final int MIN_CORNERS = 6;
    private static final int MAX_CORNERS = 16;
    private static final double SPLIT_DISTANCE = 10;
    private static final double SPLIT_SPEED = 65;

    private final Rules rules;
    private final AsteroidSize size;
    private final double velocityX;
    private final double velocityY;
    private final double spin;
    private final double outerRadius;
    /** The corners at angle 0, relative to the centre. */
    private final double[] shapeX;
    private final double[] shapeY;
    /** The corners at the current angle, valid only if {@link #outlineValid}. */
    private final double[] outlineX;
    private final double[] outlineY;
    private boolean outlineValid;
    private double x;
    private double y;
    private double angle;
    private int hp;

    /** Creates an asteroid whose outline is drawn from the given random numbers. */
    Asteroid(Rules rules, AsteroidSize size, double x, double y, double velocityX, double velocityY,
             double spin, SeededRandom random) {
        this.rules = rules;
        this.size = size;
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.spin = spin;
        this.hp = rules.asteroid(size).hp();
        moveTo(x, y);

        int corners = MIN_CORNERS + random.nextInt(MAX_CORNERS - MIN_CORNERS + 1);
        shapeX = new double[corners];
        shapeY = new double[corners];
        outlineX = new double[corners];
        outlineY = new double[corners];
        double farthest = 0;
        for (int i = 0; i < corners; i++) {
            double radius = size.radius() * (1 + random.nextDouble() / 2);
            double cornerAngle = Field.FULL_TURN * i / corners;
            shapeX[i] = radius * StrictMath.cos(cornerAngle);
            shapeY[i] = radius * StrictMath.sin(cornerAngle);
            farthest = Math.max(farthest, radius);
        }
        outerRadius = farthest;
    }

    void moveTo(double newX, double newY) {
        x = Field.wrapX(newX);
        y = Field.wrapY(newY);
    }

    void step() {
        moveTo(x + velocityX * World.STEP_SECONDS, y + velocityY * World.STEP_SECONDS);
        angle = Field.wrapAngle(angle + spin * World.STEP_SECONDS);
        outlineValid = false;
    }

    /** Takes damage and returns whether that destroyed the asteroid. */
    boolean damage(int amount) {
        hp -= amount;
        return hp <= 0;
    }

    /** Adds the parts this asteroid breaks into: two of the next size, or none if it was the smallest. */
    void split(SeededRandom random, List<Asteroid> into) {
        if (size.smaller() == null) {
            return;
        }
        Vector direction = new Vector(1, 0).rotated(random.nextDouble() * Math.PI);
        into.add(part(direction, random));
        into.add(part(direction.times(-1), random));
    }

    private Asteroid part(Vector direction, SeededRandom random) {
        double push = random.nextDouble() * SPLIT_SPEED;
        double partSpin = between(random, -1, 1);
        return new Asteroid(rules, size.smaller(), x + direction.x() * SPLIT_DISTANCE,
                y + direction.y() * SPLIT_DISTANCE, velocityX + direction.x() * push,
                velocityY + direction.y() * push, partSpin, random);
    }

    /** Draws a number between two limits. */
    static double between(SeededRandom random, double low, double high) {
        return low + random.nextDouble() * (high - low);
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double velocityX() {
        return velocityX;
    }

    public double velocityY() {
        return velocityY;
    }

    public double angle() {
        return angle;
    }

    /** The distance of the farthest corner from the centre. */
    public double outerRadius() {
        return outerRadius;
    }

    public AsteroidSize size() {
        return size;
    }

    /** The score for destroying it. */
    int points() {
        return rules.asteroid(size).points();
    }

    public int corners() {
        return shapeX.length;
    }

    /** The current position of a corner, relative to the centre. */
    public double cornerX(int i) {
        return outlineX()[i];
    }

    /** The current position of a corner, relative to the centre. */
    public double cornerY(int i) {
        return outlineY()[i];
    }

    /** The current corners relative to the centre. The array is reused and must not be changed. */
    double[] outlineX() {
        updateOutline();
        return outlineX;
    }

    /** The current corners relative to the centre. The array is reused and must not be changed. */
    double[] outlineY() {
        updateOutline();
        return outlineY;
    }

    private void updateOutline() {
        if (outlineValid) {
            return;
        }
        double sin = StrictMath.sin(angle);
        double cos = StrictMath.cos(angle);
        for (int i = 0; i < shapeX.length; i++) {
            outlineX[i] = shapeX[i] * cos - shapeY[i] * sin;
            outlineY[i] = shapeX[i] * sin + shapeY[i] * cos;
        }
        outlineValid = true;
    }
}
