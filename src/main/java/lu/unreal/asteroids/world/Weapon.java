package lu.unreal.asteroids.world;

/** A weapon on a ship, with its ammunition and cooldown. */
public final class Weapon {
    static final int UNLIMITED = -1;

    /** Hides rounding errors of the cooldown, which would delay a volley by a step. */
    private static final double TOLERANCE = 1e-9;

    private final WeaponType type;
    private final Rules.WeaponRules rules;
    private int ammo;
    /** Seconds until the next volley. Down to one step below 0, so that the average rate is exact. */
    private double cooldownLeft;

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

    /** Whether the cooldown is over. Also true without ammunition: firing then changes to the basic weapon. */
    public boolean ready() {
        return cooldownLeft <= TOLERANCE;
    }

    void step() {
        cooldownLeft = Math.max(cooldownLeft - World.STEP_SECONDS, -World.STEP_SECONDS);
    }

    /** Uses up the ammunition of one volley and starts the cooldown. */
    void volleyFired() {
        cooldownLeft += rules.cooldown();
        if (ammo != UNLIMITED) {
            ammo -= type.shotsPerVolley();
        }
    }
}
