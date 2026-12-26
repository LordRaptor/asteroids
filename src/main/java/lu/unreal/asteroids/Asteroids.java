package lu.unreal.asteroids;

import java.awt.EventQueue;
import java.util.Arrays;
import lu.unreal.asteroids.training.TrainCommand;
import lu.unreal.asteroids.ui.GameWindow;
import lu.unreal.asteroids.world.Rules;

/** Starts the game, or training without a window. */
public final class Asteroids {
    private Asteroids() {
    }

    /**
     * Opens the window with the start menu, or runs a {@link TrainCommand}.
     *
     * @param args the options of a command, or optionally the size of the window, such as {@code 1024x768}, and the
     *        folder with the training runs after {@code --runs-dir}
     */
    public static void main(String[] args) {
        try {
            Rules.standard();
        } catch (ExceptionInInitializerError e) {
            // A wrong balance value must be noticed here, not when a game starts.
            System.err.println(e.getCause().getMessage());
            System.exit(1);
        }
        WindowOptions options = WindowOptions.parse(args).orElse(null);
        if (options != null) {
            EventQueue.invokeLater(() -> new GameWindow(options.width(), options.height(), options.runs())
                    .setVisible(true));
            return;
        }
        if (Arrays.stream(args).noneMatch(arg -> arg.equals("--train") || arg.equals("--evaluate"))) {
            System.err.println("To open the window: " + WindowOptions.USAGE.substring("Usage: ".length()));
        }
        // No class of the window may be loaded here, so that it works without a display.
        System.exit(TrainCommand.run(args, System.out, System.err));
    }
}
