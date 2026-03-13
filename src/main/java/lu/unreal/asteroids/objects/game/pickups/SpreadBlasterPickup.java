package lu.unreal.asteroids.objects.game.pickups;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.weapons.SpreadBlaster;

public class SpreadBlasterPickup extends WeaponPickup {

  public SpreadBlasterPickup(Vector2D position, Vector2D velocity, double orientation, double omega) {
    super(new SpreadBlaster(), position, velocity, orientation, omega);
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

    int x = position.getXInt();
    int y = position.getYInt();
    int r = 12;

    // Glowing circle border (orange for spread)
    g2.setColor(new Color(255, 160, 0, 180));
    g2.setStroke(new BasicStroke(2f));
    g2.drawOval(x - r, y - r, r * 2, r * 2);

    // Three barrels fanned out
    g2.setColor(new Color(255, 160, 0));
    double cos = Math.cos(orientation);
    double sin = Math.sin(orientation);

    int[][] barrels = {
      { (int) (x + cos * 7), (int) (y + sin * 7) },
      { (int) (x + cos * 5 - sin * 5), (int) (y + sin * 5 + cos * 5) },
      { (int) (x + cos * 5 + sin * 5), (int) (y + sin * 5 - cos * 5) }
    };
    for (int[] b : barrels) {
      g2.fillRect(b[0] - 2, b[1] - 3, 4, 6);
    }
  }

}
