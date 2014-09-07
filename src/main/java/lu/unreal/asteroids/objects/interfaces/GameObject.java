package lu.unreal.asteroids.objects.interfaces;

import lu.unreal.asteroids.engine.interfaces.RenderObject;

public interface GameObject extends RenderObject {

    public void update(int fieldWidth, int fieldHeight);
}
