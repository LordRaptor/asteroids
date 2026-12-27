package lu.unreal.asteroids.training;

/**
 * At which levels the training games of a generation start. In a run with rising start levels, they are spread from
 * level 1 up to the highest one, so that players also learn later levels and don't forget the first. The highest one
 * rises by one when the best player of a generation masters enough of {@link #GAMES} other games that start there, see
 * {@link TrainingGame#mastered}. In all other runs it stays at 1.
 *
 * <p>The training games can't decide this: the best of many players was also the luckiest in them.
 *
 * @param highest the highest start level, from 1
 */
public record StartLevels(int highest) {
    /** How many games from the highest level the best player of each generation plays. */
    static final int GAMES = 10;

    /** The share of these games that it has to master at least. */
    static final double SHARE_TO_RISE = 0.5;

    /** Every run starts like this. */
    static final StartLevels FIRST = new StartLevels(1);

    public StartLevels {
        if (highest < 1) {
            throw new IllegalArgumentException("highest must be at least 1: " + highest);
        }
    }

    /**
     * The level at which a training game starts. The first game starts at level 1 and the last one at the highest.
     *
     * @param game from 0 to games - 1
     * @param games how many games each player plays; at least 2 unless the highest level is 1
     */
    int of(int game, int games) {
        if (highest == 1) {
            return 1;
        }
        // Evenly spread and rounded, with halves upwards.
        return (int) (1 + (2L * game * (highest - 1) + games - 1) / (2L * (games - 1)));
    }

    /**
     * What the next generation uses.
     *
     * @param mastered how many of the {@link #GAMES} games the best player of this generation has mastered
     */
    StartLevels after(int mastered) {
        return mastered >= SHARE_TO_RISE * GAMES ? new StartLevels(highest + 1) : this;
    }
}
