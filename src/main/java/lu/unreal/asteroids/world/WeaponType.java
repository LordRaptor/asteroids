package lu.unreal.asteroids.world;

/** The weapons and the patterns in which they fire. Their other values are in {@link Rules}. */
public enum WeaponType {
    BASIC("Basic Blaster", 1, 0, 0),
    DOUBLE("Double Blaster", 2, 3, -0.05),
    GATLING("Gatling Blaster", 1, 0, 0),
    SPREAD("Spread Blaster", 5, -2, -Math.PI / 12);

    private final String label;
    private final int shotsPerVolley;
    private final double firstOffset;
    private final double firstAngle;

    WeaponType(String label, int shotsPerVolley, double firstOffset, double firstAngle) {
        this.label = label;
        this.shotsPerVolley = shotsPerVolley;
        this.firstOffset = firstOffset;
        this.firstAngle = firstAngle;
    }

    /** The name to show to people. */
    public String label() {
        return label;
    }

    int shotsPerVolley() {
        return shotsPerVolley;
    }

    /** How far beside the gun mount a shot of a volley starts. */
    double offset(int shot) {
        return spread(firstOffset, shot);
    }

    /** By how much the direction of a shot of a volley differs from the ship's. */
    double angle(int shot) {
        return spread(firstAngle, shot);
    }

    /** Spreads the shots of a volley evenly from the first value to its opposite. */
    private double spread(double first, int shot) {
        return shotsPerVolley == 1 ? first : first - 2 * first * shot / (shotsPerVolley - 1);
    }
}
