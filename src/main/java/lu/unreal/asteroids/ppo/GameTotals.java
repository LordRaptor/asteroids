package lu.unreal.asteroids.ppo;

/**
 * What happened in all games of a round together. Points are those of the game, whatever the reward is. Only games with
 * the usual limit that were not cut off for saving count as finished. Their points are a little too low in the first
 * minutes after a save, because short games finish first; the points of all steps don't have this flaw.
 *
 * @param steps the steps of all games
 * @param points the points that these steps brought
 * @param finished the number of finished games
 * @param shipsLost how many of them ended because the ship was lost
 * @param finishedPoints the points of the finished games, also those from earlier rounds
 * @param finishedSteps how long the finished games were
 */
public record GameTotals(long steps, long points, long shotsFired, long shotsHit, int finished, int shipsLost,
                         long finishedPoints, long finishedSteps) {
}
