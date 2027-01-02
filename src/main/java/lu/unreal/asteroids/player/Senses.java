package lu.unreal.asteroids.player;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.Field;
import lu.unreal.asteroids.world.Pickup;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.World;

/**
 * Turns a world into the inputs of a network, those of its {@link InputSet}: only what a person could see, as seen from
 * the ship. All inputs are between -1 and 1. Nearness is 1 at the ship and falls towards 0 with the distance. The
 * shield input is 1 while the ship holds the shield of a pickup, otherwise the share that is left of the time of a new
 * ship's shield. Not thread-safe.
 */
public final class Senses {
    /** The number of outputs a network needs. */
    public static final int OUTPUTS = 3;
    public static final List<String> OUTPUT_LABELS = List.of("turn", "thrust", "fire");

    private static final int SECTORS = 8;
    private static final double SECTOR_ANGLE = 2 * Math.PI / SECTORS;
    /** The direction in which each sector ends, clockwise. */
    private static final double[] SECTOR_END_RIGHT = new double[SECTORS];
    private static final double[] SECTOR_END_AHEAD = new double[SECTORS];
    private static final double HALF_SECTOR_TANGENT = Math.sqrt(2) - 1;
    /** Far above the rounding errors of sines, and far below any difference that matters. */
    private static final double TOO_CLOSE_TO_CALL = 1e-9;

    static {
        for (int i = 0; i < SECTORS; i++) {
            SECTOR_END_RIGHT[i] = StrictMath.sin((i + 0.5) * SECTOR_ANGLE);
            SECTOR_END_AHEAD[i] = StrictMath.cos((i + 0.5) * SECTOR_ANGLE);
        }
    }

    // The position of the first input of each group. The sectors start at 0, with two inputs each.
    private static final int NEAREST_ASTEROID = 2 * SECTORS;
    private static final int OWN_MOTION = NEAREST_ASTEROID + 5;
    private static final int SHIELD = OWN_MOTION + 2;
    private static final int WEAPON = SHIELD + 1;
    private static final int NEAREST_PICKUP = WEAPON + 1;
    // After the basic inputs, each set has its own.
    private static final int DANGER = NEAREST_PICKUP + 3;
    /** Toughness or health: one input for each sector, and one for the nearest asteroid. */
    private static final int STRENGTH = NEAREST_PICKUP + 3;

    private static final double HALF_NEAR_DISTANCE = 200;
    private static final double OBJECT_SPEED = 300;
    private static final double OWN_SPEED = 400;
    private static final double SHIELD_SECONDS = 3;
    private static final double LARGEST_RADIUS = 75;
    /**
     * With the starting balance, twice as long as a ship needs to turn aside and leave the way of a huge asteroid. Never
     * change it, because stored players depend on it.
     */
    private static final double DANGER_SECONDS = 3;

    /**
     * The toughness of an armoured asteroid that is almost broken. It is still drawn as armoured then, with a thin band.
     * Never change it, because stored players depend on it.
     */
    private static final double LEAST_TOUGHNESS = 0.2;

    /** The hit points that give a health of one half. Never change it, because stored players depend on it. */
    private static final double HALF_HEALTH_HIT_POINTS = 100;

    /** The distance to the nearest asteroid found so far in each sector. */
    private final double[] sectorDistances = new double[SECTORS];
    private final InputSet set;
    /** Whether the set has an input about the strength of each asteroid that the basic ones describe. */
    private final boolean readsStrength;

    public Senses(InputSet set) {
        this.set = Objects.requireNonNull(set, "set");
        readsStrength = set == InputSet.TOUGHNESS || set == InputSet.HEALTH;
    }

    /**
     * Reads the current state of a world. Creates no objects.
     *
     * @param inputs receives the values, in the order of {@link InputSet#labels}
     */
    public void read(World world, double[] inputs) {
        if (inputs.length != set.count()) {
            throw new IllegalArgumentException("inputs must have length " + set.count() + ": " + inputs.length);
        }
        Arrays.fill(inputs, 0);
        Ship ship = world.ship();
        // Forward is (-sin, cos). Right is where a right turn moves the nose: (-cos, -sin).
        double sin = ship.sin();
        double cos = ship.cos();
        readAsteroids(world.asteroids(), ship, sin, cos, inputs);
        inputs[OWN_MOTION] = clamp((ship.velocityY() * cos - ship.velocityX() * sin) / OWN_SPEED);
        inputs[OWN_MOTION + 1] = clamp((-ship.velocityX() * cos - ship.velocityY() * sin) / OWN_SPEED);
        inputs[SHIELD] = ship.holdsShield() ? 1 : ship.shieldShareLeft();
        inputs[WEAPON] = ship.weapon().ready() ? 1 : 0;
        readPickups(world.pickups(), ship, sin, cos, inputs);
        if (set == InputSet.DANGER) {
            readDanger(world.asteroids(), ship, sin, cos, inputs);
        }
    }

