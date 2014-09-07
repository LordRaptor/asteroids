package lu.unreal.asteroids.objects.interfaces;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.engine.interfaces.RenderObject;

public interface GameObject extends RenderObject {

    public void update(long deltaTime, int fieldWidth, int fieldHeight);

    public Vector2D getPosition();

    public Vector2D getSpeed();

    public double getOrientation();
}
