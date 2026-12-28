package lu.unreal.asteroids.world;

import java.util.List;

/** The player's ship. */
public final class Ship {
    /** The corners of the hull at angle 0, relative to the position. */
    static final double[] HULL_X = {0, -6, 0, 6};
    static final double[] HULL_Y = {10, -10, -6, -10};
    /** No point of the hull is farther than this from the position. */
    public static final double HULL_RADIUS = 12;

    private static final double GUN_MOUNT_Y = 11;
    /** A ship that slows down by itself stops below this speed, because halving alone would never end. */
    private static final double STOP_SPEED = 1;

    private final Rules rules;
    private double x;
    private double y;
    private double velocityX;
    private double velocityY;
    private double angle;
    /** The sine and cosine of the angle. Many calculations need them, and computing them is slow. */
    private double sin = 0;
    private double cos = 1;
    /** The steps left of the shield that a new ship starts with. */
    private int shieldStepsLeft;
    private boolean holdsShield;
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
            case LEFT -> turnTo(angle - rules.turnRate * World.STEP_SECONDS);
            case RIGHT -> turnTo(angle + rules.turnRate * World.STEP_SECONDS);
            case NONE -> { }
        }
        if (controls.thrust()) {
            accelerate();
        } else if (rules.speedKept < 1) {
            slowDown();
        }
        x = Field.wrapX(x + velocityX * World.STEP_SECONDS);
        y = Field.wrapY(y + velocityY * World.STEP_SECONDS);
        if (shieldStepsLeft > 0) {
            shieldStepsLeft--;
        }
        weapon.step();
    }

    private void turnTo(double newAngle) {
        angle = Field.wrapAngle(newAngle);
        sin = StrictMath.sin(angle);
        cos = StrictMath.cos(angle);
    }

    private void accelerate() {
        velocityX -= sin * rules.thrust * World.STEP_SECONDS;
        velocityY += cos * rules.thrust * World.STEP_SECONDS;
        double speed = Math.sqrt(velocityX * velocityX + velocityY * velocityY);
        if (speed > rules.maxSpeed) {
            velocityX *= rules.maxSpeed / speed;
            velocityY *= rules.maxSpeed / speed;
        }
    }

    /** Takes away the same share of the speed in every step, as in the game of 1979. The course stays the same. */
    private void slowDown() {
        velocityX *= rules.speedKept;
        velocityY *= rules.speedKept;
        if (velocityX * velocityX + velocityY * velocityY < STOP_SPEED * STOP_SPEED) {
            velocityX = 0;
            velocityY = 0;
        }
    }

    /**
     * Pulls the trigger. Does nothing during the cooldown, or while a whole volley would exceed the limit of shots in
     * flight. Without ammunition the ship changes to the basic weapon instead, which can fire in the next step.
     *
     * @param into receives the new shots
     */
    void fire(List<Shot> into) {
        if (weapon.ammo() == 0) {
            take(WeaponType.BASIC);
            return;
        }
        if (!weapon.ready() || !weapon.hasFreeShots()) {
            return;
        }
        WeaponType type = weapon.type();
        Rules.WeaponRules values = weapon.rules();
        for (int i = 0; i < type.shotsPerVolley(); i++) {
            Vector start = new Vector(type.offset(i), GUN_MOUNT_Y).rotated(angle);
            Vector velocity = new Vector(0, values.shotSpeed()).rotated(angle + type.angle(i));
            into.add(new Shot(x + start.x(), y + start.y(), velocityX + velocity.x(), velocityY + velocity.y(),
                    values.damage(), values.shotSeconds(), weapon));
        }
        weapon.volleyFired();
    }

    /** Raises the shield of a new ship, which blocks everything for a while. */
    void raiseShield() {
        shieldStepsLeft = startShieldSteps();
    }

    private int startShieldSteps() {
        return (int) Math.round(rules.shieldSeconds / World.STEP_SECONDS);
    }

    /** Gives the ship the shield of a pickup. Does nothing if it already has one. */
    void takeShield() {
        holdsShield = true;
    }

    /** Takes away the shield of a pickup. */
    void loseShield() {
        holdsShield = false;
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

    /** The sine of the angle, exactly as {@link StrictMath} computes it. */
    public double sin() {
        return sin;
    }

    /** The cosine of the angle, exactly as {@link StrictMath} computes it. */
    public double cos() {
        return cos;
    }

    /** Whether the shield of a new ship is still up. It blocks asteroids without destroying them. */
    public boolean shielded() {
        return shieldStepsLeft > 0;
    }

    public double shieldSecondsLeft() {
        return shieldStepsLeft * World.STEP_SECONDS;
    }

    /** How much of the time of the shield of a new ship is left, from 1 to 0. */
    public double shieldShareLeft() {
        return shieldStepsLeft == 0 ? 0 : (double) shieldStepsLeft / startShieldSteps();
    }

    /** Whether the ship has the shield of a pickup. It lasts until an asteroid hits it, which destroys both. */
    public boolean holdsShield() {
        return holdsShield;
    }

    public Weapon weapon() {
        return weapon;
    }
}
