package lu.unreal.asteroids.training;

import java.io.IOException;
import java.nio.file.Path;

/** Says that a run is already open, in this program or in another one. */
public final class RunLockedException extends IOException {
    private static final long serialVersionUID = 1;

    RunLockedException(Path folder) {
        super("The run is already open in another window or program: " + folder);
    }
}
