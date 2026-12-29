package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.LongSupplier;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.RoundRecord;
import lu.unreal.asteroids.training.TrainingGame;
import lu.unreal.asteroids.training.TrainingSettings;
import lu.unreal.asteroids.ui.StepClock;
import lu.unreal.asteroids.ui.WorldPainter;

/**
 * Plays the chosen replay in real time, over and over, and shows the network of its player at work. It runs on Swing's
 * thread, while the panel is in a window, no matter whether that has the focus.
 */
@SuppressWarnings("serial") // never serialized
public final class ReplayPanel extends JPanel {
    private static final int TIMER_MILLIS = 10;
    private static final long BREAK_NANOS = 1_000_000_000;
    /** After this time, a timer tick makes no more steps, so that Swing's thread stays free for the user. */
    private static final long LONGEST_WORK_NANOS = 8_000_000;
    static final int HIGHEST_SPEED = 16;
    private static final Color SHADE = new Color(0, 0, 0, 150);

    private final ReplayChoice choice;
    private final TrainingSettings settings;
    private final NetworkPanel networkView;
    private final LongSupplier workClock;
    private final WorldPainter painter = new WorldPainter();
    private final StepClock clock = new StepClock();
    private final Timer timer = new Timer(TIMER_MILLIS, _ -> tick(System.nanoTime()));
    private final JLabel title = Look.label(" ", Font.BOLD, 18, Look.TEXT);
    private final JLabel subtitle = Look.label(" ", Font.PLAIN, 13, Look.MUTED);
    private final JLabel score = Look.label("", Font.PLAIN, 18, Look.TEXT);
    /** What is being played, or {@code null} before the first player. */
    private Replay replay;
    private Player player;
    /** The running game, or {@code null} if there is none to show. */
    private TrainingGame game;
    /** Shown instead of a game. */
    private String message = "";
    /** When the game ended. Only valid if {@link #inBreak}. */
    private long endedAt;
    private boolean inBreak;
    /** How many times faster than real time the replays run. */
    private int speed = 1;
    /** Whether players of a run with PPO try things out as in training. */
    private boolean sampling;

    /**
     * Creates a panel that shows the current choice.
     *
     * @param settings those of the run, whose rules can differ from those of a normal game
     * @param networkView shows the network of the player
     */
    public ReplayPanel(ReplayChoice choice, TrainingSettings settings, NetworkPanel networkView) {
        this(choice, settings, networkView, System::nanoTime);
    }

    /** @param workClock measures how long the steps of a tick take */
    ReplayPanel(ReplayChoice choice, TrainingSettings settings, NetworkPanel networkView, LongSupplier workClock) {
        super(new BorderLayout());
        this.workClock = workClock;
        this.choice = choice;
        this.settings = settings;
        this.networkView = networkView;
        title.setName("title");
        subtitle.setName("subtitle");
        setBackground(Color.BLACK);
        JPanel text = new JPanel(new BorderLayout());
        text.setOpaque(false);
        text.add(title, BorderLayout.NORTH);
        text.add(subtitle, BorderLayout.SOUTH);
        JPanel caption = new JPanel(new BorderLayout(12, 0));
        caption.setBackground(Look.BACKGROUND);
        caption.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        caption.add(text);
        caption.add(score, BorderLayout.EAST);
        add(caption, BorderLayout.NORTH);
        add(new FieldView());
        choiceChanged();
    }

    /** Switches to the chosen replay, unless it is already running. */
    public void choiceChanged() {
        Replay chosen = choice.current().orElse(null);
        if (chosen != replay) {
            start(chosen);
        }
    }

    int speed() {
        return speed;
    }

    /** Sets the speed of this and all following replays. It changes the time a game takes, but not the game. */
    void setSpeed(int newSpeed) {
        speed = Math.clamp(newSpeed, 1, HIGHEST_SPEED);
        painter.setSpeed(speed);
    }

    /** Sets whether the points for destroyed asteroids are shown. */
    void setAsteroidPoints(boolean shown) {
        painter.setAsteroidPoints(shown);
        repaint();
    }

    /** Sets whether players of a run with PPO try things out, instead of doing what they find best. */
    void setSampling(boolean on) {
        sampling = on;
        if (replay != null) {
            start(replay);
        }
    }

