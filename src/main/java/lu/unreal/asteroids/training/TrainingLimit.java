package lu.unreal.asteroids.training;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * When a {@link TrainingService} pauses by itself. Both limits count from the start of the training, and the one that
 * is reached first ends it. The last generation or round is always finished, so it can take a little longer than the
 * time.
 *
 * @param generations how many generations or rounds to train, at least 1
 * @param time how long to train
 */
public record TrainingLimit(OptionalInt generations, Optional<Duration> time) {
    /** Train until somebody pauses it. */
    public static final TrainingLimit NONE = new TrainingLimit(OptionalInt.empty(), Optional.empty());

    /** @throws IllegalArgumentException if a limit is not positive */
    public TrainingLimit {
        Objects.requireNonNull(generations, "generations");
        Objects.requireNonNull(time, "time");
        if (generations.isPresent() && generations.getAsInt() < 1) {
            throw new IllegalArgumentException("The generations must be at least 1: " + generations.getAsInt());
        }
        if (time.isPresent() && !time.get().isPositive()) {
            throw new IllegalArgumentException("The time must be above 0: " + time.get());
        }
    }

    public static TrainingLimit generations(int generations) {
        return new TrainingLimit(OptionalInt.of(generations), Optional.empty());
    }

    public static TrainingLimit time(Duration time) {
        return new TrainingLimit(OptionalInt.empty(), Optional.of(time));
    }

    boolean reached(int generationsDone, Duration elapsed) {
        return generations.isPresent() && generationsDone >= generations.getAsInt()
                || time.isPresent() && elapsed.compareTo(time.get()) >= 0;
    }
}