    private void readAsteroids(List<Asteroid> asteroids, Ship ship, double sin, double cos, double[] inputs) {
        Arrays.fill(sectorDistances, Double.POSITIVE_INFINITY);
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < asteroids.size(); i++) { // An iterator would allocate memory.
            Asteroid asteroid = asteroids.get(i);
            if (!asteroid.visible()) {
                continue;
            }
            double x = asteroid.wayX(ship.x());
            double y = asteroid.wayY(ship.y());
            double velocityX = asteroid.velocityX() - ship.velocityX();
            double velocityY = asteroid.velocityY() - ship.velocityY();
            double toCentre = Math.sqrt(x * x + y * y);
            double right = 0;
            double ahead = 1;
            double closing = 0;
            double sideways = 0;
            if (toCentre > 0) {
                right = clamp((-x * cos - y * sin) / toCentre);
                ahead = clamp((y * cos - x * sin) / toCentre);
                closing = clamp(-(velocityX * x + velocityY * y) / toCentre / OBJECT_SPEED);
                sideways = clamp((velocityY * x - velocityX * y) / toCentre / OBJECT_SPEED);
            }
            // Negative inside the asteroid's circle, so that the nearest one is still well defined.
            double distance = toCentre - asteroid.outerRadius();
            double strength = readsStrength ? strength(asteroid) : 0;
            readSectors(asteroid, toCentre, right, ahead, distance, closing, strength, inputs);
            if (distance < nearest) {
                nearest = distance;
                inputs[NEAREST_ASTEROID] = right;
                inputs[NEAREST_ASTEROID + 1] = ahead;
                inputs[NEAREST_ASTEROID + 2] = near(distance);
                inputs[NEAREST_ASTEROID + 3] = sideways;
                inputs[NEAREST_ASTEROID + 4] = asteroid.size().radius() / LARGEST_RADIUS;
                if (readsStrength) {
                    inputs[STRENGTH + SECTORS] = strength;
                }
            }
        }
    }

    /** Enters an asteroid in every sector that its circle covers, as seen from the ship. */
    private void readSectors(Asteroid asteroid, double toCentre, double right, double ahead, double distance,
                             double closing, double strength, double[] inputs) {
        int first = 0;
        int last = SECTORS - 1;
        if (distance > 0) {
            // Of half the angle that the circle covers.
            double sine = asteroid.outerRadius() / toCentre;
            int centre = sectorOf(right, ahead);
            int clockwise = sectorsBeyond(centre, right, ahead, sine);
            int anticlockwise = sectorsBeyond(-centre, -right, ahead, sine);
            if (clockwise >= 0 && anticlockwise >= 0) {
                first = centre - anticlockwise;
                last = centre + clockwise;
            } else {
                double bearing = StrictMath.atan2(right, ahead);
                double halfWidth = StrictMath.asin(sine);
                // Sector 0 reaches half a sector to both sides of the nose.
                first = (int) Math.floor((bearing - halfWidth) / SECTOR_ANGLE + 0.5);
                last = (int) Math.floor((bearing + halfWidth) / SECTOR_ANGLE + 0.5);
            }
        }
        for (int i = first; i <= last; i++) {
            int sector = Math.floorMod(i, SECTORS);
            if (distance < sectorDistances[sector]) {
                sectorDistances[sector] = distance;
                inputs[2 * sector] = near(distance);
                inputs[2 * sector + 1] = closing;
                if (readsStrength) {
                    inputs[STRENGTH + sector] = strength;
                }
            }
        }
    }

    private double strength(Asteroid asteroid) {
        return set == InputSet.TOUGHNESS ? toughness(asteroid) : health(asteroid);
    }

    /** Grows with the hit points that are left, armoured or not: 0 without any, and towards 1 with very many. */
    private static double health(Asteroid asteroid) {
        double hitPoints = asteroid.hitPoints();
        return hitPoints / (hitPoints + HALF_HEALTH_HIT_POINTS);
    }

    /**
     * Returns 0 for a normal asteroid. For an armoured one it falls evenly from 1 to {@link #LEAST_TOUGHNESS} with the
     * hit points that are left, which a person sees as the width of its armour.
     */
    private static double toughness(Asteroid asteroid) {
        return asteroid.armoured() ? LEAST_TOUGHNESS + (1 - LEAST_TOUGHNESS) * asteroid.hitPointShare() : 0;
    }

    /** Returns the sector of a direction, from -4 to 4: clockwise from the nose, negative to the left. */
    private static int sectorOf(double right, double ahead) {
        if (Math.abs(right) <= HALF_SECTOR_TANGENT * Math.abs(ahead)) {
            return ahead > 0 ? 0 : 4;
        }
        int sideways = Math.abs(ahead) <= HALF_SECTOR_TANGENT * Math.abs(right) ? 2 : ahead > 0 ? 1 : 3;
        return right > 0 ? sideways : -sideways;
    }

    /**
     * Counts the sectors that a circle covers clockwise from the one its centre is in. This gives the same as
     * comparing angles, but needs no slow inverse functions.
     *
     * @param sine the sine of half the angle that the circle covers
     * @return the number of sectors, or -1 if rounding errors could decide it
     */
    private static int sectorsBeyond(int centre, double right, double ahead, double sine) {
        for (int count = 0; ; count++) {
            int sector = Math.floorMod(centre + count, SECTORS);
            // Sine and cosine of the angle from the centre to the end of the sector.
            double across = ahead * SECTOR_END_RIGHT[sector] - right * SECTOR_END_AHEAD[sector];
            double along = ahead * SECTOR_END_AHEAD[sector] + right * SECTOR_END_RIGHT[sector];
            if (Math.abs(across - sine) < TOO_CLOSE_TO_CALL) {
                return -1;
            }
            if (along < 0 || across > sine) {
                return count;
            }
        }
    }

    private static void readPickups(List<Pickup> pickups, Ship ship, double sin, double cos, double[] inputs) {
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < pickups.size(); i++) {
            Pickup pickup = pickups.get(i);
            double x = Field.deltaX(ship.x(), pickup.x());
            double y = Field.deltaY(ship.y(), pickup.y());
            double distance = Math.sqrt(x * x + y * y);
            if (distance < nearest) {
                nearest = distance;
                inputs[NEAREST_PICKUP] = distance > 0 ? clamp((-x * cos - y * sin) / distance) : 0;
                inputs[NEAREST_PICKUP + 1] = distance > 0 ? clamp((y * cos - x * sin) / distance) : 1;
                inputs[NEAREST_PICKUP + 2] = near(distance);
            }
        }
    }

    /**
     * Finds the asteroid that hits the ship soonest if both keep their course, with circles around both. "Soon" is 1
     * at the impact and falls evenly to 0 at {@link #DANGER_SECONDS} before it. The direction is multiplied by it. So
     * all three inputs are 0 without a danger, and grow from there without a jump when one comes up.
     * <p>
     * This is only an approximation if the ship slows down by itself, as the rules may say: a drifting ship falls short
     * of the place where this expects it. It stays like this, because stored players depend on it.
     */
    private static void readDanger(List<Asteroid> asteroids, Ship ship, double sin, double cos, double[] inputs) {
        double soonest = DANGER_SECONDS;
        double fromX = 0;
        double fromY = 0;
        for (int i = 0; i < asteroids.size(); i++) {
            Asteroid asteroid = asteroids.get(i);
            if (!asteroid.visible()) {
                continue;
            }
            double velocityX = asteroid.velocityX() - ship.velocityX();
            double velocityY = asteroid.velocityY() - ship.velocityY();
            double reach = asteroid.outerRadius() + Ship.HULL_RADIUS;
            // It can also come across the edges, from the side that it moves away from, but not while it is entering.
            double otherX = asteroid.enteringX() ? Double.POSITIVE_INFINITY
                    : velocityX > 0 ? -Field.WIDTH : Field.WIDTH;
            double otherY = asteroid.enteringY() ? Double.POSITIVE_INFINITY
                    : velocityY > 0 ? -Field.HEIGHT : Field.HEIGHT;
            double nearestY = asteroid.wayY(ship.y());
            for (double x = asteroid.wayX(ship.x());
                    Math.abs(x) - reach <= Math.abs(velocityX) * soonest; x += otherX) {
                for (double y = nearestY; Math.abs(y) - reach <= Math.abs(velocityY) * soonest; y += otherY) {
                    double seconds = secondsToImpact(x, y, velocityX, velocityY, reach);
                    if (seconds < soonest) {
                        soonest = seconds;
                        fromX = x;
                        fromY = y;
                    }
                }
            }
        }
        if (soonest < DANGER_SECONDS) {
            double soon = 1 - soonest / DANGER_SECONDS;
            double distance = Math.sqrt(fromX * fromX + fromY * fromY);
            inputs[DANGER] = distance > 0 ? soon * clamp((-fromX * cos - fromY * sin) / distance) : 0;
            inputs[DANGER + 1] = distance > 0 ? soon * clamp((fromY * cos - fromX * sin) / distance) : soon;
            inputs[DANGER + 2] = soon;
        }
    }

    /**
     * Returns when something comes as near as {@code reach}: 0 if it already is and still comes closer, and infinity
     * if it never does or moves away.
     */
    private static double secondsToImpact(double x, double y, double velocityX, double velocityY, double reach) {
        double approach = -(x * velocityX + y * velocityY);
        if (approach <= 0) {
            return Double.POSITIVE_INFINITY;
        }
        double outside = x * x + y * y - reach * reach;
        if (outside <= 0) {
            return 0;
        }
        double root = approach * approach - (velocityX * velocityX + velocityY * velocityY) * outside;
        return root < 0 ? Double.POSITIVE_INFINITY : outside / (approach + Math.sqrt(root));
    }

    private static double near(double distance) {
        return HALF_NEAR_DISTANCE / (HALF_NEAR_DISTANCE + Math.max(0, distance));
    }

    private static double clamp(double value) {
        return Math.max(-1, Math.min(1, value));
    }
}
