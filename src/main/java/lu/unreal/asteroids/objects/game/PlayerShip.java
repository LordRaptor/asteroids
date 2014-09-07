package lu.unreal.asteroids.objects.game;

import java.awt.Color;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.engine.interfaces.RenderObject;
import lu.unreal.asteroids.objects.interfaces.GameObject;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.projectiles.Missile;

public class PlayerShip implements RenderObject, GameObject {
    public enum Rotation {
	LEFT,
	RIGHT,
	NONE;
    }

    private static double maxSpeed = 75;

    private Vector2D position;
    private double orientation;
    private Vector2D speed;
    private boolean engine;
    private boolean fireWeapon;
    private int hp;
    private Color color;

    private Vector2D[] hull;
    private Vector2D[] engineFlare;
    private Rotation rotation;

    private int ticksSinceLastShot;

    public PlayerShip(Vector2D initialPosition) {
	position = initialPosition;
	speed = Vector2D.zero();
	orientation = 0;
	setHp(150);
	initPoints();
	this.color = Color.LIGHT_GRAY;
	this.rotation = Rotation.NONE;
    }

    @Override
    public void update(int windowWidth, int windowHeight) {

	if (engine) {
	    Vector2D deltaSpeed = Vector2D.rotatePoint(new Vector2D(0, 0.5), orientation);
	    // TODO: Limit speed
	    if (Vector2D.addPoints(speed, deltaSpeed).abs() <= maxSpeed) {
		speed.add(deltaSpeed);
	    }

	}
	switch (rotation) {
	case LEFT:
	    orientation = (orientation - 0.2) % (2 * Math.PI);
	    break;
	case NONE:
	    break;
	case RIGHT:
	    orientation = (orientation + 0.2) % (2 * Math.PI);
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
	    Vector2D p = Vector2D.rotatePoint(hull[i], orientation);
	    p.add(position);

	    xPoints[i] = p.getXInt();
	    yPoints[i] = p.getYInt();
	}

	g2.fillPolygon(xPoints, yPoints, 4);

	if (engine) {
	    g2.setColor(Color.YELLOW);
	    yPoints = new int[3];
	    yPoints = new int[3];

	    for (int i = 0; i < 3; i++) {
		Vector2D p = Vector2D.rotatePoint(engineFlare[i], orientation);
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
	hull = new Vector2D[4];

	hull[0] = new Vector2D(0, 10);
	hull[1] = new Vector2D(-6, -10);
	hull[2] = new Vector2D(0, -6);
	hull[3] = new Vector2D(6, -10);

	engineFlare = new Vector2D[3];
	engineFlare[0] = new Vector2D(-5, -12);
	engineFlare[1] = new Vector2D(0, -25);
	engineFlare[2] = new Vector2D(5, -12);
    }

    public Projectile getProjectile() {
	if (fireWeapon && ticksSinceLastShot > 4) {
	    ticksSinceLastShot = 0;
	    Vector2D p = Vector2D.rotatePoint(hull[0], orientation);
	    p.add(position);
	    return new Missile(p, getCurrentSpeed(), getOrientation());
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

    public Vector2D getPosition() {
	return new Vector2D(position.x, position.y);
    }

    public Vector2D getCurrentSpeed() {
	return new Vector2D(speed.x, speed.y);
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
