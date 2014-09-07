package lu.unreal.asteroids.objects.projectiles;

import java.awt.Color;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.engine.utils.CollisionUtils;
import lu.unreal.asteroids.objects.game.Asteroid;
import lu.unreal.asteroids.objects.interfaces.Projectile;

public class Missile implements Projectile {
    private Vector2D position;
    private Vector2D speed;
    private double orientation;
    private int age;

    public Missile(Vector2D initialPosition, Vector2D initialSpeed, double orientation) {
	this.position = initialPosition;

	this.orientation = orientation;
	speed = Vector2D.addVectors(initialSpeed, new Vector2D(0, 10).rotate(orientation));
	age = 0;

    }

    @Override
    public void update(int windowWidth, int windowHeight) {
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
	age++;

    }

    @Override
    public void render(Graphics2D g2, int windowWidth, int windowHeight) {
	Vector2D p2 = Vector2D.addVectors(position, new Vector2D(0, 2).rotate(orientation));

	g2.setColor(Color.YELLOW);
	g2.fillOval(position.getXInt() - 1, position.getYInt() - 1, 3, 3);
//	g2.drawLine(position.getXInt(), position.getYInt(), p2.getXInt(), p2.getYInt());

    }

    @Override
    public int getZIndex() {
	return 15;
    }

    @Override
    public boolean timedOut() {
	return age > 60;
    }

    @Override
    public int getDamage() {
	return 20;
    }

    @Override
    public boolean checkCollision(Asteroid asteroid) {
	//Simple collision check
	double distance = Vector2D.substractVectors(position, asteroid.getPosition()).abs();
	if (distance < asteroid.getSimpleColisionRadius()) {
	    Vector2D[] collisionPolygon = asteroid.getColisionPolygon();

	    return CollisionUtils.pointInPolygon(position, collisionPolygon);
	}
	return false;
    }

    @Override
    public Vector2D getPosition() {
	return new Vector2D(position);
    }

    @Override
    public Vector2D getSpeed() {
	return new Vector2D(speed);
    }

    @Override
    public double getOrientation() {
	return orientation;
    }

}
