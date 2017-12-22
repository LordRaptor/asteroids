package lu.unreal.asteroids.objects.interfaces;

import java.util.List;
import java.util.Optional;

import lu.unreal.asteroids.engine.data.Vector2D;

public interface Weapon {

  List<Projectile> fireWeapon(Vector2D gunMountPosition, Vector2D shipSpeed, double shipOrientation);

  Optional<Integer> getAmmoCount();

  String getName();
}
