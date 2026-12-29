package lu.unreal.asteroids.training;

import java.util.List;
import java.util.Optional;
import lu.unreal.asteroids.player.Player;

/** A player that a run has kept, to be watched and compared. */
public sealed interface PlayerRecord permits GenerationRecord, RoundRecord {
    /** The number of its generation, or after how many rounds it was kept. */
    int number();

    /** The average points in the {@linkplain TrainingSettings#testGames test games}. */
    double testScore();

    /**
     * How training games went on average: the fitness of a generation, or the points per
     * minute in rounds. NaN if not known.
     */
    double trainingAverage();

    /**
     * Creates the player, who then plays exactly as in the test games.
     *
     * @param settings those of the run
     * @throws IllegalArgumentException if this version of the game can't use it
     */
    Player newPlayer(TrainingSettings settings);

    /**
     * The record with the best player so far: the highest test score, the earliest one on a tie. Test games start at
     * level 1 in all runs, so it need not be the best player at later levels.
     */
    static <R extends PlayerRecord> Optional<R> champion(List<R> history) {
        R champion = null;
        for (R record : history) {
            if (champion == null || record.testScore() > champion.testScore()) {
                champion = record;
            }
        }
        return Optional.ofNullable(champion);
    }
}
