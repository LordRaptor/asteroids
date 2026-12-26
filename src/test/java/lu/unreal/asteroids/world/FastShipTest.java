package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A ship at full speed moves 13 units per step, enough to pass a small asteroid between two steps. */
class FastShipTest {
    private static final double STEP = 800 * World.STEP_SECONDS;

    @Test
    void cannotSkipASmallAsteroid() {
        for (int part = 0; part < 20; part++) {
            assertTrue(isLost(fastShip(640, 450), 60 + STEP * part / 20, 12, 0), "part " + part);
        }
    }

    @Test
    void cannotSkipAnAsteroidThatComesTowardsIt() {
        for (int part = 0; part < 20; part++) {
            assertTrue(isLost(fastShip(640, 450), 60 + 1.5 * STEP * part / 20, 12, 400), "part " + part);
        }
    }

    @Test
    void cannotSkipAnAsteroidAcrossTheEdge() {
        for (int part = 0; part < 20; part++) {
            assertTrue(isLost(fastShip(640, 840), 60 + STEP * part / 20, 12, 0), "part " + part);
        }
    }

    @Test
    void passesBesideAnAsteroid() {
        for (int part = 0; part < 20; part++) {
            assertFalse(isLost(fastShip(640, 450), 60 + STEP * part / 20, 19, 0), "part " + part);
        }
    }

    @Test
    void shieldStillCoversItsWholeLastStep() {
        int crossings = 0;
        for (int part = 0; part < 20; part++) {
            double ahead = STEP * part / 20;
            Ship ship = fastShip(640, 450);
            if (touchesAfter(ship, ahead, 0) || touchesAfter(ship, ahead, 1)) {
                continue; // This one would be noticed without looking at the path.
            }
            crossings++;
            Ship shielded = fastShip(640, 450);
            shielded.raiseShield();
            // One step of the shield is left.
            Worlds.fly(shielded, Controls.IDLE, 179);
            assertTrue(shielded.shielded());
            assertFalse(isLost(shielded, ahead, 12, 0), "part " + part);
            assertTrue(isLost(fastShip(640, 450), ahead, 12, 0), "part " + part);
        }
        assertTrue(crossings > 0);
    }

    private static boolean touchesAfter(Ship ship, double ahead, int steps) {
        Asteroid asteroid = asteroid(ship, ahead - steps * STEP, 12, 0);
        double[] hullX = new double[4];
        double[] hullY = new double[4];
        for (int i = 0; i < 4; i++) {
            Vector corner = new Vector(Ship.HULL_X[i], Ship.HULL_Y[i]).rotated(ship.angle());
            hullX[i] = corner.x() + Field.deltaX(asteroid.x(), ship.x());
            hullY[i] = corner.y() + Field.deltaY(asteroid.y(), ship.y());
        }
        return Polygons.touch(hullX, hullY, asteroid.outlineX(), asteroid.outlineY());
    }

    private static boolean isLost(Ship ship, double ahead, double towardsNose, double speed) {
        World world = Worlds.with(0, ship, asteroid(ship, ahead, towardsNose, speed));
        Worlds.step(world, Controls.IDLE, 10);
        return world.gameOver();
    }

    /** A tiny asteroid in the ship's way, shifted towards the side to which the nose points. */
    private static Asteroid asteroid(Ship ship, double ahead, double towardsNose, double speed) {
        Vector course = new Vector(ship.velocityX(), ship.velocityY()).times(1.0 / 800);
        Vector nose = new Vector(0, 1).rotated(ship.angle());
        Vector place = new Vector(ship.x(), ship.y()).plus(course.times(ahead)).plus(nose.times(towardsNose));
        return Worlds.moving(AsteroidSize.TINY, place.x(), place.y(), -course.x() * speed, -course.y() * speed);
    }

    /** An unshielded ship at the given place that flies down at full speed and points sideways. */
    private static Ship fastShip(double x, double y) {
        Ship trial = fly(new Ship(RULES, x, y));
        Ship ship = fly(new Ship(RULES, x - Field.deltaX(x, trial.x()), y - Field.deltaY(y, trial.y())));
        assertEquals(x, ship.x(), 1e-6);
        assertEquals(y, ship.y(), 1e-6);
        assertEquals(800, ship.velocityY(), 1e-6);
        assertFalse(ship.shielded());
        return ship;
    }

    private static Ship fly(Ship ship) {
        Worlds.fly(ship, Controls.of(Turn.NONE, true, false), 160);
        // A quarter turn to the left, within a degree or two.
        Worlds.fly(ship, Controls.of(Turn.LEFT, false, false), 24);
        return ship;
    }
}
