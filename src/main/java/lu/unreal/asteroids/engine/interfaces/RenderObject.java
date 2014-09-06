package lu.unreal.asteroids.engine.interfaces;

import java.awt.Graphics2D;

public interface RenderObject {

    public String getId();

    public void render(Graphics2D g2, int windowWidth, int windowHeight);

    public int getZIndex();

}
