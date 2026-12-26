package lu.unreal.asteroids.world;

import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;

/** Helps tests to build and compare worlds, also from other packages. */
public final class Worlds {
    private Worlds() {
    }

    /** A world in which the asteroids are the only objects besides the ship. */
    public static World with(int extraShips, Ship ship, Asteroid... asteroids) {
        return new World(1, extraShips, ship, List.of(asteroids), List.of(), List.of());
    }

    public static World withShot(Shot shot, Asteroid... asteroids) {
        return new World(1, 0, new Ship(640, 450), List.of(asteroids), List.of(shot), List.of());
    }

    public static World withPickup(Ship ship, Pickup pickup, Asteroid... asteroids) {
        return new World(1, 0, ship, List.of(asteroids), List.of(), List.of(pickup));
    }

    /** A game that starts with the asteroids of a later level, although it counts as level 1. */
    public static World crowded(long seed, int level, int extraShips) {
        return new World(seed, extraShips, new Ship(Level.START_X, Level.START_Y), Level.create(seed, level),
                List.of(), List.of());
    }

    /** Raises the ship's shield, or restarts its time. */
    public static void raiseShield(World world) {
        world.ship().raiseShield();
    }

    public static Ship unshieldedShip(double x, double y) {
        Ship ship = new Ship(x, y);
        while (ship.shielded()) {
            ship.step(Controls.IDLE);
        }
        return ship;
    }

    /** A ship at rest, with its shield up. */
    public static Ship ship(double x, double y) {
        return new Ship(x, y);
    }

    /** Lets a ship fly alone, without a world. */
    public static void fly(Ship ship, Controls controls, int steps) {
        for (int i = 0; i < steps; i++) {
            ship.step(controls);
        }
    }

    /** An asteroid that moves without spinning. The same size always gives the same outline. */
    public static Asteroid moving(AsteroidSize size, double x, double y, double velocityX, double velocityY) {
        return new Asteroid(size, x, y, velocityX, velocityY, 0, new SeededRandom(1));
    }

    /** A pickup that neither moves nor spins. */
    public static Pickup pickup(PickupType type, double x, double y) {
        return new Pickup(type, x, y, 0, 0, 0);
    }

    /** An asteroid that neither moves nor spins. */
    public static Asteroid resting(AsteroidSize size, double x, double y) {
        return moving(size, x, y, 0, 0);
    }

    public static Shot shot(double x, double y, double velocityX, double velocityY) {
        return new Shot(x, y, velocityX, velocityY, WeaponType.BASIC.damage(), WeaponType.BASIC.shotSeconds());
    }

    public static void step(World world, Controls controls, int times) {
        for (int i = 0; i < times; i++) {
            world.step(controls);
        }
    }

    /** Everything about a world that can differ, exactly. */
    public static String describe(World world) {
        Ship ship = world.ship();
        StringBuilder text = new StringBuilder()
                .append(world.steps()).append(' ').append(world.level()).append(' ').append(world.score())
                .append(' ').append(world.extraShips()).append(' ').append(world.gameOver())
                .append(' ').append(world.shotsFired()).append(' ').append(world.shotsHit())
                .append(' ').append(world.lastHitStep())
                .append('\n').append(ship.x()).append(' ').append(ship.y())
                .append(' ').append(ship.velocityX()).append(' ').append(ship.velocityY())
                .append(' ').append(ship.angle()).append(' ').append(ship.shieldSecondsLeft())
                .append(' ').append(ship.weapon().type()).append(' ').append(ship.weapon().ammo()).append('\n');
        for (Shot shot : world.shots()) {
            text.append(shot.x()).append(' ').append(shot.y())
                    .append(' ').append(shot.velocityX()).append(' ').append(shot.velocityY()).append('\n');
        }
        for (Pickup pickup : world.pickups()) {
            text.append(pickup.type()).append(' ').append(pickup.x()).append(' ').append(pickup.y())
                    .append(' ').append(pickup.angle()).append('\n');
        }
        return text.append(describe(world.asteroids())).toString();
    }

    /** Everything about the asteroids that can differ, exactly. */
    public static String describe(List<Asteroid> asteroids) {
        StringBuilder text = new StringBuilder();
        for (Asteroid asteroid : asteroids) {
            text.append(asteroid.size())
                    .append(' ').append(asteroid.x()).append(' ').append(asteroid.y())
                    .append(' ').append(asteroid.velocityX()).append(' ').append(asteroid.velocityY())
                    .append(' ').append(asteroid.angle());
            for (int i = 0; i < asteroid.corners(); i++) {
                text.append(' ').append(asteroid.cornerX(i)).append(',').append(asteroid.cornerY(i));
            }
            text.append('\n');
        }
        return text.toString();
    }
}
