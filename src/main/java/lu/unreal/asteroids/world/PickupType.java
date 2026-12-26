package lu.unreal.asteroids.world;

/** What a pickup gives. */
public enum PickupType {
    DOUBLE(WeaponType.DOUBLE), GATLING(WeaponType.GATLING), SPREAD(WeaponType.SPREAD), SHIELD(null);

    private final WeaponType weapon;

    PickupType(WeaponType weapon) {
        this.weapon = weapon;
    }

    void giveTo(Ship ship) {
        if (weapon == null) {
            ship.raiseShield();
        } else {
            ship.take(weapon);
        }
    }
}
