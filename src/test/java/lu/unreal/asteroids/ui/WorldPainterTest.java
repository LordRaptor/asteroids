package lu.unreal.asteroids.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;

class WorldPainterTest {
    /** A large asteroid across the left edge. */
    private final World world =
            Worlds.with(0, Worlds.ship(640, 450), Worlds.resting(AsteroidSize.LARGE, 5, 450));

    @Test
    void asteroidOnTheEdgeIsDrawnOnBothSides() {
        BufferedImage image = paint(world, 1280, 900);
        assertTrue(anyGreen(image, 0, 100), "left side");
        assertFalse(anyGreen(image, 100, 1180), "middle");
        assertTrue(anyGreen(image, 1180, 1280), "right side");
    }

    @Test
    void wideWindowHasBlackBars() {
        BufferedImage image = paint(world, 1920, 900);
        assertTrue(allBlack(image, 0, 320), "left bar");
        assertTrue(anyGreen(image, 320, 420), "playfield");
        assertTrue(allBlack(image, 1600, 1920), "right bar");
    }

    @Test
    void asteroidOnTheTopEdgeIsAlsoDrawnAtTheBottom() {
        BufferedImage image = paint(Worlds.with(0, Worlds.ship(640, 450),
                Worlds.resting(AsteroidSize.LARGE, 300, 5)), 1280, 900);
        assertTrue(anyGreen(image.getSubimage(0, 0, 1280, 100), 0, 1280), "top");
        assertFalse(anyGreen(image.getSubimage(0, 100, 1280, 700), 0, 1280), "middle");
        assertTrue(anyGreen(image.getSubimage(0, 800, 1280, 100), 0, 1280), "bottom");
    }

    @Test
    void shipIsDrawnAtItsPlace() {
        assertEquals(Color.LIGHT_GRAY.getRGB(), paint(world, 1280, 900).getRGB(640, 450));
    }

    @Test
    void shieldsLookDifferent() {
        Ship starting = Worlds.ship(640, 450);
        int full = coloured(starting);
        Worlds.fly(starting, Controls.IDLE, 150);
        int nearlyOver = coloured(starting);
        assertTrue(nearlyOver > 0 && nearlyOver < full / 3, nearlyOver + " of " + full);

        Ship holding = Worlds.unshieldedShip(640, 450);
        assertEquals(0, coloured(holding));
        Worlds.giveShield(holding);
        assertTrue(coloured(holding) > 3 * full);
        int held = coloured(holding);
        Worlds.fly(holding, Controls.IDLE, 1000);
        assertEquals(held, coloured(holding));
    }

    /** Counts the bluish pixels around the ship, which only shields have. */
    private static int coloured(Ship ship) {
        BufferedImage image = paint(Worlds.with(0, ship), 1280, 900);
        int count = 0;
        for (int x = 615; x < 665; x++) {
            for (int y = 425; y < 475; y++) {
                Color color = new Color(image.getRGB(x, y));
                count += color.getBlue() > color.getRed() + 10 ? 1 : 0;
            }
        }
        return count;
    }

    private static BufferedImage paint(World world, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        new WorldPainter().paint(g, world, width, height);
        g.dispose();
        return image;
    }

    private static boolean allBlack(BufferedImage image, int fromX, int toX) {
        for (int x = fromX; x < toX; x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                if (image.getRGB(x, y) != Color.BLACK.getRGB()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Looks for the colour of large asteroids. The edges of lines are mixed with black. */
    private static boolean anyGreen(BufferedImage image, int fromX, int toX) {
        for (int x = fromX; x < toX; x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                Color color = new Color(image.getRGB(x, y));
                if (color.getGreen() > 60 && color.getRed() == 0 && color.getBlue() == 0) {
                    return true;
                }
            }
        }
        return false;
    }
}
