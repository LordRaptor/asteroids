package lu.unreal.asteroids.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Taskbar;
import java.awt.Window;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.stream.IntStream;

/** The icon of the game: the ship flies towards an asteroid. Drawn in code, so that every size is sharp. */
final class AppIcon {
    /** Those that Windows, Linux and macOS ask for, also on displays with enlarged text. */
    private static final int[] SIZES = {16, 20, 24, 32, 40, 48, 64, 128, 256};
    /** Below this size, details would only blur the picture. */
    private static final int DETAILS_FROM = 32;
    /** Both drawings use these units, whatever the size of the image. */
    private static final double UNITS = 64;

    private static final Color SPACE = new Color(14, 16, 38);
    /** Keeps the shape visible on a dark taskbar. */
    private static final Color EDGE = new Color(84, 92, 140);
    private static final Color ROCK = new Color(0, 70, 20);
    private static final Color SHIP = new Color(235, 235, 235);
    /** Half a turn and an eighth: the hull points down by itself, and now to the top right. */
    private static final double HEADING = Math.toRadians(225);

    /** Shorter than in the game, so that it stays inside the frame. */
    private static final Path2D FLAME = WorldPainter.polygon(-4.5, -11, 0, -19, 4.5, -11);

    private AppIcon() {
    }

    /** Gives a window the icon, and the dock or taskbar too where Java can do that. Dialogs take it from their window. */
    static void show(Window window) {
        List<Image> images = images();
        window.setIconImages(images);
        if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
            Taskbar.getTaskbar().setIconImage(images.getLast());
        }
    }

    /** Returns the icon in all sizes, the smallest first. */
    static List<Image> images() {
        return IntStream.of(SIZES).<Image>mapToObj(AppIcon::image).toList();
    }

    private static BufferedImage image(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.scale(size / UNITS, size / UNITS);
        paintSpace(g, UNITS / size);
        if (size < DETAILS_FROM) {
            paintSimple(g);
        } else {
            paintDetailed(g);
        }
        g.dispose();
        return image;
    }

    private static void paintSpace(Graphics2D g, double pixel) {
        double line = Math.max(pixel, 1.5);
        g.setColor(EDGE);
        g.fill(new RoundRectangle2D.Double(0, 0, UNITS, UNITS, 16, 16));
        g.setColor(SPACE);
        g.fill(new RoundRectangle2D.Double(line, line, UNITS - 2 * line, UNITS - 2 * line, 14, 14));
    }

    /** Only what fits into 16 pixels, where one pixel is 4 units: a wider ship and a solid asteroid. */
    private static void paintSimple(Graphics2D g) {
        g.setColor(Color.GREEN);
        g.fill(WorldPainter.polygon(44, 6, 54, 6, 59, 12, 56, 20, 50, 25, 42, 22, 39, 13));
        g.setColor(Color.YELLOW);
        g.fill(WorldPainter.polygon(12, 42, 22, 52, 8, 56));
        g.setColor(SHIP);
        g.fill(WorldPainter.polygon(37, 23, 6, 35, 21, 39, 25, 54));
    }

    private static void paintDetailed(Graphics2D g) {
        g.setColor(Color.WHITE);
        for (double[] star : new double[][] {{12, 13}, {25, 8}, {8, 32}, {55, 41}, {45, 54}}) {
            g.fill(new Ellipse2D.Double(star[0] - 0.8, star[1] - 0.8, 1.6, 1.6));
        }
        Path2D asteroid = WorldPainter.polygon(42, 7, 51, 6.5, 57, 13, 54, 18, 56, 24, 48, 28, 40, 25, 36, 16);
        g.setColor(ROCK);
        g.fill(asteroid);
        g.setColor(Color.GREEN);
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(asteroid);
        g.translate(27, 37);
        g.rotate(HEADING);
        g.scale(1.5, 1.5);
        g.setColor(Color.YELLOW);
        g.fill(FLAME);
        g.setColor(SHIP);
        g.fill(WorldPainter.HULL);
    }
}
