package lu.unreal.asteroids;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Optional;
import lu.unreal.asteroids.training.RunFolder;
import org.junit.jupiter.api.Test;

class WindowOptionsTest {
    @Test
    void readsSizeAndFolder() {
        Path standard = RunFolder.defaultRoot();
        assertEquals(new WindowOptions(1280, 900, standard), parse().orElseThrow());
        assertEquals(new WindowOptions(1024, 768, standard), parse("1024x768").orElseThrow());
        assertEquals(new WindowOptions(1280, 900, Path.of("my runs")), parse("--runs-dir", "my runs").orElseThrow());
        assertEquals(new WindowOptions(800, 600, Path.of("runs")),
                parse("--runs-dir", "runs", "800x600").orElseThrow());
    }

    @Test
    void leavesEverythingElseToTheCommandLine() {
        assertTrue(parse("--train", "a", "--runs-dir", "runs").isEmpty());
        assertTrue(parse("--runs-dir").isEmpty());
        assertTrue(parse("--runs-dir", "--train").isEmpty());
        assertTrue(parse("large").isEmpty());
    }

    private static Optional<WindowOptions> parse(String... args) {
        return WindowOptions.parse(args);
    }
}
