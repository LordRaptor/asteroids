package lu.unreal.asteroids;

import java.awt.EventQueue;
import lu.unreal.asteroids.training.TrainCommand;
import lu.unreal.asteroids.ui.GameWindow;
import lu.unreal.asteroids.world.Rules;

/** Starts the game, or training without a window. */
public final class Asteroids {
    private Asteroids() {
    }

    /**
     * Opens the window with the start menu, or runs a {@link TrainCommand} if the first argument is an option.
     *
     * @param args optionally the size of the window, such as {@code 1024x768}, or the options of a command
     */
    public static void main(String[] args) {
        try {
            Rules.standard();
        } catch (ExceptionInInitializerError e) {
            // A wrong balance value must be noticed here, not when a game starts.
            System.err.println(e.getCause().getMessage());
            System.exit(1);
        }
        if (args.length > 0 && args[0].startsWith("--")) {
            // No class of the window may be loaded here, so that it works without a display.
            System.exit(TrainCommand.run(args, System.out, System.err));
        } else if (args.length == 1 && args[0].matches("\\d{1,5}x\\d{1,5}")) {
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