    /** Sets what is shown before the first player. */
    void setEmptyMessage(String text) {
        if (replay == null && !text.equals(message)) {
            message = text;
            repaint();
        }
    }

    private void start(Replay next) {
        replay = next;
        inBreak = false;
        clock.restart();
        title.setText(title(next));
        subtitle.setText(subtitle(next));
        try {
            player = next.record() instanceof RoundRecord round ? round.newPlayer(settings, sampling)
                    : next.record().newPlayer(settings);
            game = newGame(next, player);
            networkView.show(player);
        } catch (IllegalArgumentException e) {
            game = null;
            networkView.clear();
            message = "This player can't be shown, because it was made by another version of the game.";
        }
        updateScore();
        repaint();
    }

    private String title(Replay next) {
        int number = next.record().number();
        return settings.method() == Method.NEAT ? "Generation " + number
                : "Round " + number + (number == 0 ? ": untrained" : "");
    }

    private String subtitle(Replay next) {
        if (settings.method() == Method.NEAT) {
            return next.fromHistory() ? "Test game, the same for all generations"
                    : "Live: repeats its first training game";
        }
        return (next.fromHistory() ? "Test game 1, the same for all rounds"
                : "Live: test game " + (next.testGame() + 1) + " of " + settings.testGames())
                + (sampling ? ", but trying things out" : "");
    }

    /** The only place where replays start, so that they all use the rules and limits of the training. */
    private TrainingGame newGame(Replay replay, Player player) {
        return new TrainingGame(replay.seed(), settings, player, settings.maxSteps());
    }

    /** The running game. */
    Optional<TrainingGame> game() {
        return Optional.ofNullable(game);
    }

    String message() {
        return message;
    }

    /** Plays the steps that are due, or starts the next replay. */
    void tick(long nowNanos) {
        if (game == null) {
            if (replay != null && choice.followingLatest()) {
                choice.replayEnded();
                choiceChanged();
            }
            return;
        }
        if (inBreak) {
            if (nowNanos - endedAt >= BREAK_NANOS && choice.replayEnded()) {
                start(choice.current().orElseThrow());
            }
            return;
        }
        int due = clock.dueSteps(nowNanos, speed);
        long workStart = workClock.getAsLong();
        for (int i = 0; i < due && !game.finished(); i++) {
            game.step();
            if (workClock.getAsLong() - workStart > LONGEST_WORK_NANOS) {
                // Too much for this computer: the other steps are dropped, and the replay runs slower.
                break;
            }
        }
        if (due > 0) {
            networkView.show(player);
            updateScore();
            repaint();
        }
        if (game.finished()) {
            inBreak = true;
            endedAt = nowNanos;
        }
    }

    private void updateScore() {
        if (game == null) {
            score.setText("");
        } else {
            int seconds = (int) game.world().seconds();
            score.setText(String.format(Locale.ENGLISH, "%,d points   %d:%02d", game.world().score(), seconds / 60,
                    seconds % 60));
        }
    }

    private String ending() {
        if (game.world().gameOver()) {
            return "Ship destroyed";
        }
        return game.outOfTime() ? "Time is up" : "Stopped: too long without a hit";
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
            Graphics2D g2 = Look.smooth(g);
            if (game != null) {
                painter.paintField(g2, game.world(), getWidth(), getHeight());
                if (inBreak) {
                    g2.setColor(SHADE);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    paintText(g2, ending(), 22, Look.TEXT);
                }
            } else {
                g2.setColor(Color.BLACK);
                g2.fillRect(0, 0, getWidth(), getHeight());
                paintText(g2, message, 16, Look.MUTED);
            }
            g2.dispose();
        }

        private void paintText(Graphics2D g, String text, int size, Color color) {
            g.setFont(Look.font(Font.PLAIN, size));
            g.setColor(color);
            FontMetrics metrics = g.getFontMetrics();
            List<String> lines = Text.wrap(text, metrics, getWidth() - 40);
            int y = (getHeight() - lines.size() * metrics.getHeight()) / 2 + metrics.getAscent();
            for (String line : lines) {
                g.drawString(line, (getWidth() - metrics.stringWidth(line)) / 2, y);
                y += metrics.getHeight();
            }
        }
    }
}
