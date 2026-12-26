package lu.unreal.asteroids.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.Timer;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.ui.training.NewTrainingPanel;
import lu.unreal.asteroids.ui.training.RunListPanel;
import lu.unreal.asteroids.ui.training.TrainingScreen;
import lu.unreal.asteroids.world.Rules;

/** The window of the game. It shows one screen at a time. Closing it ends the program. */
@SuppressWarnings("serial") // never serialized
public final class GameWindow extends JFrame {
    /** How long a closing window waits for the training. Unsaved generations are trained again next time. */
    private static final int LONGEST_CLOSING_MILLIS = 2000;

    private final Path runs;
    /** The training on the screen, or {@code null}. */
    private TrainingScreen training;

    /**
     * Creates the window with the start menu, but does not show it yet.
     *
     * @param width the width inside the window's frame; less if the desktop is too small
     * @param height the height inside the window's frame; less if the desktop is too small
     * @param runs the folder with the training runs; it does not have to exist
     */
    public GameWindow(int width, int height, Path runs) {
        super("Asteroids");
        this.runs = runs;
        // Java ends by itself once no window is left: a game stops together with its window, and training threads
        // don't keep the program alive.
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                closeWindow();
            }
        });
        getContentPane().setBackground(Color.BLACK);
        getContentPane().setPreferredSize(new Dimension(width, height));
        setMinimumSize(new Dimension(320, 240));
        showMenu();
        pack();
        Rectangle desktop = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(getWidth(), desktop.width), Math.min(getHeight(), desktop.height));
        setLocationRelativeTo(null);
    }

    /** Replaces the current screen. */
    public void showScreen(JComponent screen) {
        training = screen instanceof TrainingScreen shown ? shown : null;
        getContentPane().removeAll();
        getContentPane().add(screen, BorderLayout.CENTER);
        revalidate();
        repaint();
        screen.requestFocusInWindow();
    }

    /** Goes to the start menu. */
    public void showMenu() {
        showScreen(new MenuPanel(() -> showScreen(new PlayPanel(this::showMenu, Rules.standard())),
                () -> showScreen(new NewTrainingPanel(runs, run -> showTraining(run, true), this::showMenu)),
                () -> showScreen(new RunListPanel(runs, run -> showTraining(run, false), this::showMenu)),
                this::dispose));
    }

    private void showTraining(TrainingRun run, boolean start) {
        showScreen(new TrainingScreen(run, start, this::showMenu));
    }

    /** Closes the run first, but does not wait long for it. */
    private void closeWindow() {
        if (training == null) {
            dispose();
            return;
        }
        Timer timer = new Timer(LONGEST_CLOSING_MILLIS, _ -> dispose());
        timer.setRepeats(false);
        timer.start();
        training.close(() -> {
            timer.stop();
            dispose();
        });
    }
}
