package lu.unreal.asteroids.world;

/** A shot in flight. */
public final class Shot {
    private final double velocityX;
    private final double velocityY;
    private final int damage;
    /** The weapon that counts this shot, or {@code null}. */
    private final Weapon weapon;
    private double x;
    private double y;
    private double previousX;
    private double previousY;
    private int stepsLeft;

    /** Creates a shot that no weapon counts, for tests. */
    Shot(double x, double y, double velocityX, double velocityY, int damage, double seconds) {
        this(x, y, velocityX, velocityY, damage, seconds, null);
    }

    Shot(double x, double y, double velocityX, double velocityY, int damage, double seconds, Weapon weapon) {
        this.x = Field.wrapX(x);
        this.y = Field.wrapY(y);
        this.previousX = this.x;
        this.previousY = this.y;
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.damage = damage;
        this.weapon = weapon;
        this.stepsLeft = (int) Math.round(seconds / World.STEP_SECONDS);
    }

    void step() {
        previousX = x;
        previousY = y;
        x = Field.wrapX(x + velocityX * World.STEP_SECONDS);
        y = Field.wrapY(y + velocityY * World.STEP_SECONDS);
        stepsLeft--;
    }

    /** Tells the weapon that the shot is no longer in flight. */
    void gone() {
        if (weapon != null) {
            weapon.shotGone();
        }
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

    /** Where the shot was before the last step. */
    double previousX() {
        return previousX;
    }

    /** Where the shot was before the last step. */
    double previousY() {
        return previousY;
    }

    int damage() {
        return damage;
    }

    boolean expired() {
        return stepsLeft <= 0;
    }
}
