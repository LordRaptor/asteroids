package lu.unreal.asteroids.engine.data;

public class Point2D {

    public static Point2D zero() {
	return new Point2D(0, 0);
    }

    public double x;
    public double y;

    public Point2D(double x, double y) {
	this.x = x;
	this.y = y;
    }

    public int getXInt() {
	return (int) Math.round(x);
    }

    public int getYInt() {
	return (int) Math.round(y);
    }

    public Point2D add(Point2D other) {
	x += other.x;
	y += other.y;

	return this;
    }

    public double abs() {
	return Math.sqrt(Math.pow(x, 2) + Math.pow(y, 2));
    }

    public double omega() {
	return Math.atan2(y, x);
    }

    public Point2D rotate(Point2D center, double angle) {
	double newX = x - center.x;
	double newY = y - center.y;

	newX = newX * Math.cos(angle) - newY * Math.sin(angle);
	newY = newX * Math.sin(angle) - newY * Math.cos(angle);

	x = newX + center.x;
	y = newY + center.y;

	return this;
    }

    public Point2D rotate(double angle) {
	double newX = x * Math.cos(angle) - y * Math.sin(angle);
	double newY = x * Math.sin(angle) + y * Math.cos(angle);

	x = newX;
	y = newY;

	return this;
    }

    public static Point2D rotatePoint(Point2D p, double angle) {
	double x = p.x * Math.cos(angle) - p.y * Math.sin(angle);
	double y = p.x * Math.sin(angle) + p.y * Math.cos(angle);

	return new Point2D(x, y);
    }

    public static Point2D addPoints(Point2D a, Point2D b) {
	return new Point2D(a.x + b.x, a.y + b.y);
    }
}
