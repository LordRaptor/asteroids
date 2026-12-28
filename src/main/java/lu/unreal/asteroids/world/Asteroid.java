package lu.unreal.asteroids.world;

import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;

/**
 * An asteroid with a random outline.
 * <p>
 * One that enters during a game starts outside the playfield and glides in over an edge. Along each axis on which it
 * is still {@linkplain #enteringX() entering}, it always moves inwards, its position is not wrapped, and only what is
 * inside the playfield counts: nothing of it is on the opposite side. Once it is completely inside, it is like all
 * others. {@link #wayX}, {@link #wayY} and {@link #visible()} hide the difference.
 */
public final class Asteroid {
    /** The size of all armoured asteroids. */
    static final AsteroidSize ARMOURED_SIZE = AsteroidSize.LARGE;

    private static final int MIN_CORNERS = 6;
    private static final int MAX_CORNERS = 16;
    private static final double SPLIT_DISTANCE = 10;
    private static final double SPLIT_SPEED = 65;
    /** An asteroid has come in when it is this far from the edge, so that not even the painted line reaches over it. */
    private static final double EDGE_MARGIN = 1;
    /** An asteroid must come in at least this fast, as a share of the full speed. */
    private static final double SLOWEST_ENTRY = 0.3;
    /** What an entering asteroid leaves behind is at least this far from the edge, so that all of it can be seen. */
    private static final double LEFT_INSIDE = 25;

    private final Rules rules;
    private final AsteroidSize size;
    private final boolean armoured;
    private final Rules.AsteroidRules values;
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
    /** The x and the y of the corners of what is inside the playfield. Only used while entering. */
    private double[][] insideOutline;
    private boolean enteringX;
    private boolean enteringY;
    private double x;
    private double y;
    private double angle;
    private int hp;

    /** Creates an asteroid whose outline is drawn from the given random numbers. */
    Asteroid(Rules rules, AsteroidSize size, double x, double y, double velocityX, double velocityY,
             double spin, SeededRandom random) {
        this(rules, size, false, x, y, velocityX, velocityY, spin, random);
    }

    private Asteroid(Rules rules, AsteroidSize size, boolean armoured, double x, double y, double velocityX,
                     double velocityY, double spin, SeededRandom random) {
        this.rules = rules;
        this.size = size;
        this.armoured = armoured;
        values = armoured ? rules.armoured.asteroid() : rules.asteroid(size);
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.spin = spin;
        hp = values.hp();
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

    /** Creates an asteroid that takes many more hits than others. The rules must have {@link Rules#armoured}. */
    static Asteroid armoured(Rules rules, double x, double y, double velocityX, double velocityY, double spin,
                             SeededRandom random) {
        return new Asteroid(rules, ARMOURED_SIZE, true, x, y, velocityX, velocityY, spin, random);
    }

    void moveTo(double newX, double newY) {
        if (enteringX || enteringY) {
            insideOutline = null;
            enteringX &= !inside(newX, Field.WIDTH);
            enteringY &= !inside(newY, Field.HEIGHT);
        }
        x = enteringX ? newX : Field.wrapX(newX);
        y = enteringY ? newY : Field.wrapY(newY);
    }

    private boolean inside(double place, double fieldSize) {
        double reach = outerRadius + EDGE_MARGIN;
        return place >= reach && place <= fieldSize - reach;
    }

    /**
     * Moves the asteroid back along its way, to where it is just outside the playfield. It will be visible after the
     * next step, and come in over one edge.
     *
     * @param edgeX where its centre will cross the edge
     * @param edgeY where its centre will cross the edge
     * @param sideways whether that is the left or the right edge, not the top or the bottom one
     * @param fullSpeed the speed of asteroids that are not slow
     * @return whether it could be moved. If not, it would come in too slowly or not only over this edge.
     */
    boolean startOutside(double edgeX, double edgeY, boolean sideways, double fullSpeed) {
        double inwards = Math.abs(sideways ? velocityX : velocityY);
        if (inwards == 0 || inwards < SLOWEST_ENTRY * fullSpeed) {
            return false;
        }
        // From completely outside to the edge, and as long again until it is completely inside.
        double seconds = (outerRadius + EDGE_MARGIN) / inwards + World.STEP_SECONDS;
        double wayX = velocityX * seconds;
        double wayY = velocityY * seconds;
        // On its way in, it must not reach over one of the other two edges.
        if (sideways ? !inside(edgeY - wayY, Field.HEIGHT) || !inside(edgeY + wayY, Field.HEIGHT)
                : !inside(edgeX - wayX, Field.WIDTH) || !inside(edgeX + wayX, Field.WIDTH)) {
            return false;
        }
        enteringX = sideways;
        enteringY = !sideways;
        moveTo(edgeX - wayX, edgeY - wayY);
        while (!visible()) {
            step();
        }
        step(-World.STEP_SECONDS);
        return true;
    }

    void step() {
        step(World.STEP_SECONDS);
    }

    private void step(double seconds) {
        moveTo(x + velocityX * seconds, y + velocityY * seconds);
        angle = Field.wrapAngle(angle + spin * seconds);
        outlineValid = false;
    }

    /** Takes damage and returns whether that destroyed the asteroid. */
    boolean damage(int amount) {
        hp -= amount;
        return hp <= 0;
    }

    /**
     * Adds the parts this asteroid breaks into: two of the next size, or none if it was the smallest. Parts have no
     * armour. Those of an entering asteroid enter too, and are not pushed outwards.
     */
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
        double pushX = direction.x() * push;
        double pushY = direction.y() * push;
        if (enteringX) {
            pushX = Math.copySign(pushX, velocityX);
        }
        if (enteringY) {
            pushY = Math.copySign(pushY, velocityY);
        }
        Asteroid part = new Asteroid(rules, size.smaller(), 0, 0, velocityX + pushX, velocityY + pushY, partSpin,
                random);
        part.enteringX = enteringX;
        part.enteringY = enteringY;
        part.moveTo(x + direction.x() * SPLIT_DISTANCE, y + direction.y() * SPLIT_DISTANCE);
        return part;
    }

