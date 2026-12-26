package lu.unreal.asteroids.world;

import java.util.List;

/** The player's ship. */
public final class Ship {
    /** The corners of the hull at angle 0, relative to the position. */
    static final double[] HULL_X = {0, -6, 0, 6};
    static final double[] HULL_Y = {10, -10, -6, -10};
    /** No point of the hull is farther than this from the position. */
    static final double HULL_RADIUS = 12;

    private static final double TURN_RATE = 4.0;
    private static final double THRUST = 400;
    private static final double MAX_SPEED = 800;
    private static final int SHIELD_STEPS = 180;
    private static final double GUN_MOUNT_Y = 11;
    private static final double SHOT_SPEED = 300;

    private double x;
    private double y;
    private double velocityX;
    private double velocityY;
    private double angle;
    private int shieldStepsLeft;
    private Weapon weapon = new Weapon(WeaponType.BASIC);

    /** Creates a ship at rest, with its shield up and the basic weapon. */
    Ship(double x, double y) {
        this.x = Field.wrapX(x);
        this.y = Field.wrapY(y);
        raiseShield();
    }

    void step(Controls controls) {
        switch (controls.turn()) {
            case LEFT -> angle = Field.wrapAngle(angle - TURN_RATE * World.STEP_SECONDS);
            case RIGHT -> angle = Field.wrapAngle(angle + TURN_RATE * World.STEP_SECONDS);
            case NONE -> { }
        }
        if (controls.thrust()) {
            accelerate();
        }
        x = Field.wrapX(x + velocityX * World.STEP_SECONDS);
        y = Field.wrapY(y + velocityY * World.STEP_SECONDS);
        if (shieldStepsLeft > 0) {
            shieldStepsLeft--;
        }
        weapon.step();
    }

    private void accelerate() {
        velocityX -= StrictMath.sin(angle) * THRUST * World.STEP_SECONDS;
        velocityY += StrictMath.cos(angle) * THRUST * World.STEP_SECONDS;
        double speed = Math.sqrt(velocityX * velocityX + velocityY * velocityY);
        if (speed > MAX_SPEED) {
            velocityX *= MAX_SPEED / speed;
            velocityY *= MAX_SPEED / speed;
        }
    }

    /**
     * Pulls the trigger. Does nothing during the cooldown. Without ammunition the ship changes to the basic weapon
     * instead, which can fire in the next step.
     *
     * @param into receives the new shots
     */
    void fire(List<Shot> into) {
        if (weapon.ammo() == 0) {
            weapon = new Weapon(WeaponType.BASIC);
            return;
        }
        if (!weapon.ready()) {
            return;
        }
        WeaponType type = weapon.type();
        for (int i = 0; i < type.shotsPerVolley(); i++) {
            Vector start = new Vector(type.offset(i), GUN_MOUNT_Y).rotated(angle);
            Vector velocity = new Vector(0, SHOT_SPEED).rotated(angle + type.angle(i));
            into.add(new Shot(x + start.x(), y + start.y(), velocityX + velocity.x(), velocityY + velocity.y(),
                    type.damage(), type.shotSeconds()));
        }
        weapon.volleyFired();
    }

    /** Raises the shield, or restarts its time if it is already up. */
    void raiseShield() {
        shieldStepsLeft = SHIELD_STEPS;
    }

    /** Replaces the weapon by a new one with full ammunition. */
    void take(WeaponType type) {
        weapon = new Weapon(type);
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

    /** The direction of the nose, in [0, 2 pi). Forward is (-sin, cos), so 0 points down on the screen. */
    public double angle() {
        return angle;
    }

    public boolean shielded() {
        return shieldStepsLeft > 0;
    }

    public double shieldSecondsLeft() {
        return shieldStepsLeft * World.STEP_SECONDS;
    }

    public Weapon weapon() {
        return weapon;
    }
}
