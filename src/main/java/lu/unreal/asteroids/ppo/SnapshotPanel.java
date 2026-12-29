package lu.unreal.asteroids.ppo;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import lu.unreal.asteroids.ui.StepClock;
import lu.unreal.asteroids.ui.WorldPainter;
import lu.unreal.asteroids.world.World;
import lu.unreal.omnius.neat.SeededRandom;
import lu.unreal.omnius.ppo.Policy;

/**
 * Plays the snapshots of a training. Every snapshot plays the same games, so that they can be compared. New snapshots of a
 * training that is still running appear after each game.
 */
@SuppressWarnings("serial") // never serialized
final class SnapshotPanel extends JPanel {
    private static final long GAME_SEED = 0x3A7C_5EEDL;
    private static final int TIMER_MILLIS = 10;
    private static final long BREAK_NANOS = 1_000_000_000;
    private static final long LONGEST_WORK_NANOS = 8_000_000;
    private static final int HIGHEST_SPEED = 16;
    /** How many rounds before a snapshot count for its average points. */
    private static final int ROUNDS_FOR_AVERAGE = 20;
    private static final Color BACKGROUND = new Color(0x0D0F14);
    private static final Color TEXT = new Color(0xEFEFEF);
    private static final Color SHADE = new Color(0, 0, 0, 150);

    private final PpoFolder folder;
    private final PpoSetup setup;
    private final WorldPainter painter = new WorldPainter();
    private final StepClock clock = new StepClock();
    private final Timer timer = new Timer(TIMER_MILLIS, _ -> tick(System.nanoTime()));
    private final JLabel title = label(18);
    private final JLabel score = label(18);
    private final JLabel speedLabel = label(14);
    private final JSlider slider = new JSlider(0, 0, 0);
    private final JCheckBox sampling = checkBox("Draw actions as in training");
    private final JCheckBox advancing = checkBox("Later snapshot after each game");
    private List<Integer> snapshots;
    /** Which of the snapshots plays. */
    private int position;
    private Policy policy;
    private PolicyPilot pilot;
    private World world;
    private int game;
    private int speed = 1;
    private boolean inBreak;
    private long endedAt;
    /** Whether the program moves the slider, and not the person. */
    private boolean adjusting;

    /** @param round the snapshot to begin with, or -1 for the latest */
    SnapshotPanel(PpoFolder folder, int round) throws IOException {
        super(new BorderLayout());
        this.folder = folder;
        setup = folder.setup();
        snapshots = folder.snapshots();
        if (snapshots.isEmpty()) {
            throw new IOException("The training has no snapshots yet");
        }
        setBackground(BACKGROUND);
        JPanel caption = new JPanel(new BorderLayout(12, 0));
        caption.setBackground(BACKGROUND);
        caption.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        caption.add(title);
        caption.add(score, BorderLayout.EAST);
        add(caption, BorderLayout.NORTH);
        add(new FieldView());
        add(controls(), BorderLayout.SOUTH);
        key("LEFT", () -> choose(position - 1));
        key("RIGHT", () -> choose(position + 1));
        key("HOME", () -> choose(0));
        key("END", () -> choose(snapshots.size() - 1));
        key("UP", () -> setSpeed(speed * 2));
        key("DOWN", () -> setSpeed(speed / 2));
        key("N", () -> startGame(game + 1));
        setSpeed(1);
        int start = round < 0 ? snapshots.size() - 1 : snapshots.indexOf(round);
        if (start < 0) {
            throw new IOException("There is no snapshot after round " + round + ", only after " + snapshots);
        }
        position = start;
        load();
        showSnapshots();
        startGame(0);
    }

    private JPanel controls() {
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        buttons.setOpaque(false);
        buttons.add(button("Earlier", () -> choose(position - 1)));
        buttons.add(button("Later", () -> choose(position + 1)));
        buttons.add(button("Slower", () -> setSpeed(speed / 2)));
        buttons.add(speedLabel);
        buttons.add(button("Faster", () -> setSpeed(speed * 2)));
        buttons.add(button("Next game", () -> startGame(game + 1)));
        sampling.addActionListener(_ -> startGame(game));
        buttons.add(sampling);
        buttons.add(advancing);
        slider.setOpaque(false);
        slider.setFocusable(false);
        slider.addChangeListener(_ -> {
            if (!adjusting && !slider.getValueIsAdjusting()) {
                choose(slider.getValue());
            }
        });
        JPanel all = new JPanel(new BorderLayout());
        all.setBackground(BACKGROUND);
        all.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        all.add(slider);
        all.add(buttons, BorderLayout.SOUTH);
        return all;
    }

