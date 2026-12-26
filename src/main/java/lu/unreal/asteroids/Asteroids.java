package lu.unreal.asteroids;

import java.awt.EventQueue;
import lu.unreal.asteroids.ui.GameWindow;

/** Starts the game. */
public final class Asteroids {
    private Asteroids() {
    }

    /**
     * Opens the window with the start menu.
     *
     * @param args optionally the size of the window, such as {@code 1024x768}
     */
    public static void main(String[] args) {
        if (args.length == 1 && args[0].matches("\\d{1,5}x\\d{1,5}")) {
            String[] parts = args[0].split("x");
            open(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        } else {
            if (args.length > 0) {
                System.err.println("Usage: asteroids [WIDTHxHEIGHT]. Using the default size.");
            }
            open(1280, 900);
        }
    }

    private static void open(int width, int height) {
        EventQueue.invokeLater(() -> new GameWindow(width, height).setVisible(true));
    }
}
