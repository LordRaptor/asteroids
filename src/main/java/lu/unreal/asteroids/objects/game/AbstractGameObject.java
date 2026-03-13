package lu.unreal.asteroids.objects.game;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.interfaces.GameObject;

public abstract class AbstractGameObject implements GameObject{

  protected final int zIndex ;
  protected Vector2D position = Vector2D.zero();
  protected Vector2D velocity = Vector2D.zero();
  protected double orientation;
  protected double omega;

  public AbstractGameObject(int zIndex, Vector2D position, Vector2D speed, double orientation, double omega) {
    this.zIndex = zIndex;
    this.position = position;
    this.velocity = speed;
    this.orientation = orientation;
    this.omega = omega;
  }

  @Override
  public final int getZIndex() {
    return zIndex;
  }

  @Override
  public final Vector2D getPosition() {
    return new Vector2D(position);
  }

  @Override
  public final Vector2D getVelocity() {
    return new Vector2D(velocity);
  }

  @Override
  public final double getOrientation() {
    return orientation;
  }

  @Override
  public void update(long deltaTime, int fieldWidth, int fieldHeight) {
    double deltaTSeconds = deltaTime / 1000.0;

    position = position.add(Vector2D.multiplyWithScalar(velocity, deltaTSeconds));

    double px = position.x;
    double py = position.y;
    if (px < 0) {
      px = fieldWidth + px;
    } else if (px > fieldWidth) {
      px = px - fieldWidth;
    }

    if (py < 0) {
      py = fieldHeight + py;
    } else if (py > fieldHeight) {
      py = py - fieldHeight;
    }
    position = new Vector2D(px, py);

    orientation = (orientation + omega * deltaTSeconds) % (2 * Math.PI);
  }

}
