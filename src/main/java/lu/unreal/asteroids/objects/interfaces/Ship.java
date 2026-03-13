package lu.unreal.asteroids.objects.interfaces;

import java.util.List;

import lu.unreal.asteroids.objects.game.Asteroid;
import lu.unreal.asteroids.objects.game.BasicShip.Rotation;

public interface Ship extends GameObject {

  public List<Projectile> getProjectiles();

  public int getHp();

  public void setHp(int hp);

  public void rotate(Rotation r);

  public void fireEngine(boolean fireEngine);

  public void fireWeapon(boolean fireWeapon);

  public void raiseShield(boolean on);

  public boolean collidesWith(Asteroid asteroid);

  public void setWeapon(Weapon weapon);

  public Weapon getWeapon();

}
