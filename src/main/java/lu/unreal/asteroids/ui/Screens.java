package lu.unreal.asteroids.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.nio.file.Path;
import javax.swing.JComponent;
import javax.swing.JPanel;
import lu.unreal.asteroids.training.Origin;
import lu.unreal.asteroids.training.SavedPlayers;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.ui.training.NewTrainingPanel;
import lu.unreal.asteroids.ui.training.PlayersPanel;
import lu.unreal.asteroids.ui.training.RunListPanel;
import lu.unreal.asteroids.ui.training.Session;
import lu.unreal.asteroids.ui.training.TrainingScreen;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;

/** Shows one screen of the game at a time, first the start menu. It needs no window, so that tests can use it. */
@SuppressWarnings("serial") // never serialized
public final class Screens extends JPanel {
    private final Session session;
    private final Runnable leave;
    /** The training on the screen, or {@code null}. */
    private TrainingScreen training;

    /**
     * Shows the start menu.
     *
     * @param runs the folder with the training runs; it does not have to exist
     * @param leave ends the program
     */
    public Screens(Path runs, Runnable leave) {
        super(new BorderLayout());
        session = new Session(runs);
        this.leave = leave;
        setBackground(Color.BLACK);
        showMenu();
    }

    /** Replaces the current screen. */
    public void showScreen(JComponent screen) {
        training = screen instanceof TrainingScreen shown ? shown : null;
        removeAll();
        add(screen);
        revalidate();
        repaint();
        screen.requestFocusInWindow();
    }

    /** Goes to the start menu. */
    public void showMenu() {
        showScreen(new MenuPanel(() -> play(GameMode.LEVELS), () -> play(GameMode.SURVIVAL),
                () -> showScreen(new NewTrainingPanel(session, run -> showTraining(run, true), this::showMenu)),
                this::showRuns,
                leave));
    }

    private void showRuns() {
        showScreen(new RunListPanel(session, run -> showTraining(run, false),
                this::showPlayers, this::showMenu));
    }

    private void showPlayers(SavedPlayers players) {
        showScreen(new PlayersPanel(players, origin -> startFrom(origin, () -> showPlayers(players)), this::showRuns));
    }

    private void startFrom(Origin origin, Runnable back) {
        showScreen(new NewTrainingPanel(session, origin, run -> showTraining(run, true), back));
    }

    private void play(GameMode mode) {
        showScreen(new PlayPanel(this::showMenu, Rules.standard(), mode, session));
    }

    private void showTraining(TrainingRun run, boolean start) {
        showScreen(new TrainingScreen(run, session, start, this::showMenu,
                origin -> startFrom(origin, this::showMenu)));
    }

    /** Ends the program, but lets a training save first. That never takes long. */
    public void close() {
        if (training == null) {
            leave.run();
        } else {
            training.quit(leave);
        }
    }
}
