package lu.unreal.asteroids.ui.training;

import lu.unreal.asteroids.training.GenerationRecord;

/**
 * A game to show.
 *
 * @param record the generation whose best player plays
 * @param seed the seed of the game
 * @param fromHistory whether the user chose this player; otherwise it is the newest one in its own training game
 */
public record Replay(GenerationRecord record, long seed, boolean fromHistory) {
}
