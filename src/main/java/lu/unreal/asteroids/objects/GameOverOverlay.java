package lu.unreal.asteroids.objects;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.interfaces.RenderObject;

public class GameOverOverlay implements RenderObject {

  @Override
  public int getZIndex() {
    return 100;
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setColor(new Color(0, 0, 0, 160));
    g2.fillRect(0, 0, windowWidth, windowHeight);

    g2.setColor(Color.RED);
    g2.setFont(new Font("Arial", Font.BOLD, 72));
    String text = "GAME OVER";
    FontMetrics fm = g2.getFontMetrics();
    int x = (windowWidth - fm.stringWidth(text)) / 2;
    int y = windowHeight / 2 - fm.getHeight() / 2 + fm.getAscent();
    g2.drawString(text, x, y);

    g2.setColor(Color.WHITE);
    g2.setFont(new Font("Arial", Font.PLAIN, 24));
    String sub = "Close the window to exit";
    fm = g2.getFontMetrics();
    x = (windowWidth - fm.stringWidth(sub)) / 2;
    y += fm.getHeight() + 10;
    g2.drawString(sub, x, y);
  }
}
