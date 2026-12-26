package lu.unreal.asteroids.world;

import java.util.List;
import lu.unreal.omnius.neat.SeededRandom;

/** Helps tests to build and compare worlds. */
final class Worlds {
    private Worlds() {
    }

    /** A world in which the asteroids are the only objects besides the ship. */
    static World with(int extraShips, Ship ship, Asteroid... asteroids) {
        return new World(1, extraShips, ship, List.of(asteroids), List.of(), List.of());
    }

    static World withShot(Shot shot, Asteroid... asteroids) {
        return new World(1, 0, new Ship(640, 450), List.of(asteroids), List.of(shot), List.of());
    }

    static World withPickup(Ship ship, Pickup pickup, Asteroid... asteroids) {
        return new World(1, 0, ship, List.of(asteroids), List.of(), List.of(pickup));
    }

    static Ship unshieldedShip(double x, double y) {
        Ship ship = new Ship(x, y);
        while (ship.shielded()) {
            ship.step(Controls.IDLE);
        }
        return ship;
    }

    /** An asteroid that neither moves nor spins. */
    static Asteroid resting(AsteroidSize size, double x, double y) {
        return new Asteroid(size, x, y, 0, 0, 0, new SeededRandom(1));
    }

    static Shot shot(double x, double y, double velocityX, double velocityY) {
        return new Shot(x, y, velocityX, velocityY, WeaponType.BASIC.damage(), WeaponType.BASIC.shotSeconds());
    }

    static void step(World world, Controls controls, int times) {
        for (int i = 0; i < times; i++) {
            world.step(controls);
        }
    }

    /** Everything about a world that can differ, exactly. */
    static String describe(World world) {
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
    static String describe(List<Asteroid> asteroids) {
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
