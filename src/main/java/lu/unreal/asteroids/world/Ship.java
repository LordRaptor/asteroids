package lu.unreal.asteroids.world;

import java.util.List;

/** The player's ship. */
public final class Ship {
    /** The corners of the hull at angle 0, relative to the position. */
    static final double[] HULL_X = {0, -6, 0, 6};
    static final double[] HULL_Y = {10, -10, -6, -10};
    /** No point of the hull is farther than this from the position. */
    static final double HULL_RADIUS = 12;

    private static final double GUN_MOUNT_Y = 11;

    private final Rules rules;
    private double x;
    private double y;
    private double velocityX;
    private double velocityY;
    private double angle;
    private int shieldStepsLeft;
    private Weapon weapon;

    /** Creates a ship at rest, with its shield up and the basic weapon. */
    Ship(Rules rules, double x, double y) {
        this.rules = rules;
        this.x = Field.wrapX(x);
        this.y = Field.wrapY(y);
        take(WeaponType.BASIC);
        raiseShield();
    }

    void step(Controls controls) {
        switch (controls.turn()) {
            case LEFT -> angle = Field.wrapAngle(angle - rules.turnRate * World.STEP_SECONDS);
            case RIGHT -> angle = Field.wrapAngle(angle + rules.turnRate * World.STEP_SECONDS);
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
        velocityX -= StrictMath.sin(angle) * rules.thrust * World.STEP_SECONDS;
        velocityY += StrictMath.cos(angle) * rules.thrust * World.STEP_SECONDS;
        double speed = Math.sqrt(velocityX * velocityX + velocityY * velocityY);
        if (speed > rules.maxSpeed) {
            velocityX *= rules.maxSpeed / speed;
            velocityY *= rules.maxSpeed / speed;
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
            take(WeaponType.BASIC);
            return;
        }
        if (!weapon.ready()) {
            return;
        }
        WeaponType type = weapon.type();
        Rules.WeaponRules values = weapon.rules();
        for (int i = 0; i < type.shotsPerVolley(); i++) {
            Vector start = new Vector(type.offset(i), GUN_MOUNT_Y).rotated(angle);
            Vector velocity = new Vector(0, values.shotSpeed()).rotated(angle + type.angle(i));
            into.add(new Shot(x + start.x(), y + start.y(), velocityX + velocity.x(), velocityY + velocity.y(),
                    values.damage(), values.shotSeconds()));
        }
        weapon.volleyFired();
    }

    /** Raises the shield, or restarts its time if it is already up. */
    void raiseShield() {
        shieldStepsLeft = (int) Math.round(rules.shieldSeconds / World.STEP_SECONDS);
    }

    /** Replaces the weapon by a new one with full ammunition. */
    void take(WeaponType type) {
        weapon = new Weapon(type, rules.weapon(type));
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
