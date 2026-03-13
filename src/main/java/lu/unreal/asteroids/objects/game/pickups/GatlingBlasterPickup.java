package lu.unreal.asteroids.objects.game.pickups;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.weapons.GatlingBlaster;

public class GatlingBlasterPickup extends WeaponPickup {

  public GatlingBlasterPickup(Vector2D position, Vector2D velocity, double orientation, double omega) {
    super(new GatlingBlaster(), position, velocity, orientation, omega);
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

    int x = position.getXInt();
    int y = position.getYInt();
    int r = 12;

    // Glowing circle border (red for gatling)
    g2.setColor(new Color(255, 60, 60, 180));
    g2.setStroke(new BasicStroke(2f));
    g2.drawOval(x - r, y - r, r * 2, r * 2);

    // Rotating barrel cluster (4 small barrels in a cross pattern)
    g2.setColor(new Color(255, 60, 60));
    double cos = Math.cos(orientation);
    double sin = Math.sin(orientation);

    int[][] barrels = {
      { (int) (x + cos * 6), (int) (y + sin * 6) },
      { (int) (x - cos * 6), (int) (y - sin * 6) },
      { (int) (x - sin * 6), (int) (y + cos * 6) },
      { (int) (x + sin * 6), (int) (y - cos * 6) }
    };
    for (int[] b : barrels) {
      g2.fillRect(b[0] - 2, b[1] - 2, 4, 4);
    }
  }

}
