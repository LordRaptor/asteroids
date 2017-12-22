package lu.unreal.asteroids.objects.game.pickups;

import lu.unreal.asteroids.objects.interfaces.Weapon;

public abstract class WeaponPickup extends AbstractPickup {

  private final Weapon weapon;

  public WeaponPickup(Weapon weapon) {
    this.weapon = weapon;
  }

  public Weapon getWeapon() {
    return weapon;
  }

}
