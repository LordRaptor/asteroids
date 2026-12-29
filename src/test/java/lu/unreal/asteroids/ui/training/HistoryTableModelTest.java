package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static lu.unreal.asteroids.ui.training.Records.record;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JTable;
import javax.swing.JViewport;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.omnius.genome.NodeType;
import org.junit.jupiter.api.Test;

class HistoryTableModelTest {
    @Test
    void newestFirstByDefault() throws Exception {
        onSwingThread(() -> {
            HistoryPanel panel = panel(record(0, 5, 1), record(1, 9, 1));
            panel.add(record(2, 7, 1));
            assertEquals(List.of(2, 1, 0), generations(panel));
        });
    }

    @Test
    void sortsByTestScore() throws Exception {
        onSwingThread(() -> {
            HistoryPanel panel = panel(record(0, 5, 1), record(1, 90, 1), record(2, 7, 1));
            var sorter = panel.table().getRowSorter();
            sorter.toggleSortOrder(HistoryTableModel.TEST_SCORE);
            assertEquals(List.of(1, 2, 0), generations(panel));
            panel.add(record(3, 8, 1));
            assertEquals(List.of(1, 3, 2, 0), generations(panel));
            sorter.toggleSortOrder(HistoryTableModel.TEST_SCORE);
            assertEquals(List.of(0, 2, 3, 1), generations(panel));
            sorter.toggleSortOrder(HistoryTableModel.NETWORK);
            assertEquals(List.of(0, 2, 3, 1), generations(panel));
            sorter.toggleSortOrder(HistoryTableModel.NUMBER);
            assertEquals(List.of(3, 2, 1, 0), generations(panel));
        });
    }

    @Test
    void showsRisingStartLevels() throws Exception {
        onSwingThread(() -> {
            HistoryPanel panel = new HistoryPanel(null);
            panel.showStartLevels();
            panel.setHistory(List.of(record(0, 5, 1)));
            panel.add(new GenerationRecord(1, record(1).best(), 9, 8, 100, 5, 3, 4321));
            JTable table = panel.table();
            assertEquals("Start level", table.getColumnModel().getColumn(2).getHeaderValue());
            assertEquals("3: 4,321", table.getValueAt(0, 2));
            assertEquals("1: 5", table.getValueAt(1, 2));
            Records.paint(panel, 440, 300);
        });
    }

    @Test
    void marksTheChampion() {
        HistoryTableModel model = new HistoryTableModel(null);
        model.setHistory(List.of(record(0, 5, 1), record(1, 9, 1)));
        assertTrue(model.isChampion(1));
        model.add(record(2, 9, 1));
        assertTrue(model.isChampion(1));
        model.add(record(3, 10, 1));
        assertFalse(model.isChampion(1));
        assertTrue(model.isChampion(3));
    }

    @Test
    void selectionSurvivesNewGenerations() throws Exception {
        onSwingThread(() -> {
            HistoryPanel panel = new HistoryPanel(null);
            panel.setHistory(Records.history(500));
            Records.paint(panel, 440, 300);
            List<Integer> heard = new ArrayList<>();
            panel.onSelect(heard::add);
            panel.select(250);
            JTable table = panel.table();
            JViewport viewport = (JViewport) table.getParent();
            Rectangle row = table.getCellRect(table.getSelectedRow(), 0, true);
            assertTrue(viewport.getViewRect().contains(new Rectangle(row.x, row.y, 1, row.height)));
            int onScreen = row.y - viewport.getViewPosition().y;
            for (int i = 500; i < 510; i++) {
                panel.add(record(i));
            }
            Records.paint(panel, 440, 300);
            assertEquals(250, panel.selected());
            assertEquals(List.of(), heard, "only the user's choices are reported");
            assertEquals(onScreen,
                    table.getCellRect(table.getSelectedRow(), 0, true).y - viewport.getViewPosition().y);
        });
    }

    @Test
    void newestStaysVisibleAtTheTop() throws Exception {
        onSwingThread(() -> {
            HistoryPanel panel = new HistoryPanel(null);
            panel.setHistory(Records.history(500));
            Records.paint(panel, 440, 300);
            panel.add(record(500));
            Records.paint(panel, 440, 300);
            assertEquals(0, ((JViewport) panel.table().getParent()).getViewPosition().y);
        });
    }

