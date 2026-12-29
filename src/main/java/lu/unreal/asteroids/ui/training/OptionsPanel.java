package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import lu.unreal.asteroids.ppo.Penalties;
import lu.unreal.asteroids.ppo.PpoLearning;
import lu.unreal.asteroids.training.Evaluation;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.HitRateReward;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.PpoRunSettings;
import lu.unreal.asteroids.training.RoundRecord;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.Seeds;
import lu.unreal.asteroids.training.Selection;
import lu.unreal.asteroids.training.TrainingLimit;
import lu.unreal.asteroids.training.TrainingService;
import lu.unreal.asteroids.training.TrainingSettings;

/** What a training rarely needs: limits, the load on the computer, a test of its players, and where it is stored. */
@SuppressWarnings("serial") // never serialized
final class OptionsPanel extends JPanel implements Scrollable {
    private static final int GAP = 8;
    private static final int SIDE = 12;
    private static final int LONGEST_MINUTES = 1_000_000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** Plays the games of a test, see {@link Evaluation#of}. */
    interface Tester {
        Evaluation test(PlayerRecord player, TrainingSettings settings, IntConsumer progress, BooleanSupplier cancelled);
    }

    private final Training training;
    private final IntConsumer threadsChanged;
    private final Tester tester;
    /** The best player so far, or {@code null}. */
    private PlayerRecord best;
    /** The player that the user has selected, or {@code null}. */
    private PlayerRecord selected;

    /** "generation" or "round". */
    private final String unit;
    private final Limit generations;
    private final Limit minutes = new Limit("limitMinutes", "Minutes", LONGEST_MINUTES);
    private final JButton apply = Look.button("Use these from now on", this::start);
    private final int mostThreads;
    private final JLabel threads = Look.label("", Font.PLAIN, 14, Look.TEXT);
    private final JButton fewer = Look.button("\u2212", () -> changeThreads(-1));
    private final JButton more = Look.button("+", () -> changeThreads(1));
    private final JButton testBest = Look.button("", () -> test(best));
    private final JButton testSelected = Look.button("", () -> test(selected));
    private final JButton cancel = Look.button("Cancel", this::cancelTest);
    private final JTextArea result = text("testResult", Look.TEXT);
    private final JTextArea details = text("details", Look.TEXT);

    private Consumer<Boolean> onSampling = _ -> { };

    /** The running test, or {@code null}. */
    private Test test;

    /** A running test of a player. */
    private record Test(int number, AtomicInteger finishedGames, AtomicBoolean cancelled) {
    }

    /**
     * Creates the panel. It shows nothing useful before the first {@link #update}.
     *
     * @param threadsChanged told how many games are played at the same time, once the user has changed it
     * @param asteroidPoints whether the replay shows the points for destroyed asteroids now
     * @param asteroidPointsChanged told whether to show them, once the user has changed it
     */
    OptionsPanel(Training training, IntConsumer threadsChanged, boolean asteroidPoints,
                 Consumer<Boolean> asteroidPointsChanged, Tester tester) {
        super(new Stack());
        this.training = training;
        this.threadsChanged = threadsChanged;
        this.tester = tester;
        Method method = training.settings().method();
        unit = method.unit();
        generations = new Limit("limitGenerations", method == Method.PPO ? "Rounds" : "Generations", Integer.MAX_VALUE);
        mostThreads = Math.max(Runtime.getRuntime().availableProcessors(), training.threads());
        setBackground(Look.BACKGROUND);

        add(heading("Pause by itself"));
        add(paragraph("Training pauses once it reaches a limit. Every Start counts anew. Without limits, it goes on until"
                + " you press Pause."));
        add(generations);
        add(minutes);
        apply.setName("applyLimits");
        add(row(apply));

        add(heading("Use of the computer"));
        add(paragraph("How many games are played at the same time. Fewer leave more of the computer to other programs."
                + " Training is slower then, but gives the same results."));
        threads.setName("threads");
        fewer.setName("fewerThreads");
        more.setName("moreThreads");
        add(row(fewer, threads, more));

        add(heading("Replay"));
        JCheckBox points = Look.checkBox("asteroidPoints", "Show the points for destroyed asteroids");
        points.setSelected(asteroidPoints);
        points.addActionListener(_ -> asteroidPointsChanged.accept(points.isSelected()));
        add(row(points));
        if (method == Method.PPO) {
            JCheckBox sampling = Look.checkBox("sampling", "Try things out, as in training");
            sampling.setToolTipText("In training, the network draws each decision by its probability. In test games it"
                    + " always takes the most likely one");
            sampling.addActionListener(_ -> onSampling.accept(sampling.isSelected()));
            add(row(sampling));
        }

        add(heading("Test a player"));
        add(paragraph("Compares a player with a simple script that only spins and fires, in " + Seeds.EVALUATION_GAMES
                + " games that training never uses. Training can go on meanwhile, and the run stays as it is. Select a "
                + unit + " in the chart or the history to test that one. Longer games give more"
                + " points, so compare players of different trainings by the games of " + Evaluation.COMMON_MINUTES
                + " minutes."));
        testBest.setName("testBest");
        testSelected.setName("testSelected");
        cancel.setName("cancelTest");
        add(row(testBest));
        add(row(testSelected));
        add(row(cancel));
        add(result);

        add(heading("This run"));
        details.setFocusable(true); // so that the folder can be copied
        add(details);
    }

    /** Sets who hears whether players try things out in replays. Only runs with PPO offer it. */
    void onSampling(Consumer<Boolean> listener) {
        onSampling = listener;
    }

    private static JLabel heading(String text) {
        JLabel heading = Look.label(text, Font.BOLD, 15, Look.TEXT);
        heading.setBorder(BorderFactory.createEmptyBorder(2 * GAP, SIDE, 0, SIDE));
        return heading;
    }

    private static JTextArea paragraph(String text) {
        JTextArea area = text(null, Look.MUTED);
        area.setText(text);
        return area;
    }

    private static JTextArea text(String name, Color color) {
        JTextArea area = Look.paragraph(color);
        area.setName(name);
        area.setBorder(BorderFactory.createEmptyBorder(GAP / 2, SIDE, GAP / 2, SIDE));
        return area;
    }

    private static JPanel row(JComponent... parts) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, GAP, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(GAP / 2, SIDE - GAP, GAP / 2, 0));
        for (JComponent part : parts) {
            row.add(part);
        }
        return row;
    }

    /** A field for a number that can be left empty. */
    private final class Limit extends JPanel {
        final JTextField input;
        final JLabel error = Look.label("", Font.PLAIN, 13, Look.ERROR);
        final int highest;

        Limit(String name, String label, int highest) {
            super(new BorderLayout(GAP, 0));
            this.highest = highest;
            input = Look.input(name, "", 7);
            input.addActionListener(_ -> {
                if (apply.isEnabled()) {
                    start();
                } else {
                    number();
                }
            });
            error.setName(name + "Error");
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(GAP / 2, SIDE, GAP / 2, SIDE));
            JLabel title = Look.label(label, Font.PLAIN, 14, Look.MUTED);
            title.setPreferredSize(new Dimension(84, title.getPreferredSize().height));
            title.setLabelFor(input);
            JPanel left = new JPanel(new BorderLayout());
            left.setOpaque(false);
            left.add(title, BorderLayout.WEST);
            left.add(input);
            add(left, BorderLayout.WEST);
            add(error, BorderLayout.SOUTH);
        }

        /** Returns the number, 0 if there is none, or -1 after saying what is wrong with it. */
        int number() {
            String text = input.getText().strip();
            int number = -1;
            try {
                number = text.isEmpty() ? 0 : Integer.parseInt(text);
            } catch (NumberFormatException e) {
                // Same message as for a number out of range.
            }
            boolean right = text.isEmpty() || number >= 1 && number <= highest;
            error.setText(right ? "" : String.format(Locale.ENGLISH, "From 1 to %,d, or empty", highest));
            return right ? number : -1;
        }
    }

    /** Starts the training with the limits of the form. Returns false if one of them is wrong, which is then shown. */
    boolean start() {
        int newGenerations = generations.number();
        int newMinutes = minutes.number();
        if (newGenerations < 0 || newMinutes < 0) {
            return false;
        }
        training.start(new TrainingLimit(newGenerations == 0 ? OptionalInt.empty() : OptionalInt.of(newGenerations),
                newMinutes == 0 ? Optional.empty() : Optional.of(Duration.ofMinutes(newMinutes))));
        return true;
    }

    private void changeThreads(int by) {
        int changed = Math.clamp(training.threads() + by, 1, mostThreads);
        training.setThreads(changed);
        threadsChanged.accept(changed);
        updateThreads();
    }

    private void updateThreads() {
        int now = training.threads();
        threads.setText(now + " of " + mostThreads);
        fewer.setEnabled(now > 1);
        more.setEnabled(now < mostThreads);
    }

    private void test(PlayerRecord record) {
        Test started = new Test(record.number(), new AtomicInteger(), new AtomicBoolean());
        test = started;
        TrainingSettings settings = training.settings();
        Background.run("testing a player", () -> {
            Thread.currentThread().setPriority(Thread.MIN_PRIORITY);
            try {
                return Optional.of(tester.test(record, settings,
                        started.finishedGames::set, started.cancelled::get));
            } catch (CancellationException e) {
                return Optional.<Evaluation>empty();
            }
        }, evaluation -> finished(
                evaluation.map(found -> describe(settings.method(), record.number(), found)).orElse("Cancelled."),
                false), e -> finished(e instanceof IllegalArgumentException
                ? "This player can't be tested, because it was made by another version of the game."
                : "The test failed. Details: " + e, true));
        updateTest();
    }

    /** Stops the running test, if there is one. */
    void cancelTest() {
        if (test != null) {
            test.cancelled.set(true);
            updateTest();
        }
    }

    private void finished(String text, boolean problem) {
        test = null;
        result.setForeground(problem ? Look.ERROR : Look.TEXT);
        result.setText(text);
        updateTest();
        revalidate();
    }

    static String describe(Method method, int number, Evaluation evaluation) {
        StringBuilder text = new StringBuilder((method == Method.PPO ? "Round " : "Generation ") + Look.number(number));
        for (Evaluation.Comparison games : evaluation.comparisons()) {
            text.append("\n\nGames of at most ").append(games.minutes())
                    .append(games.minutes() == 1 ? " minute" : " minutes")
                    .append(games.isCommon() ? ", to compare players of all runs with the same mode:"
                            : ", as in this run:")
                    .append("\nPlayer: ").append(describe(games.player()))
                    .append("\nScript: ").append(describe(games.spinAndFire())).append("\n")
                    .append(games.ratio().isEmpty() ? "The script has no points, so there is no factor."
                            : String.format(Locale.ENGLISH, "The player has %.2f times the points of the script.",
                                    games.ratio().getAsDouble()));
        }
        return text.toString();
    }

    private static String describe(Evaluation.Result result) {
        return String.format(Locale.ENGLISH, "%,.0f points and %.0f seconds on average, %.0f%% of its shots hit",
                result.score(), result.seconds(),                100 * result.hitRate());
    }

    private void updateTest() {
        testBest.setText(best == null ? "Test the best player"
                : "Test " + unit + " " + Look.number(best.number())
                + (training.settings() instanceof RunSettings neat && neat.risingStartLevels()
                        ? " (best from level 1)" : " (best)"));
        testBest.setEnabled(test == null && best != null);
        testSelected.setText(selected == null ? "Test the selected one"
                : "Test " + unit + " " + Look.number(selected.number()));
        testSelected.setEnabled(test == null && selected != null);
        cancel.setEnabled(test != null && !test.cancelled.get());
        if (test != null) {
            result.setForeground(Look.TEXT);
            setText(result, test.cancelled.get() ? "Stopping the test\u2026" : "Testing " + unit + " "
                    + Look.number(test.number) + ": " + test.finishedGames + " of " + Evaluation.GAMES + " games");
        }
    }

    /**
     * Shows what has changed.
     *
     * @param newBest the best player so far, or {@code null}
     * @param newSelected the player that the user has selected, or {@code null}
     * @param newest the last player, or {@code null}
     * @param lastNanos how long the last generation or round took, or 0 if that is not known
     */
    void update(PlayerRecord newBest, PlayerRecord newSelected, PlayerRecord newest, long lastNanos) {
        best = newBest;
        selected = newSelected;
        apply.setEnabled(training.state() == TrainingService.State.RUNNING);
        updateThreads();
        updateTest();
        setText(details, details(newSelected == null ? newest : newSelected, lastNanos));
    }

    private String details(PlayerRecord record, long lastNanos) {
        TrainingSettings settings = training.settings();
        StringBuilder text = new StringBuilder("Folder: ").append(training.folder())
                .append("\nStarted: ").append(TIME.format(settings.created().atZone(ZoneId.systemDefault())))
                .append("\nMethod: ").append(settings.method()).append(", ").append(settings.method().description())
                .append("\nSeed: ").append(settings.seed());
        switch (settings) {
            case RunSettings neat -> addNeat(text, neat, (GenerationRecord) record);
            case PpoRunSettings ppo -> addPpo(text, ppo, (RoundRecord) record);
        }
        if (lastNanos > 0) {
            text.append(String.format(Locale.ENGLISH, "\n\nThe last %s took %.1f seconds.", unit, lastNanos / 1e9));
        }
        return text.toString();
    }

    private static String penalty(int points) {
        return points == 0 ? "none" : Look.number(points) + " points";
    }

    private static void addPpo(StringBuilder text, PpoRunSettings settings, RoundRecord record) {
        PpoLearning learning = settings.learning();
        text.append("\nMode: ").append(settings.mode().label())
                .append("\nLongest game in minutes: ").append(settings.gameMinutes())
                .append("\nInputs: ").append(settings.inputs().label()).append(", ")
                .append(settings.inputs().description())
                .append("\nHidden layers: ").append(PpoLearning.text(learning.layers()))
                .append("\nSteps of the game per decision: ").append(settings.stepsPerDecision())
                .append("\nRounds between saves: ").append(settings.roundsBetweenSaves())
                .append("\nGames side by side: ").append(learning.worlds())
                .append("\nDecisions of each game in a round: ").append(learning.stepsPerRound())
                .append("\nLearning rate: ").append(PpoLearning.text(learning.learningRate()))
                .append("\nReward for trying things out: ").append(PpoLearning.text(learning.entropyBonus()))
                .append("\nBoth fall to a tenth: ").append(learning.plannedRounds() == 0 ? "never"
                        : "during " + Look.number(learning.plannedRounds()) + " rounds")
                .append("\nDiscount: ").append(PpoLearning.text(learning.discount()))
                .append("\nAdvantage decay: ").append(PpoLearning.text(learning.advantageDecay()))
                .append("\nPasses over each round: ").append(learning.epochs())
                .append("\nMinibatches: ").append(learning.minibatches())
                .append("\nPenalty for losing the ship, only for learning: ")
                .append(penalty(settings.penalties().shipLost()))
                .append("\nPenalty for changing between left and right, only for learning: ")
                .append(penalty(settings.penalties().turnChange()))
                .append("\nPenalty per second of touching an asteroid, only for learning: ")
                .append(penalty(settings.penalties().closeness()));
        if (settings.penalties().closeness() > 0) {
            text.append("\nIt falls to 0 at a free space of: ").append(settings.penalties().closenessDistance());
        }
        if (!settings.penalties().equals(Penalties.NONE)) {
            text.append("\nPenalties count: ").append(settings.penalties().afterRound() == 0 ? "from the start"
                    : "after round " + Look.number(settings.penalties().afterRound()));
        }
        if (record != null) {
            text.append("\n\nRound ").append(Look.number(record.round()))
                    .append("\nTest score, average points in ").append(settings.testGames()).append(" games: ")
                    .append(Look.number(record.testScore()))
                    .append("\nPoints per minute in training since the player before: ")
                    .append(Double.isNaN(record.pointsPerMinute()) ? "not known"
                            : Look.number(record.pointsPerMinute()))
                    .append("\nHas played: ").append(HistoryTableModel.duration(
                            settings.minutesPlayed(record.round())));
        }
    }

    private void addNeat(StringBuilder text, RunSettings settings, GenerationRecord record) {
        text.append("\nPlayers per generation: ").append(Look.number(settings.population()))
                .append("\nGames per player: ").append(settings.gamesPerPlayer())
                .append("\nLongest game in minutes: ").append(settings.gameMinutes())
                .append("\nInputs: ").append(settings.evolution().inputs().label()).append(", ")
                .append(settings.evolution().inputs().description())
                .append(settings.origin().map(origin -> "\nStarted from: generation "
                        + Look.number(origin.generation()) + " of \u201c" + origin.run() + "\u201d, inputs "
                        + origin.inputs().label()).orElse("\nConnections of each first network: "
                        + (settings.evolution().startsWithAll() ? "all"
                        : settings.evolution().startingConnections())))
                .append("\nProbability of a new node: ").append(settings.evolution().addNode())
                .append("\nProbability of a new connection: ").append(settings.evolution().addConnection())
                .append("\nWeight nudge: ").append(settings.evolution().weightNudge());
        HitRateReward reward = settings.evolution().hitRateReward();
        text.append("\nReward for aiming: ")
                .append(reward.isOn() ? "hit rate to the power of " + reward.power() : "off");
        Selection selection = settings.evolution().selection();
        text.append("\nSurvivors per species: ").append(selection.survivorsPerSpecies())
                .append("\nExtra games for the best: ")
                .append(selection.hasExtraGames() ? Selection.EXTRA_GAMES + " for each of the best "
                        + Look.number(selection.playersWithExtraGames()) + " players" : "off")
                .append("\nTraining games: ")
                .append(selection.sameGames() ? "the same in every generation" : "new ones in every generation");
        text.append("\nMode: ").append(settings.mode().label());
        boolean rising = settings.risingStartLevels();
        if (rising) {
            text.append("\nStart levels: rising, now from 1 to ").append(training.highestStartLevel());
        }
        if (record != null) {
            text.append("\n\nGeneration ").append(Look.number(record.generation()))
                    .append(rising ? "\nTest score from level 1: " : "\nTest score: ").append(Look.number(record.testScore()))
                    .append(reward.isOn() ? "\nBest fitness \u00D7 hits, not points" : "\nBest fitness")
                    .append(selection.hasExtraGames() ? ", average of " + settings.gamesOfTheBest() + " games: "
                            : ": ")
                    .append(Look.number(record.bestFitness()))
                    .append(reward.isOn() ? "\nAverage fitness \u00D7 hits, not points: " : "\nAverage fitness: ")
                    .append(Look.number(record.averageFitness()))
                    .append("\nSpecies: ").append(record.species());
            if (rising) {
                text.append("\nHighest start level: ").append(record.startLevel())
                        .append("\nPoints from there, in 10 other games: ").append(Look.number(record.startLevelScore()));
            }
        }
    }

    /** Keeps the marked text while nothing changes. */
    private void setText(JTextArea area, String text) {
        if (!text.equals(area.getText())) {
            area.setText(text);
            revalidate();
        }
    }

    // Scrolling: only up and down, because the text wraps

    /** The height depends on the width, which the scroll pane decides. */
    @Override
    public Dimension getPreferredSize() {
        if (getParent() instanceof JViewport viewport && viewport.getWidth() != getWidth()) {
            setSize(viewport.getWidth(), getHeight());
        }
        return super.getPreferredSize();
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 24;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return visible.height;
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
