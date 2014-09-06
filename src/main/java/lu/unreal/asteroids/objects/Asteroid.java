package lu.unreal.asteroids.objects;

import java.awt.Color;
import java.awt.Graphics2D;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import lu.unreal.asteroids.engine.data.Point2D;
import lu.unreal.asteroids.engine.interfaces.RenderObject;

public class Asteroid implements RenderObject {
    public enum AsteroidSize {
	SMALL,
	MEDIUM,
	LARGE,
	HUGE;
    };

    private static final Random rng = new SecureRandom();

    private final int zIndex = 10;
    private AsteroidSize size;
    private Point2D position;
    private Point2D speed;
    private double omega;
    private int hp;
    private String id;

    List<Point2D> points;

    public Asteroid(Point2D position, Point2D speed, double omega, AsteroidSize size, int hp) {
	this.size = size;
	this.hp = hp;
	this.omega = omega;
	this.position = position;
	this.speed = speed;

	int numberOfPoints = 3 + rng.nextInt(10);

	double angle = 0;
	points = new ArrayList<Point2D>(numberOfPoints);
	for (int i = 0; i < numberOfPoints; i++) {
	    angle = angle + (2 * Math.PI / numberOfPoints);
	    Point2D point = new Point2D(getSizeValue() + rng.nextDouble() * 10, 0);
	    point = Point2D.rotatePoint(point, angle);

	    points.add(point);
	}
    }

    @Override
    public String getId() {
	// TODO Auto-generated method stub
	return id;
    }

    public void update(int windowWidth, int windowHeight) {
	position.add(speed);

	if (position.x < 0) {
	    position.x = windowWidth - position.x;
	} else if (position.x > windowWidth) {
	    position.x = position.x - windowWidth;
	}

	if (position.y < 0) {
	    position.y = windowHeight - position.x;
	} else if (position.y > windowHeight) {
	    position.y = position.y - windowHeight;
	}

	for (Point2D p : points) {
	    p.rotate(omega);
	}
    }

    @Override
    public void render(Graphics2D g2, int windowWidth, int windowHeight) {
	g2.setColor(getColor());

	int[] xPoints = new int[points.size()];
	int[] yPoints = new int[points.size()];

	boolean needToWrapX = false;
	boolean needToWrapY = false;

	for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
	    Point2D translatedPoint = Point2D.addPoints(position, points.get(pointIndex));
	    xPoints[pointIndex] = translatedPoint.getXInt();
	    yPoints[pointIndex] = translatedPoint.getYInt();

	    if (translatedPoint.x < 0
		    || translatedPoint.x > windowWidth) {
		needToWrapX = true;
	    }

	    if (translatedPoint.y < 0
		    || translatedPoint.y > windowHeight) {
		needToWrapY = true;
	    }
	}

	g2.drawPolygon(xPoints, yPoints, xPoints.length);

	if (needToWrapX && !needToWrapY) {
	    for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
		Point2D center = new Point2D(position.x, position.y);
		if (center.x < windowWidth / 2) {
		    center.x = windowWidth + center.x;
		} else {
		    center.x = -(windowWidth - center.x);
		}

		Point2D translatedPoint = Point2D.addPoints(center, points.get(pointIndex));
		xPoints[pointIndex] = translatedPoint.getXInt();
		yPoints[pointIndex] = translatedPoint.getYInt();

	    }
	    g2.drawPolygon(xPoints, yPoints, xPoints.length);
	} else if (!needToWrapX && needToWrapY) {
	    for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
		Point2D center = new Point2D(position.x, position.y);
		if (center.y < windowHeight / 2) {
		    center.y = windowHeight + center.y;
		} else {
		    center.y = -(windowHeight - center.y);
		}

		Point2D translatedPoint = Point2D.addPoints(center, points.get(pointIndex));
		xPoints[pointIndex] = translatedPoint.getXInt();
		yPoints[pointIndex] = translatedPoint.getYInt();

	    }
	    g2.drawPolygon(xPoints, yPoints, xPoints.length);
	} else if (needToWrapX && needToWrapY) {
	    for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
		Point2D center = new Point2D(position.x, position.y);
		if (center.x < windowWidth / 2) {
		    center.x = windowWidth + center.x;
		} else {
		    center.x = -(windowWidth - center.x);
		}
		if (center.y < windowHeight / 2) {
		    center.y = windowHeight + center.y;
		} else {
		    center.y = -(windowHeight - center.y);
		}

		Point2D translatedPoint = Point2D.addPoints(center, points.get(pointIndex));
		xPoints[pointIndex] = translatedPoint.getXInt();
		yPoints[pointIndex] = translatedPoint.getYInt();

	    }
	    g2.drawPolygon(xPoints, yPoints, xPoints.length);
	}
    }

    @Override
    public int getZIndex() {
	return zIndex;
    }

    public int getHp() {
	return hp;
    }

    public void setHp(int hp) {
	this.hp = hp;
    }

    private Color getColor() {
	switch (size) {
	case HUGE:
	    return Color.GRAY;
	case LARGE:
	    return Color.GREEN;
	case MEDIUM:
	    return Color.BLUE;
	case SMALL:
	    return Color.RED;
	default:
	    return Color.LIGHT_GRAY;
	}
    }

    private double getSizeValue() {
	switch (size) {
	case HUGE:
	    return 100;
	case LARGE:
	    return 50;
	case MEDIUM:
	    return 25;
	case SMALL:
	    return 12.5;
	default:
	    return 50;
	}
    }

}
