package lu.unreal.asteroids.engine.utils;

import java.awt.Polygon;

import lu.unreal.asteroids.engine.data.Vector2D;

public class CollisionUtils {

  public static boolean pointInPolygon(Vector2D point, Vector2D[] polygon) {
    int[] xPoints = new int[polygon.length];
    int[] yPoints = new int[polygon.length];

    for (int i = 0; i < polygon.length; i++) {
      xPoints[i] = polygon[i].getXInt();
      yPoints[i] = polygon[i].getYInt();
    }

    return new Polygon(xPoints, yPoints, polygon.length).contains(point.x, point.y);
  }

}
