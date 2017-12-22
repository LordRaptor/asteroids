package lu.unreal.asteroids.objects.game.pickups;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.AbstractGameObject;

public abstract class AbstractPickup extends AbstractGameObject {

  public AbstractPickup() {
    super(15);
  }

  @Override
  public void update(long deltaTime, int fieldWidth, int fieldHeight) {
    double deltaTSeconds = deltaTime / 1000.0;

    position.add(Vector2D.multiplyWithScalar(speed, deltaTSeconds));

    if (position.x < 0) {
      position.x = fieldWidth - position.x;
    } else if (position.x > fieldWidth) {
      position.x = position.x - fieldWidth;
    }

    if (position.y < 0) {
      position.y = fieldHeight - position.y;
    } else if (position.y > fieldHeight) {
      position.y = position.y - fieldHeight;
    }

  }



}
