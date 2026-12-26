package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static lu.unreal.asteroids.ui.training.Records.record;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgressChartTest {
    @Test
    void ticksAreRound() {
        assertEquals(2000, ChartScale.step(8430, 5));
        for (double highest : new double[] {0.3, 1, 7, 99, 8430, 123_456}) {
            for (int most = 1; most < 10; most++) {
                double step = ChartScale.step(highest, most);
                double digit = step / Math.pow(10, Math.floor(Math.log10(step) + 1e-9));
                assertTrue(Math.abs(digit - 1) < 1e-6 || Math.abs(digit - 2) < 1e-6 || Math.abs(digit - 5) < 1e-6,
                        "step " + step);
                assertTrue(highest / step <= most + 1e-9, highest + " in steps of " + step);
            }
        }
    }

    @Test
    void clickFindsTheNearestGeneration() throws Exception {
        onSwingThread(() -> {
            ProgressChart chart = new ProgressChart();
            int[] selected = {-1};
            chart.onSelect(generation -> selected[0] = generation);
            chart.setHistory(Records.history(11));
            Records.paint(chart, 500, 300);
            double[] x = new double[11];
            for (int i = 0; i < x.length; i++) {
                x[i] = chart.xOf(i);
            }
            click(chart, x[4] + (x[5] - x[4]) * 0.4);
            assertEquals(4, selected[0]);
            click(chart, x[4] + (x[5] - x[4]) * 0.6);
            assertEquals(5, selected[0]);
            assertEquals(5, chart.selected());
            click(chart, 0);
            assertEquals(0, selected[0]);
            click(chart, 499);
            assertEquals(10, selected[0]);
        });
    }

    @Test
    void arrowKeysMoveTheSelection() throws Exception {
        onSwingThread(() -> {
            ProgressChart chart = new ProgressChart();
            chart.setHistory(Records.history(5));
            chart.moveSelection(-1);
            assertEquals(4, chart.selected());
            chart.moveSelection(-1);
            assertEquals(3, chart.selected());
            chart.moveSelection(1);
            chart.moveSelection(1);
            assertEquals(4, chart.selected());
            assertTrue(chart.getInputMap().get(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0)) != null);
        });
    }

    @Test
    void emptyAndSingleGenerationArePainted() throws Exception {
        onSwingThread(() -> {
            ProgressChart chart = new ProgressChart();
            int[] selected = {-1};
            chart.onSelect(generation -> selected[0] = generation);
            Records.paint(chart, 400, 250);
            click(chart, 100);
            assertEquals(-1, selected[0]);
            chart.add(record(0, 0, 0));
            Records.paint(chart, 400, 250);
            click(chart, 100);
            assertEquals(0, selected[0]);
            Records.paint(chart, 1, 1);
            Records.paint(chart, 90, 40);
        });
    }

    @Test
    void addingGivesTheSamePictureAsTheWholeHistory() throws Exception {
        onSwingThread(() -> {
            ProgressChart whole = new ProgressChart();
            whole.setHistory(Records.history(3000));
            ProgressChart added = new ProgressChart();
            Records.history(3000).forEach(added::add);
            assertArrayEquals(pixels(whole), pixels(added));
        });
    }

    @Test
    void gapsKeepTheirPlace() throws Exception {
        onSwingThread(() -> {
            ProgressChart chart = new ProgressChart();
            chart.setHistory(List.of(record(3), record(4), record(9)));
            chart.add(record(10));
            Records.paint(chart, 500, 300);
            assertEquals(6 * (chart.xOf(4) - chart.xOf(3)), chart.xOf(10) - chart.xOf(4), 1e-6);
            assertEquals(10, chart.champion());
            click(chart, chart.xOf(6));
            assertEquals(4, chart.selected());
            click(chart, chart.xOf(8));
            assertEquals(9, chart.selected());
            chart.moveSelection(-1);
            assertEquals(4, chart.selected());
        });
    }

    @Test
    void championIsTheEarliestBest() throws Exception {
        onSwingThread(() -> {
            ProgressChart chart = new ProgressChart();
            chart.setHistory(List.of(record(0, 5, 1), record(1, 9, 1)));
            chart.add(record(2, 9, 1));
            assertEquals(1, chart.champion());
            chart.add(record(3, 10, 1));
            assertEquals(3, chart.champion());
        });
    }

    @Test
    void tenThousandGenerationsPaintQuickly() throws Exception {
        onSwingThread(() -> {
            ProgressChart chart = new ProgressChart();
            chart.setHistory(Records.history(10_000));
            long best = Long.MAX_VALUE;
            for (int i = 0; i < 20; i++) {
                long start = System.nanoTime();
                Records.paint(chart, 600, 400);
                best = Math.min(best, System.nanoTime() - start);
            }
            assertTrue(best < 100_000_000, best / 1e6 + " ms");
        });
    }

    private static int[] pixels(ProgressChart chart) {
        BufferedImage image = Records.paint(chart, 500, 300);
        return image.getRGB(0, 0, 500, 300, null, 0, 500);
    }

    private static void click(ProgressChart chart, double x) {
        chart.dispatchEvent(new MouseEvent(chart, MouseEvent.MOUSE_PRESSED, 0, 0, (int) Math.round(x), 100, 1, false,
                MouseEvent.BUTTON1));
    }
}
