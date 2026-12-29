package lu.unreal.asteroids.ui.training;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.TrainingSettings;

/**
 * Shows the test score of every player and how training went on average. Pointing at it shows the values of a player,
 * and a click or the Left and Right keys select one. With more generations than pixels, a line shows the average of
 * each column of pixels, and a pale band its lowest to highest value. A generation between two gaps in the history is a
 * dot.
 *
 * <p>Generations have their place by their number. A run with PPO keeps many players at first and fewer later, so those
 * stand side by side: otherwise the first ones, where most happens, would share a few pixels.
 */
@SuppressWarnings("serial") // never serialized
public final class ProgressChart extends JComponent {
    private static final int TOP = 46;
    private static final int BOTTOM = 40;
    private static final int RIGHT = 16;
    private static final int NONE = -1;
    private static final BasicStroke THIN = new BasicStroke(1);
    private static final BasicStroke LINE = new BasicStroke(2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

    /** The numbers of the generations or rounds. A damaged history can have gaps. */
    private int[] numbers = new int[64];
    private double[] testScores = new double[64];
    private double[] averages = new double[64];
    private int count;
    private double highest;
    // These are positions in the arrays.
    private int champion = NONE;
    private int selected = NONE;
    private int pointed = NONE;
    private IntConsumer onSelect = _ -> { };
    private String bestLabel = "Best so far";
    private String fitnessLabel = "Average fitness";
    private final String testLabel;
    /** "Generation" or "Round". */
    private final String unit;
    /** Whether players stand side by side, whatever their numbers are. */
    private final boolean sideBySide;

    /** @param settings those of the run */
    ProgressChart(TrainingSettings settings) {
        sideBySide = settings.method() == Method.PPO;
        unit = sideBySide ? "Round" : "Generation";
        testLabel = sideBySide ? "Test score (" + settings.testGames() + " games)" : "Test score";
        if (sideBySide) {
            fitnessLabel = "Points per minute in training";
        }
        setFont(Look.font(Font.PLAIN, 12));
        setPreferredSize(new Dimension(440, 300));
        setFocusable(true);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if (e.getButton() == MouseEvent.BUTTON1 && count > 0) {
                    choose(nearest(e.getX()));
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                point(count > 0 ? nearest(e.getX()) : NONE);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                mouseMoved(e);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                point(NONE);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
        bind("LEFT", -1);
        bind("RIGHT", 1);
    }

    /** Says that the test games start at level 1, for runs whose training games also start later. */
    void showThatTestsStartAtLevel1() {
        bestLabel = "Best from level 1";
        repaint();
    }

    /** Says that the fitness is not points, for runs in which the hit rate counts. */
    void showThatHitRateCounts() {
        fitnessLabel = "Average fitness \u00D7 hits";
        repaint();
    }

    /** What the star means. */
    String bestLabel() {
        return bestLabel;
    }

    /** What the average fitness is called. */
    String fitnessLabel() {
        return fitnessLabel;
    }

    private void bind(String key, int by) {
        getInputMap().put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                moveSelection(by);
            }
        });
    }

    /** Replaces all players. They are in the order of their numbers. */
    public void setHistory(List<? extends PlayerRecord> history) {
        count = 0;
        highest = 0;
        champion = NONE;
        selected = NONE;
        pointed = NONE;
        history.forEach(this::add);
        repaint();
    }

    /** Adds the next player. */
    public void add(PlayerRecord record) {
        if (count == testScores.length) {
            numbers = Arrays.copyOf(numbers, 2 * count);
            testScores = Arrays.copyOf(testScores, 2 * count);
            averages = Arrays.copyOf(averages, 2 * count);
        }
        numbers[count] = record.number();
        testScores[count] = record.testScore();
        averages[count] = record.trainingAverage();
        highest = Math.max(highest, record.testScore());
        if (!Double.isNaN(record.trainingAverage())) {
            highest = Math.max(highest, record.trainingAverage());
        }
        if (champion == NONE || record.testScore() > testScores[champion]) {
            champion = count;
        }
        count++;
        repaint();
    }

    /** Marks a generation, without telling the listener. */
    public void setSelected(int generation) {
        selected = Math.max(NONE, Arrays.binarySearch(numbers, 0, count, generation));
        repaint();
    }

    /** Sets who hears about a generation that the user selects. */
    public void onSelect(IntConsumer listener) {
        onSelect = listener;
    }

    int selected() {
        return selected == NONE ? NONE : numbers[selected];
    }

    int champion() {
        return champion == NONE ? NONE : numbers[champion];
    }

    void moveSelection(int by) {
        if (count > 0) {
            choose(selected == NONE ? count - 1 : Math.clamp(selected + by, 0, count - 1));
        }
    }

    private void choose(int position) {
        selected = position;
        repaint();
        onSelect.accept(numbers[position]);
    }

    private void point(int position) {
        if (position != pointed) {
            pointed = position;
            repaint();
        }
    }

    /** Returns the position of the generation that is nearest to a place on the screen. */
    private int nearest(int x) {
        double generation = generations(valueAxisWidth()).value(x);
        if (sideBySide) {
            return Math.clamp(Math.round(generation), 0, count - 1);
        }
        int found = Arrays.binarySearch(numbers, 0, count, (int) Math.floor(generation));
        int before = Math.clamp(found >= 0 ? found : -found - 2, 0, count - 1);
        int after = Math.min(before + 1, count - 1);
        return numbers[after] - generation < generation - numbers[before] ? after : before;
    }

    double xOf(int number) {
        return generations(valueAxisWidth()).position(
                sideBySide ? Arrays.binarySearch(numbers, 0, count, number) : number);
    }

    /** Where a player stands on the axis. */
    private int place(int position) {
        return sideBySide ? position : numbers[position];
    }

    private boolean gapBefore(int position) {
        return position > 0 && place(position) > place(position - 1) + 1;
    }

    double yOf(double value) {
        return values().position(value);
    }

    // Painting

    private ChartScale values() {
        double bottom = Math.max(TOP + 1, getHeight() - BOTTOM);
        double top = highest > 0 ? highest : 10;
        double step = ChartScale.step(top, (int) (bottom - TOP) / 36);
        return new ChartScale(Math.ceil(top / step - 1e-9) * step, bottom, TOP);
    }

    private double valueStep(ChartScale values) {
        return ChartScale.step(values.highest(), (int) (values.start() - values.end()) / 36);
    }

    private ChartScale generations(int left) {
        return new ChartScale(count == 0 ? 1 : Math.max(1, place(count - 1)), left, Math.max(left + 1, getWidth() - RIGHT));
    }

    private int valueAxisWidth() {
        return getFontMetrics(getFont()).stringWidth(tick(values().highest(), values().highest())) + 18;
    }

    private static String tick(double value, double highest) {
        if (highest >= 10 || value == 0) {
            return Look.number(value);
        }
        return String.valueOf((float) value);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Look.smooth(graphics);
        g.setColor(Look.BACKGROUND);
        g.fillRect(0, 0, getWidth(), getHeight());
        if (getWidth() >= 120 && getHeight() >= TOP + BOTTOM + 20) {
            g.setFont(getFont());
            ChartScale x = generations(valueAxisWidth());
            ChartScale y = values();
            paintLegend(g, getWidth() < 360 ? 8 : (int) x.start());
            paintAxes(g, x, y);
            if (count == 0) {
                paintCentered(g, sideBySide ? "No player is tested yet" : "No generation is finished yet",
                        (x.start() + x.end()) / 2, (TOP + y.start()) / 2);
            } else {
                paintSeries(g, averages, Look.AVERAGE_FITNESS, x, y);
                paintSeries(g, testScores, Look.TEST_SCORE, x, y);
                paintChampion(g, x, y);
                paintSelection(g, x, y);
                paintPointed(g, x, y);
            }
        }
        g.dispose();
    }

    private void paintLegend(Graphics2D g, int left) {
        FontMetrics metrics = g.getFontMetrics();
        int x = left;
        x = paintKey(g, testLabel, Look.TEST_SCORE, x, metrics);
        boolean fits = x + 20 + metrics.stringWidth(fitnessLabel) <= getWidth();
        x = paintKey(g, fits || !sideBySide ? fitnessLabel : "Points/min", Look.AVERAGE_FITNESS, x, metrics);
        if (x + 16 + metrics.stringWidth(bestLabel) <= getWidth()) {
            paintStar(g, x + 6, 14, 6);
            g.setColor(Look.MUTED);
            g.drawString(bestLabel, x + 17, 18);
        }
    }

    private static int paintKey(Graphics2D g, String name, Color color, int x, FontMetrics metrics) {
        g.setColor(color);
        g.setStroke(LINE);
        g.draw(new Line2D.Double(x, 14, x + 14, 14));
        g.setColor(Look.MUTED);
        g.drawString(name, x + 20, 18);
        return x + 20 + metrics.stringWidth(name) + 18;
    }

    private void paintAxes(Graphics2D g, ChartScale x, ChartScale y) {
        FontMetrics metrics = g.getFontMetrics();
        g.setStroke(THIN);
        double step = valueStep(y);
        for (int i = 0; i * step <= y.highest() * (1 + 1e-9); i++) {
            double at = Math.round(y.position(i * step)) + 0.5;
            g.setColor(i == 0 ? Look.DISABLED : Look.LINE);
            g.draw(new Line2D.Double(x.start(), at, x.end(), at));
            String text = tick(i * step, y.highest());
            g.setColor(Look.MUTED);
            g.drawString(text, (float) x.start() - 8 - metrics.stringWidth(text), (float) at + 4);
        }
        int widest = metrics.stringWidth(Look.number(count == 0 ? 1 : numbers[count - 1])) + 24;
        double generations = Math.max(1, ChartScale.step(x.highest(), (int) (x.end() - x.start()) / widest));
        for (int i = 0; i * generations <= x.highest(); i++) {
            double at = i * generations;
            if (!sideBySide || at < count) {
                paintCentered(g, Look.number(sideBySide ? numbers[(int) at] : at), x.position(at), y.start() + 16);
            }
        }
        paintCentered(g, unit, (x.start() + x.end()) / 2, y.start() + 33);
    }

    private static void paintCentered(Graphics2D g, String text, double x, double y) {
        g.setColor(Look.MUTED);
        g.drawString(text, (float) (x - g.getFontMetrics().stringWidth(text) / 2.0), (float) y);
    }

    private void paintSeries(Graphics2D g, double[] series, Color color, ChartScale x, ChartScale y) {
        int columns = (int) (x.end() - x.start()) + 1;
        Line line = new Line();
        g.setColor(color);
        if (x.highest() < columns) {
            for (int i = 0; i < count; i++) {
                // A line across a gap would show values that nobody knows.
                if (!Double.isNaN(series[i])) {
                    line.add(x.position(place(i)), y.position(series[i]), gapBefore(i));
                }
            }
        } else {
            Composite before = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
            boolean gap = false;
            for (int i = 0; i < count; ) {
                int column = column(place(i), columns);
                double low = Double.POSITIVE_INFINITY;
                double high = Double.NEGATIVE_INFINITY;
                double sum = 0;
                int known = 0;
                for (; i < count && column(place(i), columns) == column; i++) {
                    if (!Double.isNaN(series[i])) {
                        low = Math.min(low, series[i]);
                        high = Math.max(high, series[i]);
                        sum += series[i];
                        known++;
                    }
                }
                if (known == 0) {
                    continue;
                }
                double top = y.position(high);
                g.fillRect((int) x.start() + column, (int) top, 1, Math.max(1, (int) y.position(low) - (int) top));
                line.add(x.start() + column + 0.5, y.position(sum / known), gap);
                gap = i < count && gapBefore(i);
            }
            g.setComposite(before);
        }
        line.paint(g);
        if ((x.end() - x.start()) / x.highest() >= 14) {
            for (int i = 0; i < count; i++) {
                paintDot(g, color, x.position(place(i)), y.position(series[i]));
            }
        }
    }

    /** Returns the column of pixels for a place on the axis, if there are more places than columns. */
    private int column(int place, int columns) {
        return (int) ((long) place * columns / (place(count - 1) + 1L));
    }

    /** A line with gaps. A point between two gaps becomes a dot, because it has no line to be seen by. */
    private static final class Line {
        private final Path2D path = new Path2D.Double();
        private final Path2D dots = new Path2D.Double(Path2D.WIND_NON_ZERO);
        /** The number of points since the last gap. */
        private int points;

        void add(double x, double y, boolean gap) {
            if (gap) {
                endPart();
            }
            if (points == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
            points++;
        }

        private void endPart() {
            if (points == 1) {
                Point2D alone = path.getCurrentPoint();
                dots.append(new Ellipse2D.Double(alone.getX() - 3, alone.getY() - 3, 6, 6), false);
            }
            points = 0;
        }

        void paint(Graphics2D g) {
            endPart();
            g.setStroke(LINE);
            g.draw(path);
            g.fill(dots);
        }
    }

    /** A dot with a ring in the colour of the background, so that it stands out from the lines. */
    private static void paintDot(Graphics2D g, Color color, double x, double y) {
        if (Double.isNaN(y)) {
            return; // Nobody knows the value.
        }
        g.setColor(Look.BACKGROUND);
        g.fill(new Ellipse2D.Double(x - 6, y - 6, 12, 12));
        g.setColor(color);
        g.fill(new Ellipse2D.Double(x - 4, y - 4, 8, 8));
    }

    private void paintChampion(Graphics2D g, ChartScale x, ChartScale y) {
        double centerX = x.position(place(champion));
        double centerY = y.position(testScores[champion]);
        paintStar(g, centerX, centerY, 8);
        String text = Look.number(testScores[champion]);
        int width = g.getFontMetrics().stringWidth(text);
        double left = Math.clamp(centerX - width / 2.0, 0, Math.max(0, getWidth() - 4 - width));
        g.setColor(Look.TEXT);
        g.drawString(text, (float) left, (float) centerY - 11);
    }

    private static void paintStar(Graphics2D g, double x, double y, double radius) {
        Path2D star = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double reach = i % 2 == 0 ? radius : radius * 0.45;
            double angle = Math.PI * i / 5;
            double cornerX = x + reach * Math.sin(angle);
            double cornerY = y - reach * Math.cos(angle);
            if (i == 0) {
                star.moveTo(cornerX, cornerY);
            } else {
                star.lineTo(cornerX, cornerY);
            }
        }
        star.closePath();
        g.setColor(Look.BACKGROUND);
        g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(star);
        g.setColor(Look.CHAMPION);
        g.fill(star);
    }

    private void paintSelection(Graphics2D g, ChartScale x, ChartScale y) {
        if (selected < 0 || selected >= count) {
            return;
        }
        double at = x.position(place(selected));
        g.setColor(isFocusOwner() ? Look.TEXT : Look.MUTED);
        g.setStroke(THIN);
        g.draw(new Line2D.Double(at, TOP, at, y.start()));
        paintDot(g, Look.AVERAGE_FITNESS, at, y.position(averages[selected]));
        paintDot(g, Look.TEST_SCORE, at, y.position(testScores[selected]));
        String text = Look.number(numbers[selected]);
        int width = g.getFontMetrics().stringWidth(text) + 12;
        double left = Math.clamp(at - width / 2.0, 0, Math.max(0, getWidth() - width));
        g.setColor(Look.TEXT);
        g.fillRoundRect((int) left, (int) y.start() + 3, width, 18, 8, 8);
        g.setColor(Look.BACKGROUND);
        g.drawString(text, (float) left + 6, (float) y.start() + 16);
    }

    private void paintPointed(Graphics2D g, ChartScale x, ChartScale y) {
        if (pointed < 0 || pointed >= count) {
            return;
        }
        double at = x.position(place(pointed));
        g.setColor(Look.MUTED);
        g.setStroke(THIN);
        g.draw(new Line2D.Double(at, TOP, at, y.start()));
        FontMetrics metrics = g.getFontMetrics();
        String title = unit + " " + Look.number(numbers[pointed])
                + (pointed == champion ? ", " + bestLabel.toLowerCase(Locale.ENGLISH) : "");
        String test = Look.number(testScores[pointed]);
        String average = Double.isNaN(averages[pointed]) ? "\u2013" : Look.number(averages[pointed]);
        int numbers = Math.max(metrics.stringWidth(test), metrics.stringWidth(average));
        int width = 20 + Math.max(metrics.stringWidth(title),
                20 + numbers + 8 + Math.max(metrics.stringWidth(testLabel), metrics.stringWidth(fitnessLabel)));
        int left = (int) (at + 12 + width <= getWidth() ? at + 12 : Math.max(0, at - 12 - width));
        g.setColor(Look.RAISED);
        g.fillRoundRect(left, TOP + 4, width, 62, 8, 8);
        g.setColor(Look.DISABLED);
        g.drawRoundRect(left, TOP + 4, width, 62, 8, 8);
        g.setColor(Look.TEXT);
        g.drawString(title, left + 10, TOP + 21);
        paintRow(g, test, testLabel, Look.TEST_SCORE, left + 10, TOP + 39, numbers);
        paintRow(g, average, fitnessLabel, Look.AVERAGE_FITNESS, left + 10, TOP + 56, numbers);
    }

    private static void paintRow(Graphics2D g, String number, String name, Color color, int x, int y, int numbers) {
        g.setColor(color);
        g.setStroke(LINE);
        g.draw(new Line2D.Double(x, y - 4, x + 12, y - 4));
        g.setColor(Look.TEXT);
        g.drawString(number, x + 20 + numbers - g.getFontMetrics().stringWidth(number), y);
        g.setColor(Look.MUTED);
        g.drawString(name, x + 28 + numbers, y);
    }
}
