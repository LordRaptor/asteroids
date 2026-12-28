package lu.unreal.asteroids.ui;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import javax.swing.JFrame;

/** The window of the game. Closing it ends the program. */
@SuppressWarnings("serial") // never serialized
public final class GameWindow extends JFrame {
    /**
     * Creates the window with the start menu, but does not show it yet.
     *
     * @param width the width inside the window's frame; less if the desktop is too small
     * @param height the height inside the window's frame; less if the desktop is too small
     * @param runs the folder with the training runs; it does not have to exist
     */
    public GameWindow(int width, int height, Path runs) {
        super("Asteroids");
        // Nothing can be dropped here. Without this, Swing registers the first list or text field with Windows for drag
        // and drop, on its own thread, which can take seconds while the computer is busy.
        System.setProperty("suppressSwingDropSupport", "true");
        AppIcon.show(this);
        // Java ends by itself once no window is left: a game stops together with its window, and training threads
        // don't keep the program alive.
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        Screens screens = new Screens(runs, this::dispose);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                screens.close();
            }
        });
        screens.setPreferredSize(new Dimension(width, height));
        setContentPane(screens);
        setMinimumSize(new Dimension(320, 240));
        pack();
        Rectangle desktop = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(getWidth(), desktop.width), Math.min(getHeight(), desktop.height));
        setLocationRelativeTo(null);
    }
}
