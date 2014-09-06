package lu.unreal.asteroids.objects;

import java.awt.Color;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.data.Point2D;
import lu.unreal.asteroids.engine.interfaces.RenderObject;

public class Missile implements RenderObject {
    private Point2D position;
    private Point2D speed;
    private double orientation;
    private String id;
    private int age;

    public Missile(Point2D initialPosition, Point2D initialSpeed, double orientation, String id) {
	this.id = id;
	this.position = initialPosition;

	this.orientation = orientation;
	speed = Point2D.addPoints(initialSpeed, new Point2D(0, 10).rotate(orientation));
	age = 0;

    }

    @Override
    public String getId() {
	// TODO Auto-generated method stub
	return null;
    }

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
	Point2D p2 = Point2D.addPoints(position, new Point2D(0, 2).rotate(orientation));

	g2.setColor(Color.YELLOW);
	g2.fillOval(position.getXInt() - 1, position.getYInt() - 1, 3, 3);
//	g2.drawLine(position.getXInt(), position.getYInt(), p2.getXInt(), p2.getYInt());

    }

    @Override
    public int getZIndex() {
	// TODO Auto-generated method stub
	return 15;
    }

    public int getAge() {
	return age;
    }

}
