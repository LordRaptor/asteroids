package lu.unreal.asteroids.engine.data;

import java.awt.Point;

public class Vector2D {

  public static Vector2D zero() {
    return new Vector2D(0, 0);
  }

  public double x;
  public double y;

  public Vector2D(double x, double y) {
    this.x = x;
    this.y = y;
  }

  public Vector2D(Vector2D... vector) {
    this.x = 0;
    this.y = 0;
    for (Vector2D v : vector) {
      this.x += v.x;
      this.y += v.y;
    }
  }

  public int getXInt() {
    return (int) Math.round(x);
  }

  public int getYInt() {
    return (int) Math.round(y);
  }

  public Vector2D add(Vector2D other) {
    x += other.x;
    y += other.y;

    return this;
  }

  public Vector2D substract(Vector2D other) {
    x -= other.x;
    y -= other.y;

    return this;
  }

  public double abs() {
    return Math.sqrt(Math.pow(x, 2) + Math.pow(y, 2));
  }

  public double omega() {
    return Math.atan2(y, x);
  }

  public Vector2D rotate(Vector2D center, double angle) {
    double newX = x - center.x;
    double newY = y - center.y;

    newX = newX * Math.cos(angle) - newY * Math.sin(angle);
    newY = newX * Math.sin(angle) - newY * Math.cos(angle);

    x = newX + center.x;
    y = newY + center.y;

    return this;
  }

  public Vector2D rotate(double angle) {
    double newX = x * Math.cos(angle) - y * Math.sin(angle);
    double newY = x * Math.sin(angle) + y * Math.cos(angle);

    x = newX;
    y = newY;

    return this;
  }

  public Vector2D multiply(double scalar) {
    x *= scalar;
    y *= scalar;

    return this;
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

  public static Vector2D multiplyWithScalar(Vector2D a, double scalar) {
    return new Vector2D(a).multiply(scalar);
  }
}
