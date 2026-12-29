package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import lu.unreal.asteroids.training.Evaluation;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.Origin;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.Progress;
import lu.unreal.asteroids.training.Run;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.TrainingListener;
import lu.unreal.asteroids.training.TrainingService;
import lu.unreal.asteroids.training.TrainingSettings;

/**
 * Shows a run while it is trained: a replay of its players, their network, and the progress as a chart and a list. The
 * training runs on its own threads and only leaves messages for this screen, so neither ever waits for the other.
 */
@SuppressWarnings("serial") // never serialized
public final class TrainingScreen extends JPanel {
    private static final int TIMER_MILLIS = 100;
    private static final int GAP = 8;
    private static final int SIDE = 12;
    /** How long a closing window waits for the last save. What is not saved is trained again next time. */
    private static final int LONGEST_SAVING_MILLIS = 2000;
    /** How long a closing window then says that generations are lost. */
    private static final int NOTICE_MILLIS = 4000;
    private static final String CHART = "Chart";
    private static final String HISTORY = "History";

    private final Training training;
    private final Method method;
    private final Runnable toMenu;
    private final Consumer<Origin> newTraining;
    private final List<PlayerRecord> records;
    private final ReplayChoice choice;
    private final ReplayPanel replay;
    private final NetworkPanel network;
    private final ProgressChart chart;
    private final HistoryPanel history;
    private final OptionsPanel options;
    private final JScrollPane optionsView;
    private final JPanel progress = new JPanel(new BorderLayout());
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final JButton chartTab = Look.button(CHART, () -> showCard(CHART));
    private final JButton historyTab = Look.button(HISTORY, () -> showCard(HISTORY));
    private final JButton watch = Look.button("Watch", this::watchSelected);
    private final JButton startFrom = Look.button("", this::startFromSelected);

    private final JTextArea rules = notice("rules", Look.WARNING);
    private final JTextArea balance = notice("balance", Look.MUTED);
    private final JTextArea damage = notice("damage", Look.WARNING);
    private final JTextArea problem = notice("problem", Look.ERROR);
    private final JLabel status = Look.label(" ", Font.PLAIN, 14, Look.TEXT);
    private final ProgressLine progressLine = new ProgressLine();
    private final JButton startOrPause = Look.button("Start", this::startOrPause);
    private final JButton older = Look.button("< Older", () -> step(true));
    private final JButton newer = Look.button("Newer >", () -> step(false));
    private final JButton latest = Look.button("Latest", this::latest);
    private final JButton tour = Look.button("All in turn", this::tour);
    private final JButton slower = Look.button("\u2212", () -> changeSpeed(false));
    private final JButton faster = Look.button("+", () -> changeSpeed(true));
    private final JLabel speed = Look.label("", Font.PLAIN, 14, Look.TEXT);
    private final JButton optionsButton = Look.button("Options", () -> showOptions(!optionsShown()));
    private final JButton menu = Look.button("Menu", this::menu);
    private final Timer timer = new Timer(TIMER_MILLIS, _ -> update());

    private int selected = -1;
    /** The number of the generation or round that is trained next or now. */
    private int next;
    /** The player that a tour has shown last, or {@code null}. */
    private PlayerRecord toured;
    /** How long the last generation or round took, or 0 if none was trained since the run was opened. */
    private long lastNanos;
    private IOException saveFailure;
    private Throwable failure;
    private Throwable closeFailure;
    /** What to do once the run is closed, or {@code null} while it is open. */
    private List<Runnable> whenClosed;
    private boolean closed;
    /** Runs while the window is closing, otherwise {@code null}. */
    private Timer leaving;
    /** Whether the closing window only stays open to say that generations are lost. */
    private boolean lastNotice;

    /**
     * Shows a run and takes it over: {@link #close} closes it.
     *
     * @param session remembers how much of the computer to use, also for the next run
     * @param start whether to train at once
     * @param toMenu leaves this screen; called once the run is closed
     * @param newTraining leaves this screen for a new training that starts from a player; called once the run is closed
     */
    public TrainingScreen(Run run, Session session, boolean start, Runnable toMenu,
                          Consumer<Origin> newTraining) {
        this(listener -> Training.of(run, listener), session, start, toMenu, newTraining);
    }

