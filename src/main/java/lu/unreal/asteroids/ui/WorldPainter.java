package lu.unreal.asteroids.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import lu.unreal.asteroids.world.Asteroid;
import lu.unreal.asteroids.world.AsteroidPoints;
import lu.unreal.asteroids.world.AsteroidSize;
import lu.unreal.asteroids.world.Field;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Pickup;
import lu.unreal.asteroids.world.PickupPoints;
import lu.unreal.asteroids.world.PickupType;
import lu.unreal.asteroids.world.Ship;
import lu.unreal.asteroids.world.Shot;
import lu.unreal.asteroids.world.Weapon;
import lu.unreal.asteroids.world.World;

/** Paints a world. The playfield is scaled to the given size but keeps its shape; the rest stays black. */
public final class WorldPainter {
    private static final Color START_SHIELD = new Color(200, 240, 255);
    private static final Color HELD_SHIELD = new Color(100, 180, 255);
    private static final Color HELD_SHIELD_INSIDE = new Color(100, 180, 255, 70);
    private static final Color ARMOUR = new Color(255, 170, 90);
    private static final Color ARMOUR_INSIDE = new Color(150, 85, 40);
    /** How much of the way to the centre armour covers when it is almost broken, and how much more when intact. */
    private static final double THINNEST_ARMOUR = 0.08;
    private static final double MORE_ARMOUR = 0.37;
    private static final Font STATUS_FONT = new Font(Font.DIALOG, Font.PLAIN, 12);
    private static final Font POINTS_FONT = new Font(Font.DIALOG, Font.BOLD, 18);
    /** How long the points for a pickup are shown, in steps of a game at normal speed. */
    private static final int POINTS_STEPS = 60;
    /** Smaller, fainter, shorter and without a colour, so that many of them stay calm and pickups stand out. */
    private static final Font ASTEROID_POINTS_FONT = new Font(Font.DIALOG, Font.BOLD, 13);
    /** They grow in small windows to stay readable, but never to the size of the points for a pickup. */
    private static final double SMALLEST_ASTEROID_POINTS_PIXELS = 9;
    private static final double LARGEST_ASTEROID_POINTS_FONT = 16;
    private static final int ASTEROID_POINTS_ALPHA = 190;
    private static final int ASTEROID_POINTS_STEPS = 45;
    private static final Stroke DASHED = new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10,
            new float[] {3, 3}, 0);
    private static final Stroke HELD_SHIELD_RING = new BasicStroke(2.5f);
    private static final Stroke PICKUP_RING = new BasicStroke(2);
    private static final Stroke PICKUP_ARC = new BasicStroke(2.5f);
    /** The same corners as the hull in the rules. */
    static final Path2D HULL = polygon(0, 10, -6, -10, 0, -6, 6, -10);
    private static final Path2D FLAME = polygon(-5, -12, 0, -25, 5, -12);
    private static final Path2D STARS = stars();

    private boolean asteroidPoints = true;
    private int speed = 1;

    /** Sets whether the points for destroyed asteroids are shown. */
    public void setAsteroidPoints(boolean shown) {
        asteroidPoints = shown;
    }

    /** Sets how many times faster than normal the game runs, so that points can be read for the same time. */
    public void setSpeed(int newSpeed) {
        speed = newSpeed;
    }

    /** Paints the playfield, the objects on it, and the status in its top left corner. */
    public void paint(Graphics2D g, World world, int width, int height) {
        Graphics2D field = paintObjects(g, world, width, height);
        paintStatus(field, world);
        field.dispose();
    }

    /** Paints the playfield and the objects on it, without the status. */
    public void paintField(Graphics2D g, World world, int width, int height) {
        paintObjects(g, world, width, height).dispose();
    }

    /** Returns graphics that draw in units of the playfield, to be disposed by the caller. */
    private Graphics2D paintObjects(Graphics2D g, World world, int width, int height) {
        Graphics2D field = paintBackground(g, width, height);
        if (asteroidPoints) {
            // Below everything else, so that they hide nothing.
            for (AsteroidPoints points : world.recentAsteroidPoints()) {
                double age = (double) (world.steps() - points.step()) / (ASTEROID_POINTS_STEPS * speed);
                if (points.points() > 0 && age < 1) {
                    atEveryEdge(field, points.x(), points.y(), 60, at -> paint(at, points, age));
                }
            }
        }
        for (Asteroid asteroid : world.asteroids()) {
            atEveryEdge(field, asteroid.x(), asteroid.y(), asteroid.outerRadius() + 1, !asteroid.enteringX(),
                    !asteroid.enteringY(), at -> paint(at, asteroid));
        }
        for (Pickup pickup : world.pickups()) {
            atEveryEdge(field, pickup.x(), pickup.y(), 14, at -> paint(at, pickup));
        }
        field.setColor(Color.YELLOW);
        for (Shot shot : world.shots()) {
            atEveryEdge(field, shot.x(), shot.y(), 2, at -> at.fill(circle(0, 0, 1.5)));
        }
        Ship ship = world.ship();
        atEveryEdge(field, ship.x(), ship.y(), 26, at -> paint(at, ship, world.lastControls().thrust()));
        PickupPoints points = world.lastPickupPoints();
        if (points != null && points.points() > 0 && world.steps() - points.step() < POINTS_STEPS * speed) {
            double age = (double) (world.steps() - points.step()) / (POINTS_STEPS * speed);
            atEveryEdge(field, points.x(), points.y(), 60, at -> paint(at, points, age));
        }
        return field;
    }

    /**
     * Paints only the stars, with black around them.
     *
     * @return graphics that draw in units of the playfield, to be disposed by the caller
     */
    static Graphics2D paintBackground(Graphics2D g, int width, int height) {
        Graphics2D field = (Graphics2D) g.create();
        field.setColor(Color.BLACK);
        field.fillRect(0, 0, width, height);
        field.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // Without this, slow objects would move in jumps of whole pixels.
        field.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        double scale = Math.min(width / Field.WIDTH, height / Field.HEIGHT);
        field.translate((width - Field.WIDTH * scale) / 2, (height - Field.HEIGHT * scale) / 2);
        field.scale(scale, scale);
        field.clip(new Rectangle2D.Double(0, 0, Field.WIDTH, Field.HEIGHT));
        field.setColor(Color.WHITE);
        field.fill(STARS);
        return field;
    }

    /** Draws an object at its place, and again on the opposite side wherever it reaches across an edge. */
    private static void atEveryEdge(Graphics2D g, double x, double y, double radius, Consumer<Graphics2D> object) {
        atEveryEdge(g, x, y, radius, true, true, object);
    }

    /** The same, but on the opposite side only along the axes that are stated. */
    private static void atEveryEdge(Graphics2D g, double x, double y, double radius, boolean acrossX, boolean acrossY,
                                    Consumer<Graphics2D> object) {
        int columns = acrossX ? 1 : 0;
        int rows = acrossY ? 1 : 0;
        for (int column = -columns; column <= columns; column++) {
            for (int row = -rows; row <= rows; row++) {
                double centerX = x + column * Field.WIDTH;
                double centerY = y + row * Field.HEIGHT;
                if (centerX + radius > 0 && centerX - radius < Field.WIDTH
                        && centerY + radius > 0 && centerY - radius < Field.HEIGHT) {
                    Graphics2D at = (Graphics2D) g.create();
                    at.translate(centerX, centerY);
                    object.accept(at);
                    at.dispose();
                }
            }
        }
    }

    private static void paint(Graphics2D g, Asteroid asteroid) {
        double[] corners = new double[2 * asteroid.corners()];
        for (int i = 0; i < asteroid.corners(); i++) {
            corners[2 * i] = asteroid.cornerX(i);
            corners[2 * i + 1] = asteroid.cornerY(i);
        }
        Path2D outline = polygon(corners);
        if (asteroid.armoured()) {
            paintArmour(g, outline, asteroid.hitPointShare());
        }
        g.setColor(asteroid.armoured() ? ARMOUR : color(asteroid.size()));
        // In a small window, a line below one pixel would be too dark.
        g.setStroke(new BasicStroke((float) Math.max(1, 1.2 / g.getTransform().getScaleX())));
        g.draw(outline);
    }

    /** Fills a band along the inside of the outline. It gets thinner with every hit. */
    private static void paintArmour(Graphics2D g, Path2D outline, double hitPointShare) {
        Path2D band = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        band.append(outline, false);
        double inside = 1 - THINNEST_ARMOUR - MORE_ARMOUR * hitPointShare;
        band.append(AffineTransform.getScaleInstance(inside, inside).createTransformedShape(outline), false);
        g.setColor(ARMOUR_INSIDE);
        g.fill(band);
    }

    private static Color color(AsteroidSize size) {
        return switch (size) {
            case HUGE -> Color.GRAY;
            case LARGE -> Color.GREEN;
            case MEDIUM -> new Color(130, 130, 255); // pure blue is hard to see on black
            case SMALL -> Color.RED;
            case TINY -> Color.LIGHT_GRAY;
        };
    }

    private static void paint(Graphics2D g, Ship ship, boolean thrust) {
        if (ship.holdsShield()) {
            g.setColor(HELD_SHIELD_INSIDE);
            g.fill(circle(0, 0, 18));
            g.setColor(HELD_SHIELD);
            g.setStroke(HELD_SHIELD_RING);
            g.draw(circle(0, 0, 18));
        }
        if (ship.shielded()) {
            // Runs down like a clock.
            g.setColor(START_SHIELD);
            g.setStroke(DASHED);
            g.draw(new Arc2D.Double(-13, -13, 26, 26, 90, 360 * ship.shieldShareLeft(), Arc2D.OPEN));
        }
        g.rotate(ship.angle());
        g.setColor(Color.LIGHT_GRAY);
        g.fill(HULL);
        if (thrust) {
            g.setColor(Color.YELLOW);
            g.fill(FLAME);
        }
    }

    private static void paint(Graphics2D g, Pickup pickup) {
        Color color = color(pickup.type());
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 180));
        g.setStroke(PICKUP_RING);
        g.draw(circle(0, 0, 12));
        g.setColor(color);
        double cos = Math.cos(pickup.angle());
        double sin = Math.sin(pickup.angle());
        switch (pickup.type()) {
            case DOUBLE -> {
                paintBarrel(g, cos * 3 - sin * 5, sin * 3 + cos * 5, 8);
                paintBarrel(g, -cos * 3 + sin * 5, -sin * 3 - cos * 5, 8);
            }
            case GATLING -> {
                paintBarrel(g, cos * 6, sin * 6, 4);
                paintBarrel(g, -cos * 6, -sin * 6, 4);
                paintBarrel(g, -sin * 6, cos * 6, 4);
                paintBarrel(g, sin * 6, -cos * 6, 4);
            }
            case SPREAD -> {
                paintBarrel(g, cos * 7, sin * 7, 6);
                paintBarrel(g, cos * 5 - sin * 5, sin * 5 + cos * 5, 6);
                paintBarrel(g, cos * 5 + sin * 5, sin * 5 - cos * 5, 6);
            }
            case SHIELD -> {
                g.setColor(new Color(150, 220, 255, 220));
                g.setStroke(PICKUP_ARC);
                g.draw(new Arc2D.Double(-7, -7, 14, 14, Math.toDegrees(pickup.angle()), 270, Arc2D.OPEN));
                g.setColor(new Color(200, 240, 255));
                g.fill(circle(0, 0, 2));
            }
        }
    }

    /** Paints points that rise from where the pickup was, above the ship, and fade. */
    private static void paint(Graphics2D g, PickupPoints points, double age) {
        g.setFont(POINTS_FONT);
        paintPoints(g, points.points(), color(points.type()), 255 * (1 - age * age), -20 - 25 * age);
    }

    /** Paints points that rise a little from the middle of where the asteroid was, and fade. */
    private static void paint(Graphics2D g, AsteroidPoints points, double age) {
        double readable = SMALLEST_ASTEROID_POINTS_PIXELS / g.getTransform().getScaleX();
        g.setFont(ASTEROID_POINTS_FONT.deriveFont((float) Math.clamp(readable, ASTEROID_POINTS_FONT.getSize(),
                LARGEST_ASTEROID_POINTS_FONT)));
        paintPoints(g, points.points(), Color.WHITE, ASTEROID_POINTS_ALPHA * (1 - age * age), 5 - 15 * age);
    }

    private static void paintPoints(Graphics2D g, int points, Color color, double alpha, double y) {
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) alpha));
        String text = "+" + points;
        g.drawString(text, -g.getFontMetrics().stringWidth(text) / 2f, (float) y);
    }

    private static Color color(PickupType type) {
        return switch (type) {
            case DOUBLE -> new Color(0, 200, 255);
            case GATLING -> new Color(255, 90, 90);
            case SPREAD -> new Color(255, 160, 0);
            case SHIELD -> HELD_SHIELD;
        };
    }

    private static void paintBarrel(Graphics2D g, double x, double y, double length) {
        g.fill(new Rectangle2D.Double(x - 2, y - length / 2, 4, length));
    }

    private static void paintStatus(Graphics2D g, World world) {
        Weapon weapon = world.ship().weapon();
        String ammo = weapon.ammo() < 0 ? "\u221e" : String.valueOf(weapon.ammo());
        g.setColor(Color.WHITE);
        g.setFont(STATUS_FONT);
        g.drawString(progress(world), 15, 15);
        g.drawString("Score: " + world.score(), 15, 30);
        int y = 45;
        if (world.mode() == GameMode.LEVELS) {
            g.drawString("Extra ships: " + world.extraShips(), 15, y);
            y += 15;
        }
        g.drawString("Weapon: " + weapon.type().label() + " [" + ammo + "]", 15, y);
    }

    /** How far the player has come: the level, or the time in a survival game. */
    static String progress(World world) {
        int seconds = (int) world.seconds();
        return switch (world.mode()) {
            case LEVELS -> "Level: " + world.level();
            case SURVIVAL -> String.format(Locale.ENGLISH, "Time: %d:%02d", seconds / 60, seconds % 60);
        };
    }

    private static Ellipse2D circle(double x, double y, double radius) {
        return new Ellipse2D.Double(x - radius, y - radius, 2 * radius, 2 * radius);
    }

    /** Builds a closed polygon from x, y, x, y and so on. */
    static Path2D polygon(double... corners) {
        Path2D path = new Path2D.Double();
        path.moveTo(corners[0], corners[1]);
        for (int i = 2; i < corners.length; i += 2) {
            path.lineTo(corners[i], corners[i + 1]);
        }
        path.closePath();
        return path;
    }

    private static Path2D stars() {
        Random random = new Random(1);
        Path2D stars = new Path2D.Double(Path2D.WIND_NON_ZERO);
        for (int i = 0; i < 100; i++) {
            stars.append(circle(random.nextDouble() * Field.WIDTH, random.nextDouble() * Field.HEIGHT, 1.5), false);
        }
        return stars;
    }
}
