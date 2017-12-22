package lu.unreal.asteroids.objects.game.weapons;

import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.projectiles.PlasmaBlast;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public class GatlingBlaster implements Weapon {
  private long lastShot;
  private final double cooldown = 0.075;
  private int ammoCount = 100;

  @Override
  public List<Projectile> fireWeapon(Vector2D gunMountPosition, Vector2D shipSpeed, double shipOrientation) {
    List<Projectile> shots = new LinkedList<>();

    if (ammoCount > 0) {
      long now = System.currentTimeMillis();

      if ((now - lastShot) / 1000.0 > cooldown) {
        shots.add(new PlasmaBlast(gunMountPosition, shipSpeed, shipOrientation, 2.0, 5));
        lastShot = now;
        ammoCount--;
      }
    }

    return shots;
  }

  @Override
  public Optional<Integer> getAmmoCount() {
    return Optional.of(ammoCount);
  }

  @Override
  public String getName() {
    return "Gatling Blaster";
  }

}
