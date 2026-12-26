package lu.unreal.asteroids.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class WeaponTest {
    private final Ship ship = new Ship(640, 450);
    private final List<Shot> shots = new ArrayList<>();

    @Test
    void fireRateIsExactOnAverage() {
        holdFire(600);
        assertEquals(67, shots.size(), 1);

        ship.take(WeaponType.GATLING);
        int steps = 0;
        while (ship.weapon().ammo() > 0) {
            holdFire(1);
            steps++;
        }
        assertEquals(7.5, steps / 60.0, 0.1);
    }

    @Test
    void waitingDoesNotSaveUpShots() {
        for (int i = 0; i < 600; i++) {
            ship.step(Controls.IDLE);
        }
        holdFire(8);
        assertEquals(1, shots.size());
    }

    @Test
    void readyTellsWhetherTheCooldownIsOver() {
        assertTrue(ship.weapon().ready());
        holdFire(1);
        assertFalse(ship.weapon().ready());
    }

    @Test
    void gatlingBeatsBasicInDamagePerSecond() {
        assertTrue(damagePerSecond(WeaponType.GATLING) > damagePerSecond(WeaponType.BASIC));
    }

    @Test
    void emptyWeaponFallsBackToBasic() {
        ship.take(WeaponType.SPREAD);
        assertEquals(100, ship.weapon().ammo());
        while (ship.weapon().ammo() > 0) {
            holdFire(1);
        }
        assertEquals(100, shots.size());
        assertEquals(WeaponType.SPREAD, ship.weapon().type());

        holdFire(1);
        assertEquals(100, shots.size());
        assertEquals(WeaponType.BASIC, ship.weapon().type());
        assertEquals(-1, ship.weapon().ammo());

        holdFire(1);
        assertEquals(101, shots.size());
    }

    @Test
    void shotStartsAtTheGunAndKeepsTheShipsVelocity() {
        Controls rightAndThrust = Controls.of(Turn.RIGHT, true, false);
        for (int i = 0; i < 30; i++) {
            ship.step(rightAndThrust);
        }
        ship.fire(shots);
        Shot shot = shots.getFirst();
        Vector forward = new Vector(0, 1).rotated(ship.angle());
        assertEquals(ship.x() + 11 * forward.x(), shot.x(), 1e-9);
        assertEquals(ship.y() + 11 * forward.y(), shot.y(), 1e-9);
        assertEquals(ship.velocityX() + 300 * forward.x(), shot.velocityX(), 1e-9);
        assertEquals(ship.velocityY() + 300 * forward.y(), shot.velocityY(), 1e-9);
    }

    @Test
    void volleysHaveTheirPattern() {
        ship.take(WeaponType.DOUBLE);
        ship.fire(shots);
        assertPattern(new double[] {3, -3}, new double[] {-0.05, 0.05});

        shots.clear();
        ship.take(WeaponType.SPREAD);
        ship.fire(shots);
        double quarter = Math.PI / 24;
        assertPattern(new double[] {-2, -1, 0, 1, 2}, new double[] {-2 * quarter, -quarter, 0, quarter, 2 * quarter});
    }

    @Test
    void shotsExpire() {
        assertEquals(120, stepsUntilExpired(WeaponType.BASIC));
        assertEquals(45, stepsUntilExpired(WeaponType.SPREAD));
    }

    private void assertPattern(double[] offsets, double[] angles) {
        assertEquals(offsets.length, shots.size());
        for (int i = 0; i < offsets.length; i++) {
            Shot shot = shots.get(i);
            assertEquals(640 + offsets[i], shot.x(), 1e-9);
            assertEquals(461, shot.y(), 1e-9);
            assertEquals(-StrictMath.sin(angles[i]) * 300, shot.velocityX(), 1e-9);
            assertEquals(StrictMath.cos(angles[i]) * 300, shot.velocityY(), 1e-9);
        }
    }

    private int stepsUntilExpired(WeaponType type) {
        shots.clear();
        ship.take(type);
        ship.fire(shots);
        Shot shot = shots.getFirst();
        int steps = 0;
        while (!shot.expired()) {
            shot.step();
            steps++;
        }
        return steps;
    }

    private void holdFire(int steps) {
        for (int i = 0; i < steps; i++) {
            ship.step(Controls.IDLE);
            ship.fire(shots);
        }
    }

    private static double damagePerSecond(WeaponType type) {
        return type.damage() / type.cooldown();
    }
}
