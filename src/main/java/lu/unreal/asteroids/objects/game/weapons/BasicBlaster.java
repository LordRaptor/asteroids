package lu.unreal.asteroids.objects.game.weapons;

import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.projectiles.PlasmaBlast;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public class BasicBlaster implements Weapon {
  private long lastShot;
  private final double cooldown = 0.15;

  @Override
  public List<Projectile> fireWeapon(Vector2D gunMountPosition, Vector2D shipSpeed, double shipOrientation) {
    List<Projectile> shots = new LinkedList<>();

    long now = System.currentTimeMillis();

    if ((now - lastShot) / 1000.0 > cooldown) {
      shots.add(new PlasmaBlast(gunMountPosition, shipSpeed, shipOrientation, 2.0, 20));
      lastShot = now;
    }

    return shots;
  }

  @Override
  public Optional<Integer> getAmmoCount() {
    return Optional.empty();
  }

  @Override
  public String getName() {
    return "Basic Blaster";
  }

}
