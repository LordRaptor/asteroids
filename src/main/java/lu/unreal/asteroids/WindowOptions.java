package lu.unreal.asteroids;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import lu.unreal.asteroids.training.RunFolder;

/**
 * What the arguments say about the window.
 *
 * @param runs the folder with the training runs
 */
record WindowOptions(int width, int height, Path runs) {
    static final String USAGE = "Usage: asteroids [WIDTHxHEIGHT] [--runs-dir PATH]";

    /** Reads the arguments, or returns nothing if they are wrong. */
    static Optional<WindowOptions> parse(String[] args) {
        int width = 1280;
        int height = 900;
        Path runs = RunFolder.defaultRoot();
        for (int i = 0; i < args.length; i++) {
            if (args[i].matches("\\d{1,5}x\\d{1,5}")) {
                String[] parts = args[i].split("x");
                width = Integer.parseInt(parts[0]);
                height = Integer.parseInt(parts[1]);
            } else if (args[i].equals("--runs-dir") && i + 1 < args.length && !args[i + 1].startsWith("--")) {
                i++;
                try {
                    runs = Path.of(args[i]);
                } catch (InvalidPathException e) {
                    return Optional.empty();
                }
            } else {
                return Optional.empty();
            }
        }
        return Optional.of(new WindowOptions(width, height, runs));
    }
}
