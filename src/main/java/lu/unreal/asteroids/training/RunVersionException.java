package lu.unreal.asteroids.training;

import java.io.IOException;

/** Says that a run was made by a version of the game whose files this one can't read. The files are not damaged. */
public final class RunVersionException extends IOException {
    private static final long serialVersionUID = 1;

    RunVersionException(String message, Throwable cause) {
        super(message, cause);
    }
}
