package lu.unreal.asteroids.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JPanel;

/** The start menu. */
@SuppressWarnings("serial") // never serialized
final class MenuPanel extends JPanel {
    private final TextMenu menu;

    MenuPanel(Runnable play, Runnable playSurvival, Runnable newTraining, Runnable continueTraining,
              Runnable quit) {
        super(new BorderLayout());
        menu = new TextMenu("ASTEROIDS", Color.WHITE, "Fly: arrow keys or WASD     Fire: Space     Pause: Escape")
                .with("Play", play)
                .with("Play survival", playSurvival)
                .with("New training", newTraining)
                .with("Continue training", continueTraining)
                .with("Quit", quit);
        add(menu);
    }

    @Override
    public boolean requestFocusInWindow() {
        return menu.requestFocusInWindow();
    }

    @Override
    protected void paintComponent(Graphics g) {
        WorldPainter.paintBackground((Graphics2D) g, getWidth(), getHeight()).dispose();
    }
}
