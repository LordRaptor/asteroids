package lu.unreal.asteroids.ui.training;

import java.awt.Cursor;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.Run;
import lu.unreal.asteroids.training.RunFolder;
import lu.unreal.asteroids.training.RunSummary;
import lu.unreal.asteroids.training.SavedPlayers;

/** Lists the saved runs and opens one. */
@SuppressWarnings("serial") // never serialized
public final class RunListPanel extends Form {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Session session;
    private final Consumer<Run> opened;
    private final Consumer<SavedPlayers> showPlayers;
    private final Runs model = new Runs();
    private final JTable table = new JTable(model);
    private final JButton open = Look.button("Open", this::open);
    private final JButton players = Look.button("Players\u2026", this::readPlayers);
    private final JButton folder = Look.button("Other folder\u2026", this::chooseFolder);

    /**
     * Creates the list and starts to load it.
     *
     * @param session knows the folder with all runs
     * @param opened takes over the chosen run, on Swing's thread
     * @param showPlayers shows the players of the chosen run, which stays closed, on Swing's thread
     * @param back leaves the list
     */
    public RunListPanel(Session session, Consumer<Run> opened, Consumer<SavedPlayers> showPlayers,
                        Runnable back) {
        super("Continue training", back);
        this.session = session;
        this.opened = opened;
        this.showPlayers = showPlayers;
        players.setToolTipText("Start a new training from a player of this one, also if an older version of the game"
                + " made it, since 1.13. Only for NEAT");
        fill(Look.scrollable(table), List.of(open, players, folder, backButton()));
        table.getColumnModel().getColumn(0).setPreferredWidth(350);
        table.getColumnModel().getColumn(1).setPreferredWidth(70);
        table.getColumnModel().getColumn(2).setPreferredWidth(140);
        table.getColumnModel().getColumn(3).setPreferredWidth(150);
        table.getTableHeader().setForeground(Look.MUTED);
        Look.Cell header = new Look.Cell(SwingConstants.LEFT);
        header.setBackground(Look.BACKGROUND);
        table.getTableHeader().setDefaultRenderer(header);
        table.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ENTER"), "open");
        table.getActionMap().put("open", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                open();
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1 && e.getClickCount() == 2
                        && table.rowAtPoint(e.getPoint()) >= 0) {
                    open();
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(_ -> {
            open.setEnabled(table.getSelectedRow() >= 0);
            players.setEnabled(hasPlayers(table.getSelectedRow()));
        });
        load();
    }

    private void load() {
        Path root = session.runs();
        model.runs = List.of();
        model.fireTableDataChanged();
        open.setEnabled(false);
        players.setEnabled(false);
        say("Looking for saved trainings\u2026", false);
        Background.run("listing runs", () -> Listing.read(root), listing -> {
            if (root.equals(session.runs())) {
                show(listing);
            }
        }, e -> {
            if (root.equals(session.runs())) {
                say(Problems.listing(e), true);
            }
        });
    }

    /** Whether a new training can start from a player of the run in this row. Only evolved ones can have children. */
    private boolean hasPlayers(int row) {
        return row >= 0 && model.runs.get(row).method() == Method.NEAT;
    }

    private void chooseFolder() {
        if (session.chooseRuns(this)) {
            load();
        }
    }

    /**
     * The runs in a folder.
     *
     * @param unreadable the names of folders with a run that can't be read
     */
    private record Listing(List<RunSummary> runs, List<String> unreadable) {
        static Listing read(Path root) throws IOException {
            List<RunSummary> runs = Run.list(root);
            if (!Files.isDirectory(root)) {
                return new Listing(runs, List.of());
            }
            List<Path> listed = runs.stream().map(RunSummary::folder).toList();
            try (Stream<Path> folders = Files.list(root)) {
                return new Listing(runs, folders
                        .filter(folder -> Files.exists(folder.resolve("run.json")) && !listed.contains(folder))
                        .map(folder -> folder.getFileName().toString()).sorted().toList());
            }
        }
    }

    private void show(Listing listing) {
        model.runs = listing.runs;
        model.fireTableDataChanged();
        if (!listing.runs.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
            requestFocusInWindow();
        }
        if (!listing.unreadable.isEmpty()) {
            say("Not in the list, because the settings can't be read: " + String.join(", ", listing.unreadable)
                    + ". The files are damaged, in use, or from another version of the game.", true);
        } else if (listing.runs.isEmpty()) {
            say("There are no saved trainings yet. Go back and choose \u201cNew training\u201d to start one.\nFolder: "
                    + session.runs(), false);
        } else {
            say("A training opens paused, so you can look at its history first.\nFolder: " + session.runs(), false);
        }
    }

    private void open() {
        int row = table.getSelectedRow();
        if (row < 0 || !open.isEnabled()) {
            return;
        }
        RunSummary run = model.runs.get(row);
        int threads = session.threads();
        setBusy(true);
        say("Opening \u201c" + run.name() + "\u201d\u2026", false);
        RunOpener.open(this, () -> Run.open(run.folder(), threads), opened, e -> {
            setBusy(false);
            say(Problems.opening(run.name(), e), true);
        });
    }

    private void readPlayers() {
        int row = table.getSelectedRow();
        if (row < 0 || !players.isEnabled()) {
            return;
        }
        RunSummary run = model.runs.get(row);
        setBusy(true);
        say("Reading the players of \u201c" + run.name() + "\u201d\u2026", false);
        Background.run("reading players", () -> RunFolder.players(run.folder()), found -> {
            if (!left()) {
                showPlayers.accept(found);
            }
        }, e -> {
            setBusy(false);
            say(Problems.readingPlayers(run.name(), e), true);
        });
    }

    private void setBusy(boolean busy) {
        open.setEnabled(!busy);
        players.setEnabled(!busy && hasPlayers(table.getSelectedRow()));
        folder.setEnabled(!busy);
        table.setEnabled(!busy);
        // The message is at the bottom, but whoever has just clicked looks at the list.
        setCursor(Cursor.getPredefinedCursor(busy ? Cursor.WAIT_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    @Override
    public boolean requestFocusInWindow() {
        return table.requestFocusInWindow();
    }

    private static final class Runs extends AbstractTableModel {
        private static final List<String> NAMES = List.of("Name", "Method", "Trained", "Last saved");
        private List<RunSummary> runs = List.of();

        @Override
        public int getRowCount() {
            return runs.size();
        }

        @Override
        public int getColumnCount() {
            return NAMES.size();
        }

        @Override
        public String getColumnName(int column) {
            return NAMES.get(column);
        }

        @Override
        public Object getValueAt(int row, int column) {
            RunSummary run = runs.get(row);
            return switch (column) {
                case 0 -> run.name();
                case 1 -> run.method().name();
                case 2 -> Look.number(run.finished()) + " " + run.method().units(run.finished());
                default -> TIME.format(run.lastSaved().atZone(ZoneId.systemDefault()));
            };
        }
    }
}
