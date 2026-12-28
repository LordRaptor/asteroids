package lu.unreal.asteroids.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.PickupType;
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
    void enteringAsteroidIsDrawnOnlyWhereItEnters() {
        World outside = Worlds.with(0, Worlds.ship(640, 450), Worlds.entering(AsteroidSize.LARGE, 450, 60, 0));
        assertFalse(anyGreen(paint(outside, 1280, 900), 0, 1280), "not visible yet");
        World entering = Worlds.with(0, Worlds.ship(640, 450), Worlds.entering(AsteroidSize.LARGE, 450, 60, 60));
        assertTrue(anyGreen(paint(entering, 1280, 900), 0, 100), "left side");
        assertFalse(anyGreen(paint(entering, 1280, 900), 100, 1280), "everywhere else");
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

    @Test
    void armourIsFilledAndGetsThinner() {
        int intact = brown(0);
        int damaged = brown(300);
        int nearlyBroken = brown(599);
        assertTrue(intact > damaged && damaged > nearlyBroken && nearlyBroken > 500,
                intact + ", " + damaged + ", " + nearlyBroken);
        checkContrast("armoured", 410, Worlds.with(0, Worlds.ship(100, 100), Worlds.armoured(640, 450, 599)));
    }

    /** Counts the pixels in the colours of armour. */
    private static int brown(int damage) {
        BufferedImage image = paint(Worlds.with(0, Worlds.ship(100, 100), Worlds.armoured(640, 450, damage)),
                1280, 900);
        int count = 0;
        for (int x = 540; x < 740; x++) {
            for (int y = 350; y < 550; y++) {
                Color color = new Color(image.getRGB(x, y));
                count += color.getRed() > color.getBlue() + 50 ? 1 : 0;
            }
        }
        return count;
    }

    @Test
    void pointsForAPickupAreShownForAMoment() {
        assertTrue(redAboveTheShip(500, 0) > 50);
        assertTrue(redAboveTheShip(500, 30) > 50);
        assertEquals(0, redAboveTheShip(500, 60));
        assertEquals(0, redAboveTheShip(0, 0));
    }

    /** Counts the pixels in the colour of a gatling gun above a ship that took one some steps ago. */
    private static int redAboveTheShip(int points, int steps) {
        BufferedImage image = paint(Worlds.afterPickup(PickupType.GATLING, 640, 450, points, steps), 1280, 900);
        int count = 0;
        for (int x = 610; x < 670; x++) {
            for (int y = 390; y < 431; y++) {
                Color color = new Color(image.getRGB(x, y));
                count += color.getRed() > color.getBlue() + 50 ? 1 : 0;
            }
        }
        return count;
    }

    @Test
    void pointsForAsteroidsAreShownForAMoment() {
        WorldPainter painter = new WorldPainter();
        World world = Worlds.afterDestroying(500, 0, 300, 300, 600, 300);
        assertTrue(litAround(painter, world, 300) > 30);
        assertTrue(litAround(painter, world, 600) > 30, "both at once");
        assertTrue(litAround(painter, Worlds.afterDestroying(500, 20, 300, 300), 300) > 30);
        assertEquals(0, litAround(painter, Worlds.afterDestroying(500, 60, 300, 300), 300));
        assertEquals(0, litAround(painter, Worlds.afterDestroying(0, 0, 300, 300), 300));
        painter.setAsteroidPoints(false);
        assertEquals(0, litAround(painter, world, 300));
    }

    @Test
    void fasterGamesShowPointsForMoreSteps() {
        WorldPainter painter = new WorldPainter();
        painter.setSpeed(16);
        assertTrue(litAround(painter, Worlds.afterDestroying(500, 16 * 20, 300, 300), 300) > 30);
        assertEquals(0, litAround(painter, Worlds.afterDestroying(500, 16 * 60, 300, 300), 300));
    }

    /** Counts the pixels around (x, 300) that differ from a playfield on which nothing was destroyed. */
    private static int litAround(WorldPainter painter, World world, int x) {
        BufferedImage image = paint(painter, world, 1280, 900);
        BufferedImage empty = paint(painter, Worlds.afterDestroying(500, 0), 1280, 900);
        int count = 0;
        for (int column = x - 40; column < x + 40; column++) {
            for (int row = 260; row < 340; row++) {
                count += image.getRGB(column, row) == empty.getRGB(column, row) ? 0 : 1;
            }
        }
        return count;
    }

    /** Thin lines need at least the contrast that small text needs: 4.5 to 1. */
    @Test
    void everythingStandsOutFromTheBackground() {
        for (int width : new int[] {1280, 820, 410}) {
            for (AsteroidSize size : AsteroidSize.values()) {
                checkContrast(size + " at " + width, width,
                        Worlds.with(0, Worlds.ship(100, 100), Worlds.resting(size, 640, 450)));
            }
            for (PickupType type : PickupType.values()) {
                checkContrast(type + " at " + width, width,
                        Worlds.withPickup(Worlds.ship(100, 100), Worlds.pickup(type, 640, 450)));
            }
        }
    }

    private static void checkContrast(String name, int width, World world) {
        BufferedImage empty = paint(Worlds.with(0, Worlds.ship(100, 100)), width, width * 900 / 1280);
        double contrast = contrast(paint(world, width, width * 900 / 1280), empty);
        assertTrue(contrast >= 4.5, name + ": " + contrast);
    }

    /** The contrast between black and the brightest pixel that differs from the empty playfield, as in WCAG. */
    private static double contrast(BufferedImage image, BufferedImage empty) {
        double brightest = 0;
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                if (image.getRGB(x, y) != empty.getRGB(x, y)) {
                    Color color = new Color(image.getRGB(x, y));
                    brightest = Math.max(brightest, 0.2126 * linear(color.getRed())
                            + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue()));
                }
            }
        }
        return (brightest + 0.05) / 0.05;
    }

    private static double linear(int value) {
        double share = value / 255.0;
        return share <= 0.04045 ? share / 12.92 : Math.pow((share + 0.055) / 1.055, 2.4);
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
        return paint(new WorldPainter(), world, width, height);
    }

    private static BufferedImage paint(WorldPainter painter, World world, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        painter.paint(g, world, width, height);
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