    TrainingScreen(Function<TrainingListener, Training> connection, Session session, boolean start, Runnable toMenu,
                   Consumer<Origin> newTraining) {
        super(new BorderLayout());
        this.toMenu = toMenu;
        this.newTraining = newTraining;
        Messages messages = new Messages();
        training = connection.apply(messages);
        records = new ArrayList<>(training.history());
        next = training.next();
        messages.before = next;
        method = training.settings().method();
        network = new NetworkPanel(training.settings());
        chart = new ProgressChart(training.settings());
        history = new HistoryPanel(training.settings());
        choice = new ReplayChoice(training.settings(), records);
        replay = new ReplayPanel(choice, training.settings(), network);
        replay.setAsteroidPoints(session.asteroidPoints());
        options = new OptionsPanel(training, session::setThreads, session.asteroidPoints(), shown -> {
            session.setAsteroidPoints(shown);
            replay.setAsteroidPoints(shown);
        }, Evaluation::of);
        options.onSampling(replay::setSampling);
        optionsView = Look.scrollable(options);
        // The width must not depend on the height of the text, which depends on the width.
        optionsView.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        optionsView.setVisible(false);
        if (startLevelsRise()) {
            chart.showThatTestsStartAtLevel1();
            history.showStartLevels();
        }
        if (training.settings() instanceof RunSettings neat && neat.evolution().hitRateReward().isOn()) {
            chart.showThatHitRateCounts();
            if (!startLevelsRise()) {
                history.showThatHitRateCounts();
            }
        }
        chart.setHistory(records);
        history.setHistory(records);
        chart.onSelect(this::select);
        history.onSelect(this::select);
        history.onWatch(this::watch);

        setBackground(Look.LINE);
        add(content());
        add(footer(), BorderLayout.SOUTH);
        showCard(CHART);
        show(damage, String.join("\n", training.warnings()));
        if (training.rulesChanged()) {
            show(rules, "The rules of the game have changed since this run was started. You can go on, but replays of"
                    + " its players can differ from the games they were trained in.");
        }
        if (training.balanceChanged()) {
            show(balance, "This run keeps the balance values it was started with. A normal game now uses others, from"
                    + " balance.json.");
        }
        if (start) {
            options.start();
        }
        update();
    }

    private boolean startLevelsRise() {
        return training.settings() instanceof RunSettings neat && neat.risingStartLevels();
    }

