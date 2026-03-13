package lu.unreal.asteroids.objects.game.pickups;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.weapons.DoubleBlaster;

public class DoubleBlasterPickup extends WeaponPickup {

  public DoubleBlasterPickup(Vector2D position, Vector2D velocity, double orientation, double omega) {
    super(new DoubleBlaster(), position, velocity, orientation, omega);
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

    int x = position.getXInt();
    int y = position.getYInt();
    int r = 12;

    // Glowing circle border
    g2.setColor(new Color(0, 200, 255, 180));
    g2.setStroke(new BasicStroke(2f));
    g2.drawOval(x - r, y - r, r * 2, r * 2);

    // Two small barrel shapes rotated with orientation
    g2.setColor(new Color(0, 200, 255));
    double cos = Math.cos(orientation);
    double sin = Math.sin(orientation);

    int[][] barrels = {
      { (int) (x + cos * 3 - sin * 5), (int) (y + sin * 3 + cos * 5) },
      { (int) (x - cos * 3 + sin * 5), (int) (y - sin * 3 - cos * 5) }
    };
    for (int[] b : barrels) {
      g2.fillRect(b[0] - 2, b[1] - 4, 4, 8);
    }
  }

}
