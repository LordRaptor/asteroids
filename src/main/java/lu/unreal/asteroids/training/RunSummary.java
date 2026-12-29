package lu.unreal.asteroids.training;

import java.nio.file.Path;
import java.time.Instant;

/**
 * A saved run in a list.
 *
 * @param finished the number of finished generations or rounds after which training goes on
 * @param lastSaved when the run was saved for the last time, or when it was created if it never was
 */
public record RunSummary(Path folder, String name, Method method, int finished, Instant lastSaved) {
}
