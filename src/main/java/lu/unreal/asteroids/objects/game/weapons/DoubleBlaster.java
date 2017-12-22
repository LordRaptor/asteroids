package lu.unreal.asteroids.objects.game.weapons;

import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.projectiles.PlasmaBlast;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public class DoubleBlaster implements Weapon {
  private long lastShot;
  private final double cooldown = 0.15;
  private int ammoCount = 100;

  @Override
  public List<Projectile> fireWeapon(Vector2D gunMountPosition, Vector2D shipSpeed, double shipOrientation) {
    List<Projectile> shots = new LinkedList<>();

    if (ammoCount > 0) {
      long now = System.currentTimeMillis();

      if ((now - lastShot) / 1000.0 > cooldown) {
        Vector2D initialPosition1 = new Vector2D(3, 0).rotate(shipOrientation).add(gunMountPosition);
        Vector2D initialPosition2 = new Vector2D(-3, 0).rotate(shipOrientation).add(gunMountPosition);
        shots.add(new PlasmaBlast(initialPosition1, shipSpeed, shipOrientation - 0.05, 2.0, 15));
        shots.add(new PlasmaBlast(initialPosition2, shipSpeed, shipOrientation + 0.05, 2.0, 15));
        lastShot = now;
        ammoCount -= 2;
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
    return "Double Blaster";
  }
}
