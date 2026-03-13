package lu.unreal.asteroids.engine.data;

import java.awt.Point;

public class Vector2D {

  public static Vector2D zero() {
    return new Vector2D(0, 0);
  }

  public final double x;
  public final double y;

  public Vector2D(double x, double y) {
    this.x = x;
    this.y = y;
  }

  public Vector2D(Vector2D... vector) {
    double sumX = 0;
    double sumY = 0;
    for (Vector2D v : vector) {
      sumX += v.x;
      sumY += v.y;
    }
    this.x = sumX;
    this.y = sumY;
  }

  public int getXInt() {
    return (int) Math.round(x);
  }

  public int getYInt() {
    return (int) Math.round(y);
  }

  public Vector2D add(Vector2D other) {
    return new Vector2D(x + other.x, y + other.y);
  }

  public Vector2D substract(Vector2D other) {
    return new Vector2D(x - other.x, y - other.y);
  }

  public double abs() {
    return Math.sqrt(Math.pow(x, 2) + Math.pow(y, 2));
  }

  public double omega() {
    return Math.atan2(y, x);
  }

  public Vector2D rotate(Vector2D center, double angle) {
    double dx = x - center.x;
    double dy = y - center.y;

    double newX = dx * Math.cos(angle) - dy * Math.sin(angle);
    double newY = dx * Math.sin(angle) + dy * Math.cos(angle);

    return new Vector2D(newX + center.x, newY + center.y);
  }

  public Vector2D rotate(double angle) {
    double newX = x * Math.cos(angle) - y * Math.sin(angle);
    double newY = x * Math.sin(angle) + y * Math.cos(angle);

    return new Vector2D(newX, newY);
  }

  public Vector2D multiply(double scalar) {
    return new Vector2D(x * scalar, y * scalar);
  }

  public Point toPoint() {
    return new Point(getXInt(), getYInt());
  }

  public static Vector2D rotateVector(Vector2D p, double angle) {
    double x = p.x * Math.cos(angle) - p.y * Math.sin(angle);
    double y = p.x * Math.sin(angle) + p.y * Math.cos(angle);

    return new Vector2D(x, y);
  }

  public static Vector2D addVectors(Vector2D a, Vector2D b) {
    return new Vector2D(a.x + b.x, a.y + b.y);
  }

  public static Vector2D substractVectors(Vector2D a, Vector2D b) {
    return new Vector2D(a.x - b.x, a.y - b.y);
  }

  public static Vector2D subtractVectors(Vector2D a, Vector2D b) {
    return new Vector2D(a.x - b.x, a.y - b.y);
  }

  public static Vector2D multiplyWithScalar(Vector2D a, double scalar) {
    return new Vector2D(a.x * scalar, a.y * scalar);
  }
}
