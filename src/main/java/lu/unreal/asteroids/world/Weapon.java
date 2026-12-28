package lu.unreal.asteroids.world;

/**
 * A weapon on a ship, with its ammunition and cooldown. It can also limit how many of its shots fly at once, so that a
 * miss blocks the next shot until it disappears, while a hit frees it at once. Every weapon counts only the shots that
 * it fired itself: those of an earlier weapon, also of the same type, or of a lost ship never block it.
 */
public final class Weapon {
    static final int UNLIMITED = -1;

    /** Hides rounding errors of the cooldown, which would delay a volley by a step. */
    private static final double TOLERANCE = 1e-9;

    private final WeaponType type;
    private final Rules.WeaponRules rules;
    private int ammo;
    /** Seconds until the next volley. Down to one step below 0, so that the average rate is exact. */
    private double cooldownLeft;
    private int shotsInFlight;

    Weapon(WeaponType type, Rules.WeaponRules rules) {
        this.type = type;
        this.rules = rules;
        this.ammo = rules.ammo();
    }

    public WeaponType type() {
        return type;
    }

    Rules.WeaponRules rules() {
        return rules;
    }

    /** The shots left, or -1 if they are unlimited. */
    public int ammo() {
        return ammo;
    }

    /**
     * Whether the cooldown is over. Also true without ammunition: firing then changes to the basic weapon. Says nothing
     * about the limit of shots in flight, because networks sense this value and must get what they were trained with.
     */
    public boolean ready() {
        return cooldownLeft <= TOLERANCE;
    }

    /** Whether a whole volley fits under the limit of shots in flight. A part of a volley is never fired. */
    boolean hasFreeShots() {
        return rules.maxShotsInFlight() == 0
                || shotsInFlight + type.shotsPerVolley() <= rules.maxShotsInFlight();
    }

    /** A shot of this weapon hit something or expired. */
    void shotGone() {
        shotsInFlight--;
    }

    void step() {
        cooldownLeft = Math.max(cooldownLeft - World.STEP_SECONDS, -World.STEP_SECONDS);
    }

    /** Uses up the ammunition of one volley and starts the cooldown. */
    void volleyFired() {
        cooldownLeft += rules.cooldown();
        shotsInFlight += type.shotsPerVolley();
        if (ammo != UNLIMITED) {
            ammo -= type.shotsPerVolley();
        }
    }
}
