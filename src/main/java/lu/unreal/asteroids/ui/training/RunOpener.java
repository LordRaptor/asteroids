package lu.unreal.asteroids.ui.training;

import java.io.IOException;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import lu.unreal.asteroids.training.TrainingRun;

/** Opens or creates runs away from Swing's thread. */
final class RunOpener {
    private RunOpener() {
    }

    /**
     * Opens a run for a screen.
     *
     * @param opened gets the run, unless the user has left the screen: then the run is closed again
     * @param failed gets the failure, unless the user has left the screen
     */
    static void open(Form screen, Callable<TrainingRun> work, Consumer<TrainingRun> opened,
                     Consumer<Throwable> failed) {
        Background.run("opening a run", work, run -> {
            if (screen.left()) {
                close(run);
            } else {
                opened.accept(run);
            }
        }, e -> {
            if (!screen.left()) {
                failed.accept(e);
            }
        });
    }

    private static void close(TrainingRun run) {
        Background.run("closing an unused run", () -> {
            try (run) {
                return null;
            } catch (IOException e) {
                throw new IllegalStateException("an unused run can't be closed", e);
            }
        }, _ -> { }, _ -> { });
    }
}
