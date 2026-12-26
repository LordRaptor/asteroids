package lu.unreal.asteroids.world;

/** The weapons and what tells them apart. */
public enum WeaponType {
    BASIC("Basic Blaster", 0.15, 20, 2.0, Weapon.UNLIMITED, 1, 0, 0),
    DOUBLE("Double Blaster", 0.15, 15, 2.0, 100, 2, 3, -0.05),
    GATLING("Gatling Blaster", 0.075, 12, 2.0, 100, 1, 0, 0),
    SPREAD("Spread Blaster", 0.75, 10, 0.75, 100, 5, -2, -Math.PI / 12);

    private final String label;
    private final double cooldown;
    private final int damage;
    private final double shotSeconds;
    private final int initialAmmo;
    private final int shotsPerVolley;
    private final double firstOffset;
    private final double firstAngle;

    WeaponType(String label, double cooldown, int damage, double shotSeconds, int initialAmmo, int shotsPerVolley,
               double firstOffset, double firstAngle) {
        this.label = label;
        this.cooldown = cooldown;
        this.damage = damage;
        this.shotSeconds = shotSeconds;
        this.initialAmmo = initialAmmo;
        this.shotsPerVolley = shotsPerVolley;
        this.firstOffset = firstOffset;
        this.firstAngle = firstAngle;
    }

    /** The name to show to people. */
    public String label() {
        return label;
    }

    /** The seconds between two volleys. */
    public double cooldown() {
        return cooldown;
    }

    /** The damage of a single shot. */
    public int damage() {
        return damage;
    }

    /** How long a shot flies, in seconds. */
    public double shotSeconds() {
        return shotSeconds;
    }

    int initialAmmo() {
        return initialAmmo;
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
