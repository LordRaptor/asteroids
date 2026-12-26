package lu.unreal.asteroids.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import javax.swing.JComponent;
import javax.swing.JFrame;
import lu.unreal.asteroids.world.Rules;

/** The window of the game. It shows one screen at a time. Closing it ends the program. */
@SuppressWarnings("serial") // never serialized
public final class GameWindow extends JFrame {
    /**
     * Creates the window with the start menu, but does not show it yet.
     *
     * @param width the width inside the window's frame; less if the desktop is too small
     * @param height the height inside the window's frame; less if the desktop is too small
     */
    public GameWindow(int width, int height) {
        super("Asteroids");
        // Java ends by itself once no window is left, because a game stops together with its window.
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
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
        getContentPane().removeAll();
        getContentPane().add(screen, BorderLayout.CENTER);
        revalidate();
        repaint();
        screen.requestFocusInWindow();
    }

    /** Goes to the start menu. */
    public void showMenu() {
        showScreen(new MenuPanel(() -> showScreen(new PlayPanel(this::showMenu, Rules.standard())), this::dispose));
    }
}
