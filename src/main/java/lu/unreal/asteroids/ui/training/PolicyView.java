package lu.unreal.asteroids.ui.training;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import javax.swing.JComponent;
import lu.unreal.asteroids.ppo.Decisions;
import lu.unreal.asteroids.ppo.PolicyPilot;
import lu.unreal.omnius.network.NetworkPass;
import lu.unreal.omnius.network.NetworkShape;

/**
 * Shows a policy at work: what it senses on the left, its hidden nodes as dots, and on the right how likely each
 * decision is. Every node is connected with all of the next layer, so lines would only be a grey area.
 */
@SuppressWarnings("serial") // never serialized
final class PolicyView extends JComponent {
    private static final int SIDE = 12;
    private static final int TOP = 26;
    private static final int BOTTOM = 24;
    private static final int GAP = 16;
    private static final int LARGEST_DOT = 16;

    private final List<String> labels;
    /** The player that is shown, or {@code null}. */
    private PolicyPilot pilot;

    /** @param labels the names of the inputs */
    PolicyView(List<String> labels) {
        this.labels = List.copyOf(labels);
    }

    /** Shows the last decision of a player, or nothing if it is {@code null}. */
    void show(PolicyPilot player) {
        pilot = player;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Look.smooth(graphics);
        g.setColor(Look.BACKGROUND);
        g.fillRect(0, 0, getWidth(), getHeight());
        if (pilot != null && getWidth() >= 200 && getHeight() >= 120) {
            g.setFont(getFont());
            NetworkPass pass = pilot.network();
            FontMetrics metrics = g.getFontMetrics();
            int inputs = labels.stream().mapToInt(metrics::stringWidth).max().orElse(0) + 20;
            int options = Decisions.LABELS.stream().mapToInt(metrics::stringWidth).max().orElse(0)
                    + metrics.stringWidth("100%") + 14;
            int right = getWidth() - SIDE - options;
            paintInputs(g, pass, inputs);
            paintHidden(g, pass, SIDE + inputs + GAP, right - GAP);
            paintOptions(g, right, options);
            g.setColor(Look.MUTED);
            String key = "Blue is above 0, orange below. The stronger, the brighter.";
            if (metrics.stringWidth(key) <= getWidth() - 2 * SIDE) {
                g.drawString(key, SIDE, getHeight() - 8);
            }
        }
        g.dispose();
    }

    private void paintInputs(Graphics2D g, NetworkPass pass, int width) {
        title(g, "Senses", SIDE);
        FontMetrics metrics = g.getFontMetrics();
        double row = (double) (getHeight() - TOP - BOTTOM) / labels.size();
        double dot = Math.min(10, row - 1);
        for (int i = 0; i < labels.size(); i++) {
            double middle = TOP + (i + 0.5) * row;
            g.setColor(Look.MUTED);
            String label = labels.get(i);
            g.drawString(label, SIDE + width - 16 - metrics.stringWidth(label),
                    (float) (middle + metrics.getAscent() / 2.0 - 1));
            paintDot(g, pass.value(0, i), SIDE + width - 5, middle, dot);
        }
    }

    /** Arranges the nodes of each layer in as many columns as they need to be easy to see. */
    private void paintHidden(Graphics2D g, NetworkPass pass, int left, int right) {
        NetworkShape shape = pass.network().shape();
        int layers = shape.layers() - 2;
        double width = (double) (right - left - (layers - 1) * GAP) / layers;
        int height = getHeight() - TOP - BOTTOM;
        if (width < 4) {
            return;
        }
        for (int layer = 1; layer <= layers; layer++) {
            int nodes = shape.size(layer);
            int columns = 1;
            double cell = 0;
            for (int tried = 1; tried <= nodes; tried++) {
                double fits = Math.min(width / tried, (double) height / ((nodes + tried - 1) / tried));
                if (fits > cell + 1e-9) {
                    cell = fits;
                    columns = tried;
                }
            }
            cell = Math.min(cell, LARGEST_DOT + 4);
            int rows = (nodes + columns - 1) / columns;
            double x = left + (layer - 1) * (width + GAP) + (width - columns * cell) / 2;
            double y = TOP + (height - rows * cell) / 2;
            String title = nodes + " nodes";
            if (g.getFontMetrics().stringWidth(title) <= width + GAP / 2.0) {
                title(g, title, left + (layer - 1) * (width + GAP));
            }
            for (int node = 0; node < nodes; node++) {
                paintDot(g, pass.value(layer, node), x + (node % columns + 0.5) * cell,
                        y + (node / columns + 0.5) * cell, cell * 0.8);
            }
        }
    }

    private void paintOptions(Graphics2D g, int left, int width) {
        title(g, "Decision", left);
        FontMetrics metrics = g.getFontMetrics();
        int height = getHeight() - TOP - BOTTOM;
        double row = Math.min(56, (double) height / Decisions.LABELS.size());
        double top = TOP + (height - row * Decisions.LABELS.size()) / 2;
        for (int i = 0; i < Decisions.LABELS.size(); i++) {
            double probability = pilot.probability(i);
            double y = top + i * row;
            String percent = Math.round(100 * probability) + "%";
            g.setColor(Look.TEXT);
            g.drawString(Decisions.LABELS.get(i), left, (float) (y + metrics.getAscent()));
            g.setColor(Look.MUTED);
            g.drawString(percent, left + width - metrics.stringWidth(percent), (float) (y + metrics.getAscent()));
            double bar = y + metrics.getHeight() + 1;
            g.setColor(Look.RAISED);
            g.fill(new Rectangle2D.Double(left, bar, width, 7));
            g.setColor(Look.TEST_SCORE);
            g.fill(new Rectangle2D.Double(left, bar, width * probability, 7));
        }
    }

    private static void title(Graphics2D g, String text, double x) {
        g.setColor(Look.TEXT);
        g.drawString(text, (float) x, 18);
    }

    private static void paintDot(Graphics2D g, double value, double x, double y, double size) {
        double strength = Math.min(1, Math.abs(value));
        Color full = value < 0 ? Look.AVERAGE_FITNESS : Look.TEST_SCORE;
        g.setColor(new Color(mix(Look.RAISED.getRed(), full.getRed(), strength),
                mix(Look.RAISED.getGreen(), full.getGreen(), strength),
                mix(Look.RAISED.getBlue(), full.getBlue(), strength)));
        g.fill(new Ellipse2D.Double(x - size / 2, y - size / 2, size, size));
    }

    private static int mix(int from, int to, double part) {
        return (int) Math.round(from + (to - from) * part);
    }
}