    /** Draws a number between two limits. */
    static double between(SeededRandom random, double low, double high) {
        return low + random.nextDouble() * (high - low);
    }

    /** The centre. It can be outside the playfield while {@link #enteringX()}. */
    public double x() {
        return x;
    }

    /** The centre. It can be outside the playfield while {@link #enteringY()}. */
    public double y() {
        return y;
    }

    /** Whether it is still coming in over the left or right edge, and so must not be shown on the opposite side. */
    public boolean enteringX() {
        return enteringX;
    }

    /** Whether it is still coming in over the top or bottom edge, and so must not be shown on the opposite side. */
    public boolean enteringY() {
        return enteringY;
    }

    /** Whether anything of it is inside the playfield. */
    public boolean visible() {
        return !enteringX && !enteringY || insideOutline()[0].length > 0;
    }

    /**
     * The way from a place on the playfield to the centre, as a person sees it: the shortest one, which may lead across
     * the edge, but never across the edge while it is entering. Negative if it leads to the left.
     */
    public double wayX(double from) {
        return enteringX ? x - from : Field.deltaX(from, x);
    }

    /** Like {@link #wayX}, but vertical: negative if it leads upwards. */
    public double wayY(double from) {
        return enteringY ? y - from : Field.deltaY(from, y);
    }

    /**
     * Where to put what it leaves behind when it breaks: at its centre, or while it is entering, at the nearest place
     * that is well inside the playfield. The centre can still be outside then.
     */
    double leavesX() {
        return enteringX ? Math.clamp(x, LEFT_INSIDE, Field.WIDTH - LEFT_INSIDE) : x;
    }

    /** The other coordinate of {@link #leavesX}. */
    double leavesY() {
        return enteringY ? Math.clamp(y, LEFT_INSIDE, Field.HEIGHT - LEFT_INSIDE) : y;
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

    /** Whether it is of the kind that takes many hits and flies at the ship. */
    public boolean armoured() {
        return armoured;
    }

    /** The share of its hit points that is left, from 1 down to 0. */
    public double hitPointShare() {
        return Math.max(0, (double) hp / values.hp());
    }

    /** The score for destroying it. */
    int points() {
        return values.points();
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

    /**
     * The corners of what can hit and be hit, relative to the centre: the whole outline, or only the part inside the
     * playfield while entering, which can be empty. So collisions may take the shortest way across the edges as for all
     * others, because nothing sticks out over the edge. Must not be changed.
     */
    double[] solidX() {
        return enteringX || enteringY ? insideOutline()[0] : outlineX();
    }

    /** The other coordinate of {@link #solidX}. */
    double[] solidY() {
        return enteringX || enteringY ? insideOutline()[1] : outlineY();
    }

    private double[][] insideOutline() {
        if (insideOutline == null) {
            double[][] outline = {outlineX(), outlineY()};
            if (enteringX) {
                outline = Polygons.between(outline, 0, -x, Field.WIDTH - x);
            }
            if (enteringY) {
                outline = Polygons.between(outline, 1, -y, Field.HEIGHT - y);
            }
            insideOutline = outline;
        }
        return insideOutline;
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
