package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ShipTest {
    private static final Controls THRUST = Controls.of(Turn.NONE, true, false);
    private static final Controls LEFT = Controls.of(Turn.LEFT, false, false);
    private static final Controls RIGHT = Controls.of(Turn.RIGHT, false, false);

    private final Ship ship = new Ship(RULES, 640, 450);

    @Test
    void startsAtRestWithShieldAndBasicWeapon() {
        step(60, Controls.IDLE);
        assertEquals(640, ship.x());
        assertEquals(450, ship.y());
        assertEquals(0, ship.angle());
        assertTrue(ship.shielded());
        assertEquals(WeaponType.BASIC, ship.weapon().type());
    }

    @Test
    void speedIsLimited() {
        step(600, THRUST);
        assertEquals(800, new Vector(ship.velocityX(), ship.velocityY()).length(), 1e-6);
    }

    @Test
    void forwardIsDownAtAngleZero() {
        step(1, THRUST);
        assertEquals(400.0 / 60, ship.velocityY(), 1e-9);
        assertEquals(0, ship.velocityX(), 0);
        assertTrue(ship.y() > 450);
    }

    @Test
    void forwardFollowsTheAngle() {
        step(20, RIGHT);
        step(1, THRUST);
        assertEquals(-StrictMath.sin(ship.angle()) * 400 / 60, ship.velocityX(), 1e-9);
        assertEquals(StrictMath.cos(ship.angle()) * 400 / 60, ship.velocityY(), 1e-9);
    }

    @Test
    void rightTurnIncreasesAngle() {
        step(1, RIGHT);
        assertEquals(4.0 / 60, ship.angle(), 1e-12);
    }

    @Test
    void leftTurnFromZeroStaysInRange() {
        step(1, LEFT);
        assertEquals(2 * Math.PI - 4.0 / 60, ship.angle(), 1e-12);
    }

    @Test
    void crossesTheEdge() {
        Ship nearEdge = new Ship(RULES, 640, 899.99);
        nearEdge.step(THRUST);
        assertTrue(nearEdge.y() < 1);
    }

    @Test
    void shieldLastsThreeSeconds() {
        assertEquals(3, ship.shieldSecondsLeft());
        step(179, Controls.IDLE);
        assertTrue(ship.shielded());
        step(2, Controls.IDLE);
        assertFalse(ship.shielded());
        assertEquals(0, ship.shieldSecondsLeft());
    }

    @Test
    void raisingAgainRestartsIt() {
        step(120, Controls.IDLE);
        ship.raiseShield();
        step(170, Controls.IDLE);
        assertTrue(ship.shielded());
        step(11, Controls.IDLE);
        assertFalse(ship.shielded());
    }

    private void step(int times, Controls controls) {
        for (int i = 0; i < times; i++) {
            ship.step(controls);
        }
    }
}
