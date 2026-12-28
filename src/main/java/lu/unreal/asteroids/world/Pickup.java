package lu.unreal.asteroids.world;

/** An item that the ship collects by flying close to it. */
public final class Pickup {
    /** How far its picture reaches from its centre. */
    private static final double RADIUS = 14;

    private final PickupType type;
    private final double velocityX;
    private final double velocityY;
    private final double spin;
    private double x;
    private double y;
    private double angle;

    Pickup(PickupType type, double x, double y, double velocityX, double velocityY, double spin) {
        this.type = type;
        this.x = Field.wrapX(x);
        this.y = Field.wrapY(y);
        this.velocityX = velocityX;
        this.velocityY = velocityY;
        this.spin = spin;
    }

    /** Returns the nearest place at which a pickup is completely inside a playfield of this size, along one axis. */
    static double inside(double place, double fieldSize) {
        return Math.clamp(place, RADIUS, fieldSize - RADIUS);
    }

    void step() {
        x = Field.wrapX(x + velocityX * World.STEP_SECONDS);
        y = Field.wrapY(y + velocityY * World.STEP_SECONDS);
        angle = Field.wrapAngle(angle + spin * World.STEP_SECONDS);
    }

    public double x() {
        return x;
    }

    public double y() {
        return y;
    }

    public double angle() {
        return angle;
    }

    public PickupType type() {
        return type;
    }
}
