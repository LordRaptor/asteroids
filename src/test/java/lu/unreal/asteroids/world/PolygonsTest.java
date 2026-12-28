package lu.unreal.asteroids.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PolygonsTest {
    private static final double[] SQUARE_X = {-5, 5, 5, -5};
    private static final double[] SQUARE_Y = {-5, -5, 5, 5};

    @Test
    void containsPointsInsideOnly() {
        assertTrue(Polygons.contains(SQUARE_X, SQUARE_Y, 4, -4));
        assertFalse(Polygons.contains(SQUARE_X, SQUARE_Y, 6, 0));
        assertFalse(Polygons.contains(SQUARE_X, SQUARE_Y, 0, -6));
    }

    @Test
    void fastPathHitsSmallSquare() {
        assertEquals(0.45, Polygons.firstHit(SQUARE_X, SQUARE_Y, -50, 0, 50, 0), 1e-12);
        assertEquals(Double.NaN, Polygons.firstHit(SQUARE_X, SQUARE_Y, -50, 9, 50, 9));
        assertEquals(0, Polygons.firstHit(SQUARE_X, SQUARE_Y, 0, 0, 50, 0));
    }

    @Test
    void pathThatEndsBeforeTheSquareMisses() {
        assertEquals(Double.NaN, Polygons.firstHit(SQUARE_X, SQUARE_Y, -50, 0, -6, 0));
        assertEquals(Double.NaN, Polygons.firstHit(SQUARE_X, SQUARE_Y, -50, 0, -50, 0));
    }

    @Test
    void touchFindsCrossingWithoutAnyVertexInside() {
        double[] wideX = {-50, 50, 50, -50};
        double[] wideY = {-1, -1, 1, 1};
        double[] tallX = {-1, 1, 1, -1};
        double[] tallY = {-50, -50, 50, 50};
        assertTouch(true, wideX, wideY, tallX, tallY);
        assertTouch(false, wideX, wideY, shifted(tallX, 100), tallY);
        assertTouch(true, SQUARE_X, SQUARE_Y, new double[] {-1, 1, 0}, new double[] {-1, -1, 1});
    }

    @Test
    void touchCountsASharedBorder() {
        assertTouch(true, SQUARE_X, SQUARE_Y, shifted(SQUARE_X, 10), SQUARE_Y);
        // On one line, but apart.
        assertTouch(false, SQUARE_X, SQUARE_Y, shifted(SQUARE_X, 10.5), SQUARE_Y);
    }

    private static void assertTouch(boolean expected, double[] axs, double[] ays, double[] bxs, double[] bys) {
        assertEquals(expected, Polygons.touch(axs, ays, bxs, bys));
        assertEquals(expected, Polygons.touch(bxs, bys, axs, ays));
    }

    private static double[] shifted(double[] values, double by) {
        double[] result = values.clone();
        for (int i = 0; i < result.length; i++) {
            result[i] += by;
        }
        return result;
    }

    @Test
    void linesCrossOnlyWhereBothAre() {
        assertEquals(0.25, Polygons.crossing(0, 0, 8, 0, 2, -1, 0, 2), 1e-12);
        assertEquals(Double.NaN, Polygons.crossing(0, 0, 8, 0, 9, -1, 0, 2));
        assertEquals(Double.NaN, Polygons.crossing(0, 0, 8, 0, 2, 1, 0, 2));
        assertEquals(Double.NaN, Polygons.crossing(0, 0, 8, 0, 0, 1, 8, 0));
    }
}
