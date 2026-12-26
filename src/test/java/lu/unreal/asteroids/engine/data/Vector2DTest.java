package lu.unreal.asteroids.engine.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class Vector2DTest {

  private static final double EPSILON = 1e-9;

  @Test
  void addsAndSubtracts() {
    Vector2D a = new Vector2D(1, 2);
    Vector2D b = new Vector2D(3, -5);

    assertVector(4, -3, a.add(b));
    assertVector(-2, 7, a.substract(b));
  }

  @Test
  void rotatesAroundTheOrigin() {
    assertVector(0, 2, new Vector2D(2, 0).rotate(Math.PI / 2));
  }

  @Test
  void rotatesAroundAnotherPoint() {
    assertVector(1, 3, new Vector2D(3, 1).rotate(new Vector2D(1, 1), Math.PI / 2));
  }

  @Test
  void knowsItsLengthAndDirection() {
    assertEquals(5, new Vector2D(3, 4).abs(), EPSILON);
    assertEquals(Math.PI / 2, new Vector2D(0, 4).omega(), EPSILON);
  }

  private static void assertVector(double x, double y, Vector2D actual) {
    assertEquals(x, actual.x, EPSILON);
    assertEquals(y, actual.y, EPSILON);
  }
}
