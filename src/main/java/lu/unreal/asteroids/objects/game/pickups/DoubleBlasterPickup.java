package lu.unreal.asteroids.objects.game.pickups;

import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.weapons.DoubleBlaster;

public class DoubleBlasterPickup extends WeaponPickup {

  public DoubleBlasterPickup(Vector2D position, Vector2D velocity, double orientation, double omega) {
    super(new DoubleBlaster(), position, velocity, orientation, omega);
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    // TODO Auto-generated method stub

  }

}
