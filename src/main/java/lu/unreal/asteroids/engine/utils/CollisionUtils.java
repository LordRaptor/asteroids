package lu.unreal.asteroids.engine.utils;

import lu.unreal.asteroids.engine.data.Vector2D;

public class CollisionUtils {

    public static boolean pointInPolygon(Vector2D point, Vector2D[] polygon) {
	boolean oddNodes = false;

	int j = polygon.length - 1;
	for (int i = 0; i < polygon.length - 1; i++) {
	    if ((polygon[i].y < point.y && polygon[j].y >= point.y
		    || polygon[j].y < point.y && polygon[i].y >= point.y)
		    && (polygon[i].x <= point.x || polygon[j].x <= point.x)) {
		oddNodes ^= (polygon[i].x + (point.y - polygon[i].y) / (polygon[j].y - polygon[i].y) * (polygon[j].x - polygon[i].x) < point.x);
	    }
	    j = i;
	}

	return oddNodes;
    }

}
