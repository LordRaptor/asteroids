package lu.unreal.asteroids.objects.game.projectiles;

import java.awt.Color;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.engine.utils.CollisionUtils;
import lu.unreal.asteroids.objects.game.AbstractGameObject;
import lu.unreal.asteroids.objects.game.Asteroid;
import lu.unreal.asteroids.objects.interfaces.Projectile;

public class PlasmaBlast extends AbstractGameObject implements Projectile {
  private double age;
  private final double lifeTime;
  private final int damage;

  public PlasmaBlast(Vector2D initialPosition, Vector2D initialVelocity, double orientation, double lifeTime, int damage) {
    super(15, initialPosition, Vector2D.addVectors(initialVelocity, new Vector2D(0, 300).rotate(orientation)), orientation, 0);
    this.lifeTime = lifeTime;
    this.age = 0;
    this.damage = damage;

  }

  @Override
  public void update(long deltaTime, int windowWidth, int windowHeight) {
    double deltaSeconds = deltaTime / 1000.0;

    position = position.add(Vector2D.multiplyWithScalar(velocity, deltaSeconds));

    double px = position.x;
    double py = position.y;
    if (px < 0) {
      px = windowWidth + px;
    } else if (px > windowWidth) {
      px = px - windowWidth;
    }

    if (py < 0) {
      py = windowHeight + py;
    } else if (py > windowHeight) {
      py = py - windowHeight;
    }
    position = new Vector2D(px, py);
    age += deltaSeconds;

  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setColor(Color.YELLOW);
    g2.fillOval(position.getXInt() - 1, position.getYInt() - 1, 3, 3);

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
    if (distance < asteroid.getSimpleCollisionRadius()) {
      Vector2D[] collisionPolygon = asteroid.getCollisionPolygon();

      return CollisionUtils.pointInPolygon(position, collisionPolygon);
    }
    return false;
  }

}
