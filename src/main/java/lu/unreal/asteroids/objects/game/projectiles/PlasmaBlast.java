package lu.unreal.asteroids.objects.game.projectiles;

import java.awt.Color;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.engine.utils.CollisionUtils;
import lu.unreal.asteroids.objects.game.Asteroid;
import lu.unreal.asteroids.objects.interfaces.Projectile;

public class PlasmaBlast implements Projectile {
  private Vector2D position;
  private Vector2D speed;
  private double orientation;
  private double age;
  private final double lifeTime;
  private final int damage;

  public PlasmaBlast(Vector2D initialPosition, Vector2D initialSpeed, double orientation, double lifeTime, int damage) {
    this.position = initialPosition;

    this.orientation = orientation;
    this.speed = Vector2D.addVectors(initialSpeed, new Vector2D(0, 300).rotate(orientation));
    this.lifeTime = lifeTime;
    this.age = 0;
    this.damage = damage;

  }

  @Override
  public void update(long deltaTime, int windowWidth, int windowHeight) {
    double deltaSeconds = deltaTime / 1000.0;

    position.add(Vector2D.multiplyWithScalar(speed, deltaSeconds));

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
    age += deltaSeconds;

  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setColor(Color.YELLOW);
    g2.fillOval(position.getXInt() - 1, position.getYInt() - 1, 3, 3);

  }

  @Override
  public int getZIndex() {
    return 15;
  }

  @Override
  public boolean timedOut() {
    return age > lifeTime;
  }

  @Override
  public int getDamage() {
    return damage;
  }

  @Override
  public boolean collidesWith(Asteroid asteroid) {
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
