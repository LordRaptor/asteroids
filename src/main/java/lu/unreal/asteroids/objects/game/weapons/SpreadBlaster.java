package lu.unreal.asteroids.objects.game.weapons;

import java.util.LinkedList;
import java.util.List;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.projectiles.PlasmaBlast;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public class SpreadBlaster implements Weapon {
  private long lastShot;
  private final double cooldown = 0.75;
  private double openingAngle = Math.PI / 6.0;

  @Override
  public List<Projectile> fireWeapon(Vector2D gunMountPosition, Vector2D shipSpeed, double shipOrientation) {
    List<Projectile> shots = new LinkedList<>();

    long now = System.currentTimeMillis();

    if ((now - lastShot) / 1000.0 > cooldown) {
      for (int i = 0; i < 5; i++) {
        Vector2D initialPosition = new Vector2D(-2 + i, 0).rotate(shipOrientation).add(gunMountPosition);
        double angle = shipOrientation - (openingAngle / 2.0) + (i * openingAngle / 4.0);
        shots.add(new PlasmaBlast(initialPosition, shipSpeed, angle, 0.75, 10));
      }
      lastShot = now;
    }

    return shots;
  }
}