    @Test
    void describesTheNetwork() {
        GenerationRecord record = record(39);
        long hidden = record.best().nodes().stream().filter(node -> node.type() == NodeType.HIDDEN).count();
        long links = record.best().connections().stream().filter(connection -> connection.enabled()).count();
        assertTrue(hidden > 1);
        assertEquals(hidden + " nodes, " + links + " links", HistoryTableModel.network(record.best()));
    }

    @Test
    void watchesByClickAndDoubleClick() throws Exception {
        onSwingThread(() -> {
            HistoryPanel panel = panel(record(0), record(1), record(2));
            List<Integer> watched = new ArrayList<>();
            List<Integer> selected = new ArrayList<>();
            panel.onWatch(record -> watched.add(record.number()));
            panel.onSelect(selected::add);
            Records.paint(panel, 440, 300);
            click(panel.table(), 1, HistoryTableModel.TEST_SCORE, 1);
            assertEquals(List.of(1), selected);
            assertEquals(List.of(), watched);
            click(panel.table(), 1, HistoryTableModel.TEST_SCORE, 2);
            assertEquals(List.of(1), watched);
            click(panel.table(), 2, HistoryTableModel.WATCH, 1);
            assertEquals(List.of(1, 0), watched);
            assertEquals(List.of(1, 0), selected);
            // A quick second click on "Watch" must not start the replay again.
            click(panel.table(), 2, HistoryTableModel.WATCH, 2);
            assertEquals(List.of(1, 0), watched);
        });
    }

    @Test
    void generationDuringADoubleClickDoesNotChangeWhatIsWatched() throws Exception {
        onSwingThread(() -> {
            for (int column : new int[] {HistoryTableModel.TEST_SCORE, HistoryTableModel.WATCH}) {
                HistoryPanel panel = panel(record(0), record(1), record(2));
                List<Integer> watched = new ArrayList<>();
                panel.onWatch(record -> watched.add(record.number()));
                Records.paint(panel, 440, 300);
                click(panel.table(), 1, column, 1);
                panel.add(record(3));
                click(panel.table(), 1, column, 2);
                assertEquals(List.of(1), watched);
                assertEquals(1, panel.selected());
                assertEquals(2, panel.table().getSelectedRow());
            }
        });
    }

    @Test
    void gapsDoNotShiftTheSelection() throws Exception {
        onSwingThread(() -> {
            HistoryPanel panel = panel(record(3), record(9));
            panel.add(record(10));
            assertEquals(List.of(10, 9, 3), generations(panel));
            panel.select(9);
            assertEquals(1, panel.table().getSelectedRow());
            List<Integer> selected = new ArrayList<>();
            panel.onSelect(selected::add);
            panel.table().setRowSelectionInterval(2, 2);
            assertEquals(List.of(3), selected);
            panel.select(5);
            assertEquals(-1, panel.table().getSelectedRow());
        });
    }

    @Test
    void thousandsOfGenerationsAreQuick() throws Exception {
        onSwingThread(() -> {
            HistoryPanel panel = new HistoryPanel(null);
            panel.setHistory(Records.history(10_000));
            Records.paint(panel, 440, 300);
            long start = System.nanoTime();
            for (int i = 10_000; i < 10_100; i++) {
                panel.add(record(i));
            }
            Records.paint(panel, 440, 300);
            assertTrue(System.nanoTime() - start < 2_000_000_000L);
        });
    }

    /** Selects the row as Swing does, which needs a display to handle a click itself, and tells the other listeners. */
    private static void click(JTable table, int row, int column, int count) {
        table.setRowSelectionInterval(row, row);
        Rectangle cell = table.getCellRect(row, column, false);
        MouseEvent press = new MouseEvent(table, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK,
                (int) cell.getCenterX(), (int) cell.getCenterY(), count, false, MouseEvent.BUTTON1);
        for (MouseListener listener : table.getMouseListeners()) {
            if (!listener.getClass().getName().startsWith("javax.")) {
                listener.mousePressed(press);
            }
        }
    }

    private static HistoryPanel panel(GenerationRecord... records) {
        HistoryPanel panel = new HistoryPanel(null);
        panel.setHistory(List.of(records));
        return panel;
    }

    private static List<Integer> generations(HistoryPanel panel) {
        List<Integer> generations = new ArrayList<>();
        for (int row = 0; row < panel.table().getRowCount(); row++) {
            generations.add((Integer) panel.table().getValueAt(row, HistoryTableModel.NUMBER));
        }
        return generations;
    }
}
