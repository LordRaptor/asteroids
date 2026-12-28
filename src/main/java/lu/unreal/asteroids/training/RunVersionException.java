package lu.unreal.asteroids.training;

import java.io.IOException;

/** Says that a run was made by a version of the game whose files this one can't read. The files are not damaged. */
public final class RunVersionException extends IOException {
    private static final long serialVersionUID = 1;

    private final boolean playersReadable;

    RunVersionException(String message, boolean playersReadable, Throwable cause) {
        super(message, cause);
        this.playersReadable = playersReadable;
    }

    /** Whether {@link RunFolder#players} understands this version, although the run can't be opened. */
    public boolean playersReadable() {
        return playersReadable;
    }
}
