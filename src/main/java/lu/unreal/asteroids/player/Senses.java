package lu.unreal.asteroids.player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.Field;
import lu.unreal.asteroids.world.Pickup;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.World;

/**
 * Turns a world into the inputs of a network: only what a person could see, as seen from the ship. All inputs are
 * between -1 and 1. Nearness is 1 at the ship and falls towards 0 with the distance. The shield input is 1 while the
 * ship holds the shield of a pickup, otherwise the share that is left of the time of a new ship's shield. Not
 * thread-safe.
 */
public final class Senses {
    /** The number of inputs. */
    public static final int INPUTS = 28;
    /** The number of outputs a network needs. */
    public static final int OUTPUTS = 3;
    public static final List<String> INPUT_LABELS = inputLabels();
    public static final List<String> OUTPUT_LABELS = List.of("turn", "thrust", "fire");

    private static final int SECTORS = 8;
    private static final double SECTOR_ANGLE = 2 * Math.PI / SECTORS;

    // The position of the first input of each group. The sectors start at 0, with two inputs each.
    private static final int NEAREST_ASTEROID = 2 * SECTORS;
    private static final int OWN_MOTION = NEAREST_ASTEROID + 5;
    private static final int SHIELD = OWN_MOTION + 2;
    private static final int WEAPON = SHIELD + 1;
    private static final int NEAREST_PICKUP = WEAPON + 1;

    private static final double HALF_NEAR_DISTANCE = 200;
    private static final double OBJECT_SPEED = 300;
    private static final double OWN_SPEED = 400;
    private static final double SHIELD_SECONDS = 3;
    private static final double LARGEST_RADIUS = 75;

    /** The distance to the nearest asteroid found so far in each sector. */
    private final double[] sectorDistances = new double[SECTORS];

    private static List<String> inputLabels() {
        List<String> labels = new ArrayList<>();
        for (String sector : List.of("ahead", "ahead right", "right", "behind right", "behind", "behind left",
                "left", "ahead left")) {
            labels.add(sector + ": near");
            labels.add(sector + ": closing");
        }
        labels.addAll(List.of("asteroid: right", "asteroid: ahead", "asteroid: near", "asteroid: sideways",
                "asteroid: size", "speed ahead", "speed right", "shield", "weapon ready",
                "pickup: right", "pickup: ahead", "pickup: near"));
        return List.copyOf(labels);
    }

    /**
     * Reads the current state of a world. Creates no objects, apart from what {@link StrictMath} needs.
     *
     * @param inputs receives the {@link #INPUTS} values, in the order of {@link #INPUT_LABELS}
     */
    public void read(World world, double[] inputs) {
        if (inputs.length != INPUTS) {
            throw new IllegalArgumentException("inputs must have length " + INPUTS + ": " + inputs.length);
        }
        Arrays.fill(inputs, 0);
        Ship ship = world.ship();
        // Forward is (-sin, cos). Right is where a right turn moves the nose: (-cos, -sin).
        double sin = StrictMath.sin(ship.angle());
        double cos = StrictMath.cos(ship.angle());
        readAsteroids(world.asteroids(), ship, sin, cos, inputs);
        inputs[OWN_MOTION] = clamp((ship.velocityY() * cos - ship.velocityX() * sin) / OWN_SPEED);
        inputs[OWN_MOTION + 1] = clamp((-ship.velocityX() * cos - ship.velocityY() * sin) / OWN_SPEED);
        inputs[SHIELD] = ship.holdsShield() ? 1 : ship.shieldShareLeft();
        inputs[WEAPON] = ship.weapon().ready() ? 1 : 0;
        readPickups(world.pickups(), ship, sin, cos, inputs);
    }

    private void readAsteroids(List<Asteroid> asteroids, Ship ship, double sin, double cos, double[] inputs) {
        Arrays.fill(sectorDistances, Double.POSITIVE_INFINITY);
        double nearest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < asteroids.size(); i++) { // An iterator would allocate memory.
            Asteroid asteroid = asteroids.get(i);
            double x = Field.deltaX(ship.x(), asteroid.x());
            double y = Field.deltaY(ship.y(), asteroid.y());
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
            readSectors(asteroid, toCentre, StrictMath.atan2(right, ahead), distance, closing, inputs);
            if (distance < nearest) {
                nearest = distance;
                inputs[NEAREST_ASTEROID] = right;
                inputs[NEAREST_ASTEROID + 1] = ahead;
                inputs[NEAREST_ASTEROID + 2] = near(distance);
                inputs[NEAREST_ASTEROID + 3] = sideways;
                inputs[NEAREST_ASTEROID + 4] = asteroid.size().radius() / LARGEST_RADIUS;
            }
        }
    }

    /** Enters an asteroid in every sector that its circle covers, as seen from the ship. */
    private void readSectors(Asteroid asteroid, double toCentre, double bearing, double distance, double closing,
                             double[] inputs) {
        int first = 0;
        int last = SECTORS - 1;
        if (distance > 0) {
            double halfWidth = StrictMath.asin(asteroid.outerRadius() / toCentre);
            // Sector 0 reaches half a sector to both sides of the nose.
            first = (int) Math.floor((bearing - halfWidth) / SECTOR_ANGLE + 0.5);
            last = (int) Math.floor((bearing + halfWidth) / SECTOR_ANGLE + 0.5);
        }
        for (int i = first; i <= last; i++) {
            int sector = Math.floorMod(i, SECTORS);
            if (distance < sectorDistances[sector]) {
                sectorDistances[sector] = distance;
                inputs[2 * sector] = near(distance);
                inputs[2 * sector + 1] = closing;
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

    private static double near(double distance) {
        return HALF_NEAR_DISTANCE / (HALF_NEAR_DISTANCE + Math.max(0, distance));
    }

    private static double clamp(double value) {
        return Math.max(-1, Math.min(1, value));
    }
}
