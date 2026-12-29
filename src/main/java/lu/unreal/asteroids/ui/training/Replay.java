package lu.unreal.asteroids.ui.training;

import lu.unreal.asteroids.training.PlayerRecord;

/**
 * A game to show.
 *
 * @param record the player
 * @param seed the seed of the game
 * @param testGame which of the test games it is, starting with 0, or -1 if it is a training game
 * @param fromHistory whether the user chose this player; otherwise it is the newest one
 */
public record Replay(PlayerRecord record, long seed, int testGame, boolean fromHistory) {
}
