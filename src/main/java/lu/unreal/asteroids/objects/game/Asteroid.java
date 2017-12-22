package lu.unreal.asteroids.objects.game;

import java.awt.Color;
import java.awt.Graphics2D;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.interfaces.GameObject;

public class Asteroid implements GameObject {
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

  private static final Random rng = new SecureRandom();

  private final int zIndex = 10;
  private AsteroidSize size;
  private Vector2D position;
  private Vector2D speed;
  private double omega;
  private double orientation;
  private int hp;
  private int score;

  private double collisionRadius;

  List<Vector2D> points;

  public Asteroid(Vector2D position, Vector2D speed, double omega, AsteroidSize size) {
    this.size = size;
    this.hp = initialHp();
    this.omega = omega;
    this.position = position;
    this.speed = speed;
    this.orientation = 0;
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
  }

  @Override
  public void update(long deltaTime, int windowWidth, int windowHeight) {
    double deltaTSeconds = deltaTime / 1000.0;

    position.add(Vector2D.multiplyWithScalar(speed, deltaTSeconds));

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

    orientation = (orientation + omega * deltaTSeconds) % (2 * Math.PI);
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setColor(getColor());

    int[] xPoints = new int[points.size()];
    int[] yPoints = new int[points.size()];

    boolean needToWrapX = false;
    boolean needToWrapY = false;

    for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
      Vector2D p = Vector2D.rotateVector(points.get(pointIndex), orientation);
      p.add(position);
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
      for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
        Vector2D center = new Vector2D(position.x, position.y);
        if (center.x < windowWidth / 2) {
          center.x = windowWidth + center.x;
        } else {
          center.x = -(windowWidth - center.x);
        }

        Vector2D p = Vector2D.rotateVector(points.get(pointIndex), orientation);
        p.add(center);
        xPoints[pointIndex] = p.getXInt();
        yPoints[pointIndex] = p.getYInt();

      }
      g2.drawPolygon(xPoints, yPoints, xPoints.length);
    } else if (!needToWrapX && needToWrapY) {
      for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
        Vector2D center = new Vector2D(position.x, position.y);
        if (center.y < windowHeight / 2) {
          center.y = windowHeight + center.y;
        } else {
          center.y = -(windowHeight - center.y);
        }

        Vector2D p = Vector2D.rotateVector(points.get(pointIndex), orientation);
        p.add(center);
        xPoints[pointIndex] = p.getXInt();
        yPoints[pointIndex] = p.getYInt();

      }
      g2.drawPolygon(xPoints, yPoints, xPoints.length);
    } else if (needToWrapX && needToWrapY) {
      for (int pointIndex = 0; pointIndex < points.size(); pointIndex++) {
        Vector2D center = new Vector2D(position.x, position.y);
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

        Vector2D p = Vector2D.rotateVector(points.get(pointIndex), orientation);
        p.add(center);
        xPoints[pointIndex] = p.getXInt();
        yPoints[pointIndex] = p.getYInt();

      }
      g2.drawPolygon(xPoints, yPoints, xPoints.length);
    }
  }

  @Override
  public int getZIndex() {
    return zIndex;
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
    return 0;
  }

  public Vector2D[] getColisionPolygon() {
    Vector2D[] polygon = new Vector2D[points.size()];

    for (int i = 0; i < points.size(); i++) {
      Vector2D p = Vector2D.rotateVector(points.get(i), orientation);
      p.add(position);
      polygon[i] = p;
    }

    return polygon;
  }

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
