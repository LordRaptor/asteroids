package lu.unreal.asteroids.objects.game;

import java.awt.Color;
import java.awt.Graphics2D;
import java.util.LinkedList;
import java.util.List;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.engine.utils.CollisionUtils;
import lu.unreal.asteroids.objects.game.weapons.BasicBlaster;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.interfaces.Ship;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public class BasicShip implements Ship {
  public enum Rotation {
    LEFT, RIGHT, NONE;
  }

  private static double maxSpeed = 4000;

  private Vector2D position;
  private double orientation;
  private Vector2D speed;
  private boolean engineOn;
  private boolean fireWeapon;
  private boolean shieldOn;
  private int hp;
  private Color color;

  private Vector2D[] hull;
  private Vector2D[] engineFlare;
  private Vector2D gunmount;
  private Rotation rotation;

  private double shieldTimer;

  private Weapon weapon = new BasicBlaster();

  public BasicShip(Vector2D initialPosition) {
    position = initialPosition;
    speed = Vector2D.zero();
    orientation = 0;
    setHp(150);
    initPoints();
    this.color = Color.LIGHT_GRAY;
    this.rotation = Rotation.NONE;
  }

  @Override
  public void update(long deltaTime, int windowWidth, int windowHeight) {
    double deltaSeconds = deltaTime / 1000.0;

    if (engineOn) {
      Vector2D deltaSpeed = Vector2D.rotateVector(new Vector2D(0, 400).multiply(deltaSeconds), orientation);
      // TODO: Limit speed
      if (Vector2D.addVectors(speed, deltaSpeed).abs() <= maxSpeed) {
        speed.add(deltaSpeed);
      }

    }
    switch (rotation) {
      case LEFT:
        orientation = (orientation - 4.0 * deltaSeconds) % (2 * Math.PI);
        break;
      case NONE:
        break;
      case RIGHT:
        orientation = (orientation + 4.0 * deltaSeconds) % (2 * Math.PI);
    }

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
    if (shieldOn && shieldTimer > 3.0) {
      shieldOn = false;
      shieldTimer = 0;
    }
    if (shieldOn) {
      shieldTimer += deltaSeconds;
    }

  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setColor(getColor());

    int[] xPoints = new int[4];
    int[] yPoints = new int[4];

    for (int i = 0; i < 4; i++) {
      Vector2D p = Vector2D.rotateVector(hull[i], orientation);
      p.add(position);

      xPoints[i] = p.getXInt();
      yPoints[i] = p.getYInt();
    }

    g2.fillPolygon(xPoints, yPoints, 4);

    if (engineOn) {
      g2.setColor(Color.YELLOW);
      yPoints = new int[3];
      yPoints = new int[3];

      for (int i = 0; i < 3; i++) {
        Vector2D p = Vector2D.rotateVector(engineFlare[i], orientation);
        p.add(position);

        xPoints[i] = p.getXInt();
        yPoints[i] = p.getYInt();
      }

      g2.fillPolygon(xPoints, yPoints, 3);
    }

    if (shieldOn) {
      g2.setColor(new Color(125, 249, 255));
      g2.drawOval(position.getXInt() - 13, position.getYInt() - 14, 25, 25);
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

    gunmount = new Vector2D(0, 11);
  }

  @Override
  public List<Projectile> getProjectiles() {
    if (fireWeapon) {
      return weapon.fireWeapon(Vector2D.rotateVector(gunmount, getOrientation()).add(getPosition()), getSpeed(), getOrientation());
    }

    return new LinkedList<>();
  }

  public Color getColor() {
    return color;
  }

  public void setColor(Color color) {
    this.color = color;
  }

  @Override
  public int getHp() {
    return hp;
  }

  @Override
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
    return orientation;
  }

  @Override
  public void rotate(Rotation r) {
    this.rotation = r;
  }

  @Override
  public void fireEngine(boolean fireEngine) {
    engineOn = fireEngine;
  }

  @Override
  public void fireWeapon(boolean fire) {
    this.fireWeapon = fire;
  }

  @Override
  public void raiseShield(boolean on) {
    shieldOn = on;
    if (!shieldOn) {
      shieldTimer = 0;
    }
  }

  @Override
  public boolean collidesWith(Asteroid asteroid) {
    if (!shieldOn) {
      //Simple collision check
      double distance = Vector2D.substractVectors(position, asteroid.getPosition()).abs();
      if (distance < asteroid.getSimpleColisionRadius() + 40) {
        Vector2D[] collisionPolygon = asteroid.getColisionPolygon();

        if (CollisionUtils.pointInPolygon(position, collisionPolygon)) {
          return true;
        }

        for (Vector2D hullVertice : hull) {
          Vector2D p = Vector2D.rotateVector(hullVertice, orientation);
          p.add(position);
          if (CollisionUtils.pointInPolygon(p, collisionPolygon)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  @Override
  public void setWeapon(Weapon weapon) {
    this.weapon = weapon;
  }

}
