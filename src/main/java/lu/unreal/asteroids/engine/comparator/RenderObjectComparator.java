package lu.unreal.asteroids.engine.comparator;

import java.util.Comparator;

import lu.unreal.asteroids.engine.interfaces.RenderObject;

public class RenderObjectComparator implements Comparator<RenderObject> {

    @Override
    public int compare(RenderObject o1, RenderObject o2) {
	return Integer.compare(o1.getZIndex(), o2.getZIndex());
    }

}
