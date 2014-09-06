package lu.unreal.asteroids.objects;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.security.SecureRandom;
import java.util.Random;

import lu.unreal.asteroids.engine.interfaces.RenderObject;

public class StarBackground implements RenderObject {
    private Point[] stars;

    public StarBackground(int windowWidth, int windowHeight) {
	stars = new Point[100];

	Random rng = new SecureRandom();
	for (int i = 0; i < stars.length; i++) {
	    stars[i] = new Point(rng.nextInt(windowWidth), rng.nextInt(windowHeight));
	}
    }

    @Override
    public String getId() {
	return "BACKGROUND";
    }

    @Override
    public void render(Graphics2D g2, int windowWidth, int windowHeight) {
	g2.setColor(Color.BLACK);
	g2.fillRect(0, 0, windowWidth, windowHeight);

	g2.setColor(Color.WHITE);
	for (Point s : stars) {
	    g2.fillOval(s.x, s.y, 3, 3);
	}

    }

    @Override
    public int getZIndex() {
	// TODO Auto-generated method stub
	return -1;
    }

}
