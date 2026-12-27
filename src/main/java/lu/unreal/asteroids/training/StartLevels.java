package lu.unreal.asteroids.training;

/**
 * At which levels the training games of a generation start. In a run with rising start levels, they are spread from
 * level 1 up to the highest one, so that players also learn later levels and don't forget the first. The highest one
 * rises by one once the best players of {@link #GENERATIONS_TO_RISE} generations in a row have mastered it, see
 * {@link TrainingGame#mastered}. In all other runs it stays at 1.
 *
 * @param highest the highest start level, from 1
 * @param mastered how many of the last generations in a row have mastered it
 */
public record StartLevels(int highest, int mastered) {
    /** One generation can be lucky. */
    static final int GENERATIONS_TO_RISE = 2;

    /** Every run starts like this. */
    static final StartLevels FIRST = new StartLevels(1, 0);

    public StartLevels {
        if (highest < 1) {
            throw new IllegalArgumentException("highest must be at least 1: " + highest);
        }
        if (mastered < 0 || mastered >= GENERATIONS_TO_RISE) {
            throw new IllegalArgumentException("mastered must be from 0 to " + (GENERATIONS_TO_RISE - 1) + ": "
                    + mastered);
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

    /** What the next generation uses, depending on whether the best player of this one has mastered the highest level. */
    StartLevels after(boolean hasMastered) {
        if (!hasMastered) {
            return new StartLevels(highest, 0);
        }
        return mastered + 1 == GENERATIONS_TO_RISE ? new StartLevels(highest + 1, 0)
                : new StartLevels(highest, mastered + 1);
    }
}
