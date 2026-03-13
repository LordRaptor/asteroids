package lu.unreal.asteroids.objects.game.pickups;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.AbstractGameObject;

public class ShieldPickup extends AbstractGameObject {

  public ShieldPickup(Vector2D position, Vector2D velocity, double orientation, double omega) {
    super(15, position, velocity, orientation, omega);
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

    int x = position.getXInt();
    int y = position.getYInt();
    int r = 12;

    // Glowing blue-white circle border
    g2.setColor(new Color(100, 180, 255, 180));
    g2.setStroke(new BasicStroke(2f));
    g2.drawOval(x - r, y - r, r * 2, r * 2);

    // Inner shield arc
    g2.setColor(new Color(150, 220, 255, 220));
    g2.setStroke(new BasicStroke(2.5f));
    double cos = Math.cos(orientation);
    double sin = Math.sin(orientation);
    int arcR = 7;
    // Draw a partial arc rotated with orientation to give spinning effect
    int startAngle = (int) Math.toDegrees(orientation);
    g2.drawArc(x - arcR, y - arcR, arcR * 2, arcR * 2, startAngle, 270);

    // Small dot in center
    g2.setColor(new Color(200, 240, 255));
    g2.fillOval(x - 2, y - 2, 4, 4);
  }

}
