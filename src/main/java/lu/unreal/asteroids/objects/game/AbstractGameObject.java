package lu.unreal.asteroids.objects.game;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.interfaces.GameObject;

public abstract class AbstractGameObject implements GameObject{

  protected final int zIndex ;
  protected Vector2D position = Vector2D.zero();
  protected Vector2D speed = Vector2D.zero();
  protected double orientation;

  public AbstractGameObject(int zIndex) {
    this.zIndex = zIndex;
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
  public final Vector2D getSpeed() {
    return new Vector2D(speed);
  }

  @Override
  public final double getOrientation() {
    return orientation;
  }

}