    private static JLabel label(int size) {
        JLabel label = new JLabel(" ");
        label.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, size));
        label.setForeground(TEXT);
        return label;
    }

    private static JCheckBox checkBox(String text) {
        JCheckBox box = new JCheckBox(text);
        box.setOpaque(false);
        box.setForeground(TEXT);
        // Keys belong to the panel.
        box.setFocusable(false);
        return box;
    }

    private static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.setFocusable(false);
        button.addActionListener(_ -> action.run());
        return button;
    }

    private void key(String key, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    /** Switches to another snapshot, which plays the same game from the start. */
    void choose(int newPosition) {
        int chosen = Math.clamp(newPosition, 0, snapshots.size() - 1);
        if (chosen != position) {
            int before = position;
            position = chosen;
            try {
                load();
            } catch (IOException | IllegalArgumentException e) {
                position = before;
                title.setText("Can't be read: " + e.getMessage());
                return;
            }
            showSnapshots();
            startGame(game);
        }
    }

    private void load() throws IOException {
        int round = snapshots.get(position);
        policy = folder.policy(round);
        double points = folder.averagePoints(round, ROUNDS_FOR_AVERAGE);
        title.setText(String.format(Locale.ENGLISH, "After round %,d  (snapshot %d of %d)%s", round, position + 1,
                snapshots.size(), Double.isNaN(points) ? "" : String.format(Locale.ENGLISH,
                        ", about %,.0f points in training", points)));
    }

    private void showSnapshots() {
        adjusting = true;
        slider.setMaximum(snapshots.size() - 1);
        slider.setValue(position);
        adjusting = false;
    }

    void setSpeed(int newSpeed) {
        speed = Math.clamp(newSpeed, 1, HIGHEST_SPEED);
        painter.setSpeed(speed);
        speedLabel.setText(speed + "\u00D7");
    }

    /** Chooses between the most likely actions and drawn ones. */
    void setSampling(boolean drawn) {
        sampling.setSelected(drawn);
        startGame(game);
    }

    private void startGame(int number) {
        game = number;
        inBreak = false;
        clock.restart();
        pilot = new PolicyPilot(policy, setup.stepsPerDecision(), sampling.isSelected());
        world = new World(SeededRandom.derived(GAME_SEED, number).nextLong(), 0, setup.rules());
        updateScore();
        repaint();
    }

    /** The running game. */
    World world() {
        return world;
    }

    /** After how many rounds the snapshot was made that plays. */
    int round() {
        return snapshots.get(position);
    }

    private boolean finished() {
        return world.gameOver() || world.steps() >= setup.maxSteps();
    }

    /** Plays the steps that are due, or starts the next game. */
    void tick(long nowNanos) {
        if (inBreak) {
            if (nowNanos - endedAt >= BREAK_NANOS) {
                next();
            }
            return;
        }
        int due = clock.dueSteps(nowNanos, speed);
        long workStart = System.nanoTime();
        for (int i = 0; i < due && !finished(); i++) {
            world.step(pilot.decide(world));
            if (System.nanoTime() - workStart > LONGEST_WORK_NANOS) {
                break; // Too much for this computer, so the game runs slower.
            }
        }
        if (due > 0) {
            updateScore();
            repaint();
        }
        if (finished()) {
            inBreak = true;
            endedAt = nowNanos;
        }
    }

    private void next() {
        try {
            List<Integer> found = new ArrayList<>(folder.snapshots());
            // The one that plays is always among them, because snapshots are never deleted.
            int same = found.indexOf(round());
            if (same >= 0) {
                snapshots = found;
                position = same;
                showSnapshots();
            }
        } catch (IOException e) {
            // Then the new ones appear later.
        }
        game++;
        if (advancing.isSelected() && position + 1 < snapshots.size()) {
            choose(position + 1);
        } else {
            startGame(game);
        }
    }

    private void updateScore() {
        int seconds = (int) world.seconds();
        score.setText(String.format(Locale.ENGLISH, "%,d points   %d:%02d", world.score(), seconds / 60, seconds % 60));
    }

    @Override
    public void addNotify() {
        super.addNotify();
        clock.restart();
        timer.start();
    }

    @Override
    public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }

    private final class FieldView extends JComponent {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            painter.paintField(g2, world, getWidth(), getHeight());
            if (inBreak) {
                g2.setColor(SHADE);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(TEXT);
                g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 22));
                String text = world.gameOver() ? "Ship destroyed" : "Time is up";
                FontMetrics metrics = g2.getFontMetrics();
                g2.drawString(text, (getWidth() - metrics.stringWidth(text)) / 2, getHeight() / 2);
            }
            g2.dispose();
        }
    }
}
