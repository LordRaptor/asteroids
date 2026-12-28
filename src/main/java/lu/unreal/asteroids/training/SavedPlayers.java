package lu.unreal.asteroids.training;

import java.util.List;
import java.util.Optional;
import lu.unreal.asteroids.player.InputSet;

/**
 * The best players of a saved run, to start new runs from.
 *
 * @param run the name of the run
 * @param inputs what they sense
 * @param generations in the order of their numbers, at least one; if the history was damaged, some can be missing
 * @param warning says that players are missing, and why
 */
public record SavedPlayers(String run, InputSet inputs, List<GenerationRecord> generations,
                           Optional<String> warning) {
    /** @throws IllegalArgumentException if this version of the game can't use the players */
    public SavedPlayers {
        generations = List.copyOf(generations);
        for (GenerationRecord record : generations) {
            new Origin(run, record.generation(), inputs, record.best());
        }
    }

    public Origin origin(GenerationRecord record) {
        return new Origin(run, record.generation(), inputs, record.best());
    }

    /** The player of a generation, if there is one. */
    public Optional<Origin> origin(int generation) {
        return generations.stream().filter(record -> record.generation() == generation).findFirst().map(this::origin);
    }
}
