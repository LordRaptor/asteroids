package lu.unreal.asteroids.training;

import java.io.IOException;
import java.util.Optional;

/**
 * Hears what a {@link TrainingService} does. All calls come from the training thread and hold it up, so a window must
 * pass them on with {@code invokeLater}. An exception is logged and does not stop the training.
 */
public interface TrainingListener {
    /**
     * A generation or round is finished, or the test games of a player are, or the training stopped for a pause.
     *
     * @param next the number of the generation or round that comes next
     * @param player the player that was kept: always one for a generation, but not for every round. With PPO it can be
     *        one from earlier rounds whose test games were missing. Players come in the order of their numbers
     * @param saveFailure why the last save failed; the next one tries again
     */
    void progressed(int next, Optional<PlayerRecord> player, Optional<IOException> saveFailure);

    /**
     * The training started, paused, failed or was closed. {@link TrainingService.State#PAUSING} is not reported,
     * because the training thread is busy then: {@link TrainingService#pause} changes the state at once.
     *
     * @param failure why the training failed or, for {@link TrainingService.State#CLOSED}, why the last generations or
     *        rounds could not be saved; otherwise {@code null}
     */
    void stateChanged(TrainingService.State state, Throwable failure);
}
