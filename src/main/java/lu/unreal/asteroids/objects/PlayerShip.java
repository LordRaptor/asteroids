package lu.unreal.asteroids.objects;

import java.awt.Color;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.data.Point2D;
import lu.unreal.asteroids.engine.interfaces.RenderObject;

public class PlayerShip implements RenderObject {
    public enum Rotation {
	LEFT,
	RIGHT,
	NONE;
    }

    private static double maxSpeed = 50;

    private Point2D position;
    private double orientation;
    private Point2D speed;
    private boolean engine;
    private boolean fireWeapon;
    private int hp;
    private String id;
    private Color color;

    private Point2D[] hull;
    private Point2D[] engineFlare;
    private Rotation rotation;

    private int ticksSinceLastShot;

    public PlayerShip(String id, Point2D initialPosition) {
	position = initialPosition;
	speed = Point2D.zero();
	orientation = 0;
	setHp(150);
	initPoints();
	this.id = id;
	this.color = Color.LIGHT_GRAY;
	this.rotation = Rotation.NONE;
    }

    @Override
    public String getId() {
	// TODO Auto-generated method stub
	return id;
    }

    public void update(int windowWidth, int windowHeight) {
	if (engine) {
	    Point2D deltaSpeed = Point2D.rotatePoint(new Point2D(0, 0.5), orientation);
	    // TODO: Limit speed
	    speed.add(deltaSpeed);
	}
	switch (rotation) {
	case LEFT:
	    orientation = (orientation - 0.1) % (2 * Math.PI);
	    break;
	case NONE:
	    break;
	case RIGHT:
	    orientation = (orientation + 0.1) % (2 * Math.PI);
	}

	position.add(speed);
	if (position.x < 0) {
	    position.x = windowWidth - position.x;
	} else if (position.x > windowWidth) {
	    position.x = position.x - windowWidth;
	}

	if (position.y < 0) {
	    position.y = windowHeight - position.y;
	} else if (position.y > windowHeight) {
	    position.y = position.y - windowHeight;
	}
	ticksSinceLastShot++;

    }

    @Override
    public void render(Graphics2D g2, int windowWidth, int windowHeight) {
	g2.setColor(getColor());

	int[] xPoints = new int[4];
	int[] yPoints = new int[4];

	for (int i = 0; i < 4; i++) {
	    Point2D p = Point2D.rotatePoint(hull[i], orientation);
	    p.add(position);

	    xPoints[i] = p.getXInt();
	    yPoints[i] = p.getYInt();
	}

	g2.drawPolygon(xPoints, yPoints, 4);

	if (engine) {
	    g2.setColor(Color.YELLOW);
	    yPoints = new int[3];
	    yPoints = new int[3];

	    for (int i = 0; i < 3; i++) {
		Point2D p = Point2D.rotatePoint(engineFlare[i], orientation);
		p.add(position);

		xPoints[i] = p.getXInt();
		yPoints[i] = p.getYInt();
	    }

	    g2.fillPolygon(xPoints, yPoints, 3);
	}

    }

    @Override
    public int getZIndex() {
	return 20;
    }

    private void initPoints() {
	hull = new Point2D[4];

	hull[0] = new Point2D(0, 10);
	hull[1] = new Point2D(-6, -10);
	hull[2] = new Point2D(0, -6);
	hull[3] = new Point2D(6, -10);

	engineFlare = new Point2D[3];
	engineFlare[0] = new Point2D(-5, -12);
	engineFlare[1] = new Point2D(0, -25);
	engineFlare[2] = new Point2D(5, -12);
    }

    public Missile fireMissile() {
	if (fireWeapon && ticksSinceLastShot > 4) {
	    ticksSinceLastShot = 0;
	    Point2D p = Point2D.rotatePoint(hull[0], orientation);
	    p.add(position);
	    return new Missile(p, getCurrentSpeed(), getOrientation(), "Missile");
	}

	return null;
    }

    public Color getColor() {
	return color;
    }

    public void setColor(Color color) {
	this.color = color;
    }

    public int getHp() {
	return hp;
    }

    public void setHp(int hp) {
	this.hp = hp;
    }

    public Point2D getPosition() {
	return new Point2D(position.x, position.y);
    }

    public Point2D getCurrentSpeed() {
	return new Point2D(speed.x, speed.y);
    }

    public double getOrientation() {
	return orientation;
    }

    public void rotate(Rotation r) {
	this.rotation = r;
    }

    public void fireEngine(boolean fireEngine) {
	engine = fireEngine;
    }

    public void fireWeapon(boolean fireWeapon) {
	this.fireWeapon = fireWeapon;
    }
}
