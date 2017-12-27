package lu.unreal.asteroids.objects.game.pickups;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.AbstractGameObject;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public abstract class WeaponPickup extends AbstractGameObject {

  private final Weapon weapon;

  public WeaponPickup(Weapon weapon, Vector2D position, Vector2D velocity, double orientation, double omega) {
    super(15, position, velocity, orientation, omega);
    this.weapon = weapon;
  }

  public Weapon getWeapon() {
    return weapon;
  }

}
