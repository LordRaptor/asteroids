package lu.unreal.asteroids.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FieldTest {
    @Test
    void shortestWayCrossesTheEdge() {
        assertEquals(20, Field.deltaX(1270, 10));
        assertEquals(-20, Field.deltaX(10, 1270));
        assertEquals(15, Field.deltaY(890, 5));
        assertEquals(-15, Field.deltaY(5, 890));
        assertEquals(300, Field.deltaX(100, 400));
    }

    @Test
    void wrapsBothWays() {
        assertEquals(1275, Field.wrapX(-5));
        assertEquals(0, Field.wrapX(1280));
        assertEquals(5, Field.wrapY(905));
        assertEquals(895, Field.wrapY(-5));
        assertEquals(640, Field.wrapX(640));
    }

    @Test
    void tinyNegativePositionStaysBelowTheUpperLimit() {
        // -1e-20 + 1280 rounds to 1280, which is already outside.
        assertEquals(0, Field.wrapX(-1e-20));
        assertEquals(0, Field.wrapY(-1e-20));
        assertEquals(0, Field.wrapAngle(-1e-20));
    }
}
