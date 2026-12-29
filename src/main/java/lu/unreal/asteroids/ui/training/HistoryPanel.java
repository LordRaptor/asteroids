package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.AbstractAction;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.table.TableRowSorter;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.TrainingSettings;

/**
 * Lists the players that a run has kept: the best of every generation, or those of some rounds. New ones don't move
 * what the user looks at.
 */
@SuppressWarnings("serial") // never serialized
public final class HistoryPanel extends JPanel {
    /** Fonts are wider on Linux than on Windows, so leave some space. */
    private static final int[] WIDTHS = {50, 88, 100, 132, 58};
    private static final int[] PPO_WIDTHS = {62, 88, 88, 90, 58};

    private final HistoryTableModel model;
    private final JTable table;
    private IntConsumer onSelect = _ -> { };
    private Consumer<PlayerRecord> onWatch = _ -> { };
    /** The selected generation, or -1. */
    private int selected = -1;
    /** Where a single or double click began, or {@code null} if that was below the list. */
    private PlayerRecord clicked;
    /** Whether the selection changes without the user. */
    private boolean adjusting;

    /** @param settings those of the run, or {@code null} for players of any run that evolved */
    HistoryPanel(TrainingSettings settings) {
        super(new BorderLayout());
        model = new HistoryTableModel(settings);
        table = new JTable(model);
        if (settings != null && settings.method() == Method.PPO) {
            table.setToolTipText("Test score: average points in the same " + settings.testGames() + " games for every"
                    + " player, who always does what it finds best. Points/min: points per minute of play in training since"
                    + " the player before, where it also tries things out");
        }
        add(Look.scrollable(table));
        table.setRowSorter(new Sorter(model));
        table.getRowSorter().toggleSortOrder(HistoryTableModel.NUMBER);
        table.setDefaultRenderer(Object.class, new RecordCell(SwingConstants.LEFT));
        table.setDefaultRenderer(Number.class, new RecordCell(SwingConstants.RIGHT));
        table.setDefaultRenderer(Double.class, new RecordCell(SwingConstants.RIGHT));
        table.getTableHeader().setDefaultRenderer(new HeaderCell());
        int[] widths = settings != null && settings.method() == Method.PPO ? PPO_WIDTHS : WIDTHS;
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            if (i != HistoryTableModel.NETWORK) {
                table.getColumnModel().getColumn(i).setMinWidth(widths[i]);
            }
        }
        table.getSelectionModel().addListSelectionListener(_ -> selectionChanged());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                if (e.getClickCount() == 1) {
                    int row = table.rowAtPoint(e.getPoint());
                    clicked = row < 0 ? null : model.record(table.convertRowIndexToModel(row));
                } else if (clicked != null) {
                    // A new player can have moved the rows since the first click, and Swing has already selected
                    // the one that is there now.
                    int row = table.convertRowIndexToView(model.row(clicked.number()));
                    table.setRowSelectionInterval(row, row);
                }
                int clicks = isWatch(table.columnAtPoint(e.getPoint())) ? 1 : 2;
                if (clicked != null && e.getClickCount() == clicks) {
                    onWatch.accept(clicked);
                }
            }
        });
        table.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ENTER"), "watch");
        table.getActionMap().put("watch", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int row = table.getSelectedRow();
                if (row >= 0) {
                    onWatch.accept(model.record(table.convertRowIndexToModel(row)));
                }
            }
        });
    }

    /** Shows the start levels, for runs in which they rise. Call it before anything else. */
    void showStartLevels() {
        model.showStartLevels();
        updateHeader();
        table.setToolTipText("The test games start at level 1, and the star marks the best player in them. Start level:"
                + " the highest one in training, and the points of the best player from there");
    }

    /** Says that the fitness is not points, for runs in which the hit rate counts. Call it before anything else. */
    void showThatHitRateCounts() {
        model.showThatHitRateCounts();
        updateHeader();
        table.setToolTipText("The test score is points. Fitness \u00D7 hits is not: it is the average of all players"
                + " in training, where the hit rate counts too");
    }

    private void updateHeader() {
        table.getColumnModel().getColumn(HistoryTableModel.AVERAGE_FITNESS)
                .setHeaderValue(model.getColumnName(HistoryTableModel.AVERAGE_FITNESS));
    }

    /**
     * Shows only what helps to choose a player, for runs that are not open. Nothing says then what their fitness means,
     * and there is no replay. A double click still counts as the wish to use a player.
     */
    void showOnlyPlayers() {
        for (int column : new int[] {HistoryTableModel.WATCH, HistoryTableModel.AVERAGE_FITNESS}) {
            table.removeColumn(table.getColumnModel().getColumn(column));
        }
    }

    /** Replaces all players. They are in the order of their numbers. */
    public void setHistory(List<? extends PlayerRecord> history) {
        adjusting = true;
        model.setHistory(history);
        selected = -1;
        clicked = null;
        adjusting = false;
    }

    /** Adds the next player. The rows on the screen stay where they are, unless the list is at its top. */
    public void add(PlayerRecord record) {
        JViewport viewport = (JViewport) table.getParent();
        Point position = viewport.getViewPosition();
        int topRow = position.y > 0 ? table.rowAtPoint(position) : -1;
        int anchor = topRow < 0 ? -1 : table.convertRowIndexToModel(topRow);
        adjusting = true;
        model.add(record);
        adjusting = false;
        if (anchor >= 0) {
            int moved = table.convertRowIndexToView(anchor) - topRow;
            if (moved != 0) {
                table.setSize(table.getWidth(), table.getPreferredSize().height);
                viewport.setViewPosition(new Point(position.x, position.y + moved * table.getRowHeight()));
            }
        }
    }

    /** Selects a generation and scrolls to it, without telling the listener. */
    public void select(int generation) {
        adjusting = true;
        selected = generation;
        int modelRow = model.row(generation);
        if (modelRow < 0) {
            table.clearSelection();
        } else {
            int row = table.convertRowIndexToView(modelRow);
            table.setRowSelectionInterval(row, row);
            Rectangle cell = table.getCellRect(row, 0, true);
            table.scrollRectToVisible(new Rectangle(0, cell.y, 1, cell.height));
        }
        adjusting = false;
    }

    /** Sets who hears about a generation that the user selects. */
    public void onSelect(IntConsumer listener) {
        onSelect = listener;
    }

    /** Sets who hears about a generation that the user wants to watch. */
    public void onWatch(Consumer<PlayerRecord> listener) {
        onWatch = listener;
    }

    int selected() {
        return selected;
    }

    JTable table() {
        return table;
    }

    private boolean isWatch(int column) {
        return column >= 0 && table.convertColumnIndexToModel(column) == HistoryTableModel.WATCH;
    }

    private void selectionChanged() {
        int row = table.getSelectedRow();
        if (!adjusting && row >= 0) {
            int generation = model.record(table.convertRowIndexToModel(row)).number();
            if (generation != selected) {
                selected = generation;
                onSelect.accept(generation);
            }
        }
    }

    /** Sorts by generation or test score, first with the highest on top. */
    private static final class Sorter extends TableRowSorter<HistoryTableModel> {
        Sorter(HistoryTableModel model) {
            super(model);
            setMaxSortKeys(1);
            for (int column = HistoryTableModel.AVERAGE_FITNESS; column < model.getColumnCount(); column++) {
                setSortable(column, false);
            }
        }

        @Override
        public void toggleSortOrder(int column) {
            if (isSortable(column)) {
                boolean descending = getSortKeys().stream()
                        .anyMatch(key -> key.getColumn() == column && key.getSortOrder() == SortOrder.DESCENDING);
                setSortKeys(List.of(
                        new RowSorter.SortKey(column, descending ? SortOrder.ASCENDING : SortOrder.DESCENDING)));
            }
        }
    }

    private final class RecordCell extends Look.Cell {
        RecordCell(int alignment) {
            super(alignment);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean focused, int row, int viewColumn) {
            int column = table.convertColumnIndexToModel(viewColumn);
            Object text = value instanceof Double score ? score.isNaN() ? "\u2013" : Look.number(score) : value;
            boolean champion = model.isChampion(table.convertRowIndexToModel(row));
            if (champion && column == HistoryTableModel.TEST_SCORE) {
                text = Look.STAR + " " + text;
            }
            super.getTableCellRendererComponent(table, text, isSelected, focused, row, viewColumn);
            setForeground(column == HistoryTableModel.WATCH ? Look.TEST_SCORE
                    : champion ? Look.CHAMPION
                    : column == HistoryTableModel.NETWORK ? Look.MUTED : Look.TEXT);
            return this;
        }
    }

    private static final class HeaderCell extends Look.Cell {
        HeaderCell() {
            super(SwingConstants.LEFT);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean focused, int row, int viewColumn) {
            int column = table.convertColumnIndexToModel(viewColumn);
            String arrow = "";
            for (RowSorter.SortKey key : table.getRowSorter().getSortKeys()) {
                if (key.getColumn() == column) {
                    arrow = key.getSortOrder() == SortOrder.DESCENDING ? " \u25BE" : " \u25B4";
                }
            }
            super.getTableCellRendererComponent(table, value + arrow, isSelected, focused, row, viewColumn);
            setHorizontalAlignment(column <= HistoryTableModel.AVERAGE_FITNESS ? SwingConstants.RIGHT
                    : SwingConstants.LEFT);
            setBackground(Look.BACKGROUND);
            setForeground(Look.MUTED);
            setFont(Look.font(Font.PLAIN, 12));
            setPreferredSize(new Dimension(0, 28));
            return this;
        }
    }
}