    /** Gives the replay the space that fits the shape of the playfield, and the rest to the other parts. */
    private JPanel content() {
        progress.setBackground(Look.BACKGROUND);
        JPanel tabs = new JPanel(new BorderLayout());
        tabs.setOpaque(false);
        tabs.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        JPanel left = row(FlowLayout.LEFT);
        left.add(chartTab);
        left.add(historyTab);
        tabs.add(left, BorderLayout.WEST);
        tabs.add(watch, BorderLayout.EAST);
        cardPanel.setOpaque(false);
        cardPanel.add(chart, CHART);
        startFrom.setName("startFrom");
        startFrom.setToolTipText("Closes this training, which can be continued later. The players of the new one descend"
                + " from this player");
        JPanel start = row(FlowLayout.LEFT);
        start.setBorder(BorderFactory.createEmptyBorder(GAP, 0, GAP, 0));
        start.add(startFrom);
        JPanel historyCard = new JPanel(new BorderLayout());
        historyCard.setOpaque(false);
        historyCard.add(history);
        if (method == Method.NEAT) {
            historyCard.add(start, BorderLayout.SOUTH); // Only evolved players can have children.
        }
        cardPanel.add(historyCard, HISTORY);
        progress.add(tabs, BorderLayout.NORTH);
        progress.add(cardPanel);
        JPanel content = new JPanel(null) {
            @Override
            public void doLayout() {
                int width = getWidth();
                int height = getHeight();
                int side = (int) Math.max(Math.min(width * 0.36, 620), width - height * 1.5);
                int main = Math.max(0, width - side);
                // Below about 430 pixels, the network has no room for the names of its inputs.
                int upper = Math.max(Math.min(height * 57 / 100, height - 170), Math.min(430, height - 210));
                network.setFont(Look.font(Font.PLAIN, side < 500 ? 10 : 12));
                replay.setBounds(0, 0, main, height);
                network.setBounds(main + 1, 0, side - 1, upper);
                progress.setBounds(main + 1, upper + 1, side - 1, height - upper - 1);
                optionsView.setBounds(main + 1, 0, side - 1, height);
            }
        };
        content.setOpaque(false);
        content.add(replay);
        content.add(network);
        content.add(progress);
        content.add(optionsView);
        return content;
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new Stack());
        footer.setBackground(Look.BACKGROUND);
        JLabel name = Look.label(training.settings().name(), Font.PLAIN, 14, Look.MUTED);
        name.setName("runName");
        name.setToolTipText(training.settings().name());
        JPanel statusRow = new JPanel(new BorderLayout()) {
            /** Gives the status all the space it needs, so that a long name is shortened instead. */
            @Override
            public void doLayout() {
                int free = Math.max(0, getWidth() - 2 * SIDE);
                int height = Math.max(0, getHeight() - 2 * GAP);
                int wide = Math.min(free, status.getPreferredSize().width);
                int rest = Math.min(Math.max(0, free - wide - 2 * SIDE), name.getPreferredSize().width);
                status.setBounds(SIDE, GAP, wide, height);
                name.setBounds(SIDE + free - rest, GAP, rest, height);
            }
        };
        statusRow.setOpaque(false);
        statusRow.setBorder(BorderFactory.createEmptyBorder(GAP, SIDE, GAP, SIDE));
        status.setName("status");
        statusRow.add(status);
        statusRow.add(name, BorderLayout.EAST);
        JPanel buttons = new JPanel(new BorderLayout());
        buttons.setOpaque(false);
        buttons.setBorder(BorderFactory.createEmptyBorder(0, SIDE, GAP, SIDE));
        JPanel left = row(FlowLayout.LEFT);
        startOrPause.setName("startOrPause");
        left.add(startOrPause);
        left.add(older);
        left.add(newer);
        left.add(latest);
        if (method == Method.PPO) {
            tour.setToolTipText("Shows what the network has learned: every player for one game, from the first to the"
                    + " latest");
            left.add(tour);
        }
        left.add(speedControl());
        buttons.add(left, BorderLayout.WEST);
        JPanel right = row(FlowLayout.RIGHT);
        right.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -GAP));
        right.add(optionsButton);
        right.add(menu);
        buttons.add(right, BorderLayout.EAST);
        for (JComponent part : List.of(progressLine, damage, rules, balance, problem, statusRow, buttons)) {
            footer.add(part);
        }
        return footer;
    }

    private JPanel speedControl() {
        slower.setName("slower");
        slower.setToolTipText("Slower replay (-)");
        faster.setName("faster");
        faster.setToolTipText("Faster replay (+)");
        speed.setName("speed");
        speed.setToolTipText("Speed of the replay. The training is not affected.");
        speed.setHorizontalAlignment(SwingConstants.CENTER);
        for (JButton button : List.of(slower, faster)) {
            button.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
        }
        // The widest text, so that the buttons stay where they are.
        speed.setText(ReplayPanel.HIGHEST_SPEED + "\u00D7");
        speed.setPreferredSize(new Dimension(speed.getPreferredSize().width + 8, slower.getPreferredSize().height));
        bind('-', "slower", false);
        bind('+', "faster", true);
        JPanel control = new JPanel(new BorderLayout());
        control.setOpaque(false);
        control.add(slower, BorderLayout.WEST);
        control.add(speed);
        control.add(faster, BorderLayout.EAST);
        return control;
    }

    /** A typed character works on every keyboard layout and on the number pad. */
    private void bind(char key, String name, boolean up) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                changeSpeed(up);
            }
        });
    }

    private static JPanel row(int alignment) {
        FlowLayout layout = new FlowLayout(alignment, GAP, 0);
        JPanel row = new JPanel(layout);
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(0, -GAP, 0, 0));
        return row;
    }

    private static JTextArea notice(String name, Color color) {
        JTextArea notice = Look.paragraph(color);
        notice.setName(name);
        notice.setBorder(BorderFactory.createEmptyBorder(GAP, SIDE, 0, SIDE));
        notice.setVisible(false);
        return notice;
    }

    /** Shows a notice, or hides it if there is no text. */
    private void show(JTextArea notice, String text) {
        if (!text.equals(notice.getText())) {
            notice.setText(text);
            notice.setVisible(!text.isEmpty());
            revalidate();
        }
    }

    /** Passes the messages of the training on to Swing's thread, without waiting for it. */
    private final class Messages implements TrainingListener {
        // Only for the thread of the training.
        /** When the running generation or round began. */
        private long started;
        /** Whether it was interrupted since then, so that nobody knows how long it takes. */
        private boolean interrupted;
        /** The number that came next at the last message. */
        private int before;

        @Override
        public void progressed(int following, Optional<PlayerRecord> player, Optional<IOException> failed) {
            long now = System.nanoTime();
            boolean finished = following != before;
            long took = finished && !interrupted ? now - started : 0;
            interrupted = !finished;
            before = following;
            started = now;
            EventQueue.invokeLater(() -> {
                lastNanos = took > 0 ? took : lastNanos;
                next = following;
                player.ifPresent(record -> {
                    records.add(record);
                    chart.add(record);
                    history.add(record);
                    choice.add(record);
                    replay.choiceChanged();
                });
                saveFailure = failed.orElse(null);
                update();
            });
        }

        @Override
        public void stateChanged(TrainingService.State state, Throwable failed) {
            if (state == TrainingService.State.RUNNING) {
                started = System.nanoTime();
            }
            EventQueue.invokeLater(() -> {
                if (state == TrainingService.State.CLOSED) {
                    closeFailure = failed;
                } else {
                    failure = failed;
                }
                update();
            });
        }
    }

    // What the user does

    private void startOrPause() {
        if (training.state() == TrainingService.State.RUNNING) {
            training.pause();
        } else if (options.start()) {
            failure = null;
        } else {
            showOptions(true);
        }
        update();
    }

    private boolean optionsShown() {
        return optionsView.isVisible();
    }

    /** Shows the options in place of the network and the progress. */
    private void showOptions(boolean shown) {
        optionsView.setVisible(shown);
        network.setVisible(!shown);
        progress.setVisible(!shown);
        optionsButton.setSelected(shown);
        revalidate();
    }

    private void step(boolean back) {
        if (back) {
            choice.older();
        } else {
            choice.newer();
        }
        showChoice();
    }

    private void latest() {
        choice.latest();
        replay.choiceChanged();
        update();
    }

    private void tour() {
        choice.tour();
        showChoice();
    }

    /** Selects the player that a tour shows now, once for each, so that the user can still select others. */
    private void followTour() {
        PlayerRecord shown = choice.touring() ? choice.current().orElseThrow().record() : null;
        if (shown != toured) {
            toured = shown;
            if (shown != null) {
                select(shown.number());
            }
        }
    }

    private void changeSpeed(boolean up) {
        replay.setSpeed(up ? replay.speed() * 2 : replay.speed() / 2);
        update();
    }

    private void watch(PlayerRecord record) {
        choice.watch(record);
        showChoice();
    }

    private void watchSelected() {
        Players.find(records, selected).ifPresent(this::watch);
    }

    private void showChoice() {
        replay.choiceChanged();
        choice.current().filter(Replay::fromHistory).ifPresent(shown -> select(shown.record().number()));
        update();
    }

    /** Selects a player in the chart and in the list. */
    private void select(int number) {
        selected = number;
        chart.setSelected(number);
        if (history.selected() != number) {
            history.select(number);
        }
        update();
    }

    private void showCard(String name) {
        cards.show(cardPanel, name);
        chartTab.setSelected(name.equals(CHART));
        historyTab.setSelected(name.equals(HISTORY));
        chartTab.setForeground(name.equals(CHART) ? Look.TEXT : Look.MUTED);
        historyTab.setForeground(name.equals(HISTORY) ? Look.TEXT : Look.MUTED);
    }

    private void menu() {
        closeAndLeave(toMenu);
    }

    private void startFromSelected() {
        TrainingSettings settings = training.settings();
        if (Players.find(records, selected).orElse(null) instanceof GenerationRecord record) {
            closeAndLeave(() -> newTraining.accept(
                    new Origin(settings.name(), record.generation(), settings.inputs(), record.best())));
        }
    }

    /** If the last save fails, this screen stays and says so. The next try then leaves it. */
    private void closeAndLeave(Runnable leave) {
        if (closed) {
            leave.run();
        } else {
            close(() -> {
                if (closeFailure == null) {
                    leave.run();
                }
            });
        }
    }

    /**
     * Closes the run in the background. The running generation, or the rounds since the last save, are given up and
     * trained again next time.
     *
     * @param then called on Swing's thread once the run is closed, also if the last save failed
     */
    public void close(Runnable then) {
        if (closed) {
            then.run();
            return;
        }
        if (whenClosed != null) {
            whenClosed.add(then);
            return;
        }
        options.cancelTest();
        whenClosed = new ArrayList<>(List.of(then));
        Background.run("closing", () -> {
            training.close();
            return null;
        }, _ -> closed(), e -> {
            closeFailure = e;
            closed();
        });
        update();
    }

    /**
     * Closes the run because the window closes. This gives up waiting after a short time. If generations are lost, it
     * says so for some seconds first; whoever closes the window again then does not have to wait.
     *
     * @param leave closes the window
     */
    public void quit(Runnable leave) {
        if (closed || lastNotice) {
            if (leaving != null) {
                leaving.stop();
            }
            leave.run();
        } else if (leaving == null) {
            leaving = later(LONGEST_SAVING_MILLIS, () -> showLastNotice(leave));
            close(() -> {
                if (closeFailure == null) {
                    leaving.stop();
                    leave.run();
                } else if (!lastNotice) {
                    showLastNotice(leave);
                }
            });
        }
    }

    private void showLastNotice(Runnable leave) {
        if (method == Method.PPO && saveFailure == null && closeFailure == null) {
            // It is only still learning. The user knew what closing loses, and files are safe at any moment.
            leaving.stop();
            leave.run();
            return;
        }
        lastNotice = true;
        leaving.stop();
        leaving = later(NOTICE_MILLIS, leave);
        update();
    }

    private static Timer later(int millis, Runnable action) {
        Timer timer = new Timer(millis, _ -> action.run());
        timer.setRepeats(false);
        timer.start();
        return timer;
    }

    private void closed() {
        closed = true;
        update();
        whenClosed.forEach(Runnable::run);
    }

    // What the user sees

    void update() {
        TrainingService.State state = training.state();
        boolean closing = whenClosed != null;
        Progress part = training.progress();
        followTour();
        boolean busy = !closing
                && (state == TrainingService.State.RUNNING || state == TrainingService.State.PAUSING);
        status.setText(statusText(state, part));
        progressLine.show(busy ? part.part() : 0);
        replay.setEmptyMessage(closing ? ""
                : method == Method.PPO ? "Press Start to begin. Even the untrained network is shown here, as soon as it"
                + " has played its test games."
                : next > 0 ? "The earlier players are lost. The best player of the next generation appears here."
                : busy ? "The first generation is playing its training games. Its best player appears here as soon as"
                + " they are finished."
                : "No generation is finished yet. Press Start to train the first one.");

        startOrPause.setText(switch (state) {
            case RUNNING -> "Pause";
            case PAUSING -> "Keep training";
            default -> "Start";
        });
        startOrPause.setEnabled(!closing);
        older.setEnabled(choice.hasOlder());
        newer.setEnabled(choice.hasNewer());
        latest.setEnabled(!records.isEmpty());
        tour.setEnabled(!records.isEmpty());
        tour.setForeground(choice.touring() ? Look.CHAMPION : Look.TEXT);
        latest.setForeground(choice.followingLatest() ? Look.TEXT : Look.CHAMPION);
        speed.setText(replay.speed() + "\u00D7");
        slower.setEnabled(replay.speed() > 1);
        faster.setEnabled(replay.speed() < ReplayPanel.HIGHEST_SPEED);
        watch.setEnabled(selected >= 0);
        watch.setText(selected >= 0 ? "Watch " + method.unit() + " " + Look.number(selected) : "Watch");
        startFrom.setEnabled(selected >= 0 && (!closing || closed));
        startFrom.setText(selected >= 0 ? "Start new training from generation " + Look.number(selected)
                : "Start new training from\u2026");
        menu.setEnabled(!closing || closed);
        show(problem, problemText(state));
        options.update(PlayerRecord.champion(records).orElse(null),
                Players.find(records, selected).orElse(null), records.isEmpty() ? null : records.getLast(), lastNanos);
    }

    private String statusText(TrainingService.State state, Progress part) {
        if (lastNotice) {
            return "Closing in a few seconds. Close the window again to leave now.";
        }
        if (closed) {
            return "Closed.";
        }
        if (whenClosed != null) {
            return "Saving\u2026 This can take some seconds if another program uses the files.";
        }
        if (method == Method.PPO) {
            return roundText(state, part) + lossText();
        }
        int finished = part.done();
        int games = part.all();
        String generation = "generation " + Look.number(next);
        String levels = startLevelsRise()
                ? ", start levels 1 to " + training.highestStartLevel() : "";
        String playing = finished < games
                ? generation + ", " + Look.number(finished) + " of " + Look.number(games) + " games" + levels
                : generation + ", testing the best player and saving";
        return switch (state) {
            case RUNNING -> "Training: " + playing + limitText();
            case PAUSING -> "Pausing after this generation: " + playing;
            case FAILED -> "Stopped in " + generation + ".";
            default -> next == 0 ? "Paused before the first generation."
                    : "Paused after generation " + Look.number(next - 1) + ".";
        };
    }

    private String roundText(TrainingService.State state, Progress part) {
        String round = "round " + Look.number(next);
        String doing = part.tested().isEmpty() ? round
                : "test games of " + (part.tested().getAsInt() == 0 ? "the untrained network"
                : "round " + Look.number(part.tested().getAsInt())) + ", " + part.done() + " of " + part.all();
        return switch (state) {
            case RUNNING -> "Training: " + doing + limitText();
            case PAUSING -> "Pausing: " + doing;
            case FAILED -> "Stopped in " + round + ".";
            default -> part.tested().isEmpty() && part.done() > 0 ? "Paused in " + round + "."
                    : next == 1 ? "Paused before the first round." : "Paused after round " + Look.number(next - 1) + ".";
        };
    }

    /** Says what closing would cost, because runs with PPO can only be saved now and then. */
    private String lossText() {
        int lost = training.unsaved();
        String dot = training.state() == TrainingService.State.RUNNING
                || training.state() == TrainingService.State.PAUSING ? ". " : " ";
        return lost == 0 ? "" : dot + "Closing now would lose " + Look.number(lost) + " " + method.units(lost) + ".";
    }

    private String limitText() {
        TrainingService.Limits limits = training.limits();
        List<String> texts = new ArrayList<>();
        limits.last().ifPresent(last -> texts.add("after " + method.unit() + " " + Look.number(last)));
        limits.timeLeft().ifPresent(left -> {
            long minutes = left.plusSeconds(59).toMinutes();
            texts.add(minutes == 0 ? "after this " + method.unit() : "in " + Look.number(minutes) + " min");
        });
        return texts.isEmpty() ? "" : ". Pauses " + String.join(" or ", texts);
    }

    private String problemText(TrainingService.State state) {
        if (closeFailure != null) {
            return Problems.closing(method, closeFailure);
        }
        if (lastNotice) {
            return Problems.givingUp(method, saveFailure);
        }
        if (whenClosed != null && !closed && saveFailure != null) {
            return Problems.lastAttempt(method, saveFailure);
        }
        if (state == TrainingService.State.FAILED && failure != null) {
            return Problems.training(method, failure);
        }
        return saveFailure == null ? "" : Problems.saving(saveFailure);
    }

    /** A thin line that fills up while a generation plays, or up to the next save. */
    private static final class ProgressLine extends JPanel {
        private double part;

        ProgressLine() {
            setPreferredSize(new Dimension(0, 3));
            setBackground(Look.LINE);
        }

        void show(double newPart) {
            if (newPart != part) {
                part = newPart;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            g.setColor(Look.TEST_SCORE);
            g.fillRect(0, 0, (int) Math.round(getWidth() * part), getHeight());
        }
    }

    @Override
    public boolean requestFocusInWindow() {
        return startOrPause.requestFocusInWindow();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        timer.start();
    }

    @Override
    public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }
}
