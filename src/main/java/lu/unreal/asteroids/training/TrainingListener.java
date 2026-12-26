package lu.unreal.asteroids.training;

import java.io.IOException;
import java.util.Optional;

/**
 * Hears what a {@link TrainingService} does. All calls come from the training thread and hold it up, so a window must
 * pass them on with {@code invokeLater}. An exception is logged and does not stop the training.
 */
public interface TrainingListener {
    /**
     * A generation is finished.
     *
     * @param saveFailure why it could not be saved; the next save tries again
     */
    void generationFinished(GenerationRecord record, Optional<IOException> saveFailure);

    /**
     * The training started, paused, failed or was closed. {@link TrainingService.State#PAUSING} is not reported,
     * because the training thread is busy then: {@link TrainingService#pause} changes the state at once.
     *
     * @param failure why the training failed or, for {@link TrainingService.State#CLOSED}, why the last generations
     *        could not be saved; otherwise {@code null}
     */
    void stateChanged(TrainingService.State state, Throwable failure);
}
