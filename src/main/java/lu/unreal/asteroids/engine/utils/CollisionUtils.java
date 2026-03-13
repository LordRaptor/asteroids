package lu.unreal.asteroids.engine.utils;

import lu.unreal.asteroids.engine.data.Vector2D;

public class CollisionUtils {

  public static boolean pointInPolygon(Vector2D point, Vector2D[] polygon) {
    int n = polygon.length;
    boolean inside = false;
    double px = point.x;
    double py = point.y;
    for (int i = 0, j = n - 1; i < n; j = i++) {
      double xi = polygon[i].x, yi = polygon[i].y;
      double xj = polygon[j].x, yj = polygon[j].y;
      if (((yi > py) != (yj > py)) && (px < (xj - xi) * (py - yi) / (yj - yi) + xi)) {
        inside = !inside;
      }
    }
    return inside;
  }

}
