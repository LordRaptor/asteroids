package lu.unreal.asteroids.training;

import java.nio.file.Path;
import java.time.Instant;

/**
 * A saved run in a list.
 *
 * @param generations the number of finished generations after which training goes on
 * @param lastSaved when the last generation was saved, or when the run was created if there is none
 */
public record RunSummary(Path folder, String name, int generations, Instant lastSaved) {
}
