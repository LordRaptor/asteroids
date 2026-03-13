package lu.unreal.asteroids.objects.game;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.interfaces.GameObject;

public class Asteroid extends AbstractGameObject implements GameObject {
  public enum AsteroidSize {
    HUGE, LARGE, MEDIUM, SMALL, TINY;

    public static AsteroidSize getSmaller(AsteroidSize size) {
      switch (size) {
        case HUGE:
          return LARGE;
        case LARGE:
          return MEDIUM;
        case MEDIUM:
          return SMALL;
        case SMALL:
          return TINY;
        case TINY:
        default:
          return null;
      }
    }
  };

  private static final Random rng = new Random();

  private AsteroidSize size;
  private int hp;
  private int score;

  private double collisionRadius;

  public double getCollisionRadius() {
    return collisionRadius;
  }

  List<Vector2D> points;
  private int[] renderXPoints;
  private int[] renderYPoints;

  public Asteroid(Vector2D position, Vector2D velocity, double omega, AsteroidSize size) {
    super(10, position, velocity, 0, omega);
    this.size = size;
    this.hp = initialHp();
    this.collisionRadius = 0;
    this.score = initialScore();

    int numberOfPoints = 6 + rng.nextInt(11);

    double angle = 0;
    points = new ArrayList<Vector2D>(numberOfPoints);

    for (int i = 0; i < numberOfPoints; i++) {
      angle = angle + (2 * Math.PI / numberOfPoints);
      double radius = getSizeValue() + rng.nextDouble() * (getSizeValue() / 2.0);
      collisionRadius = Math.max(collisionRadius, radius);
      Vector2D point = new Vector2D(radius, 0);
      point = Vector2D.rotateVector(point, angle);

      points.add(point);
    }
    collisionRadius += 10;
    renderXPoints = new int[points.size()];
    renderYPoints = new int[points.size()];
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setColor(getColor());

    int[] xPoints = renderXPoints;
    int[] yPoints = renderYPoints;

    boolean needToWrapX = false;
    boolean needToWrapY = false;

    for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
      Vector2D p = Vector2D.rotateVector(points.get(pointIndex), orientation).add(position);
      xPoints[pointIndex] = p.getXInt();
      yPoints[pointIndex] = p.getYInt();

      if (p.x < 0
          || p.x > windowWidth) {
        needToWrapX = true;
      }

      if (p.y < 0
          || p.y > windowHeight) {
        needToWrapY = true;
      }
    }

    g2.drawPolygon(xPoints, yPoints, xPoints.length);

    if (needToWrapX && !needToWrapY) {
      double cx = position.x < windowWidth / 2 ? windowWidth + position.x : -(windowWidth - position.x);
      Vector2D wrappedCenter = new Vector2D(cx, position.y);
      for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
        Vector2D p = Vector2D.rotateVector(points.get(pointIndex), orientation).add(wrappedCenter);
        xPoints[pointIndex] = p.getXInt();
        yPoints[pointIndex] = p.getYInt();

      }
      g2.drawPolygon(xPoints, yPoints, xPoints.length);
    } else if (!needToWrapX && needToWrapY) {
      for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
        Vector2D center = new Vector2D(position.x, position.y);
        if (center.y < windowHeight / 2) {
          center = new Vector2D(center.x, windowHeight + center.y);
        } else {
          center = new Vector2D(center.x, -(windowHeight - center.y));
        }

        Vector2D p = Vector2D.rotateVector(points.get(pointIndex), orientation).add(center);
        xPoints[pointIndex] = p.getXInt();
        yPoints[pointIndex] = p.getYInt();

      }
      g2.drawPolygon(xPoints, yPoints, xPoints.length);
    } else if (needToWrapX && needToWrapY) {
      for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
        double cx = position.x < windowWidth / 2 ? windowWidth + position.x : -(windowWidth - position.x);
        double cy = position.y < windowHeight / 2 ? windowHeight + position.y : -(windowHeight - position.y);
        Vector2D center = new Vector2D(cx, cy);

        Vector2D p = Vector2D.rotateVector(points.get(pointIndex), orientation).add(center);
        xPoints[pointIndex] = p.getXInt();
        yPoints[pointIndex] = p.getYInt();

      }
      g2.drawPolygon(xPoints, yPoints, xPoints.length);
    }
  }

  public AsteroidSize getSize() {
    return size;
  }

  public int getHp() {
    return hp;
  }

  public void setHp(int hp) {
    this.hp = hp;
  }

  public Vector2D[] getCollisionPolygon() {
    Vector2D[] polygon = new Vector2D[points.size()];

    for (int i = 0; i < points.size(); i++) {
      polygon[i] = Vector2D.rotateVector(points.get(i), orientation).add(position);
    }

    return polygon;
  }

  /** @deprecated Use {@link #getCollisionPolygon()} instead. */
  @Deprecated
  public Vector2D[] getColisionPolygon() {
    return getCollisionPolygon();
  }

  public double getSimpleCollisionRadius() {
    return collisionRadius;
  }

  /** @deprecated Use {@link #getSimpleCollisionRadius()} instead. */
  @Deprecated
  public double getSimpleColisionRadius() {
    return collisionRadius;
  }

  public int getScore() {
    return score;
  }

  public void setScore(int score) {
    this.score = score;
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
      case TINY:
      default:
        return Color.LIGHT_GRAY;
    }
  }

  private int initialHp() {
    switch (size) {
      case HUGE:
        return 150;
      case LARGE:
        return 75;
      case MEDIUM:
        return 40;
      case SMALL:
        return 25;
      case TINY:
      default:
        return 10;
    }
  }

  private int initialScore() {
    switch (size) {
      case HUGE:
        return 50;
      case LARGE:
        return 75;
      case MEDIUM:
        return 100;
      case SMALL:
        return 125;
      case TINY:
      default:
        return 150;
    }
  }

  private double getSizeValue() {
    switch (size) {
      case HUGE:
        return 75;
      case LARGE:
        return 50;
      case MEDIUM:
        return 25;
      case SMALL:
        return 12.5;
      case TINY:
      default:
        return 5;
    }
  }
}
