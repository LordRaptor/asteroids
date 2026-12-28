package lu.unreal.asteroids.training;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Real runs of older versions of the game that can no longer be opened, each with three of its generations. */
public final class OldRuns {
    /** {@code limit-602} of version 1.18.0, with basic inputs. Generation 95 aims well. */
    public static final String FORMAT_7 = "format-7";
    /** {@code tough-607} of version 1.20.0, with toughness inputs. Generation 281 aims well. */
    public static final String FORMAT_8 = "format-8";
    /** {@code extra-607} of version 1.22.0, with basic inputs. Generation 161 aims well. */
    public static final String FORMAT_9 = "format-9";

    private OldRuns() {
    }

    /** Copies a run into a folder with runs. Returns its own folder there. */
    public static Path copy(String format, Path root) throws IOException {
        Path target = Files.createDirectories(root.resolve(format));
        for (String file : new String[] {"run.json", "history.jsonl"}) {
            Files.copy(folder(format).resolve(file), target.resolve(file));
        }
        return target;
    }

    /** A player of a run. */
    public static Origin player(String format, int generation) {
        try {
            return RunFolder.players(folder(format)).origin(generation).orElseThrow();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path folder(String format) {
        try {
            return Path.of(OldRuns.class.getResource("/old-runs/" + format).toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
