package lu.unreal.asteroids.training;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * How carefully a run chooses the best players of a generation. All of them play only a few games, so the best score is
 * partly luck: a good player can be lost, and a lucky one can take its place.
 *
 * <p>With extra games, the players with the highest fitness play {@link #EXTRA_GAMES} more games, the same for all of
 * them. Then the fitness of all their games together counts, and the best player is one of them, see
 * {@link #useAllGames}.
 *
 * @param playersWithExtraGames how many players play the extra games: 0 for none, or from 2 to the whole population
 * @param sameGames whether every generation plays the training games and extra games of the first one, instead of new
 *        ones. Test games and the games that decide about {@link StartLevels} don't change.
 * @param survivorsPerSpecies how many of the best players of each species go on unchanged, from 0 to
 *        {@link #MOST_SURVIVORS}. Species that are small in this generation keep none, and none keeps more than its
 *        places in the next one. They take these places from children.
 */
public record Selection(int playersWithExtraGames, boolean sameGames, int survivorsPerSpecies) {
    /** How many extra games each of the best players plays. */
    public static final int EXTRA_GAMES = 10;

    /** With 150 players, a species has about 15 of them. More survivors would leave too few children. */
    public static final int MOST_SURVIVORS = 10;

    /** What new runs use unless the user chooses something else. */
    public static final Selection DEFAULT = new Selection(0, false, 1);

    /** @throws IllegalArgumentException if a value is not allowed; the message can be shown to the user */
    public Selection {
        if (playersWithExtraGames < 0 || playersWithExtraGames == 1) {
            throw new IllegalArgumentException("Must be 0, or from 2 to the number of players: "
                    + playersWithExtraGames);
        }
        if (survivorsPerSpecies < 0 || survivorsPerSpecies > MOST_SURVIVORS) {
            throw new IllegalArgumentException("Must be from 0 to " + MOST_SURVIVORS + ": " + survivorsPerSpecies);
        }
    }

    public boolean hasExtraGames() {
        return playersWithExtraGames > 0;
    }

    /** The generation whose seeds the training games of a generation use. */
    int seedGeneration(int generation) {
        return sameGames ? 0 : generation;
    }

    /** Returns the positions of the highest values, the highest first. The earlier one of equal values comes first. */
    static List<Integer> best(double[] fitness, int count) {
        return IntStream.range(0, fitness.length).boxed()
                .sorted(Comparator.comparingDouble((Integer i) -> fitness[i]).reversed()).limit(count).toList();
    }

    /**
     * Gives the best players the fitness of all their games. Most of them lose some, because their first games were
     * also lucky ones, while the others keep the luck of their few games. So the others are limited to just below the
     * best one, which then always is a player with extra games. They keep their order: each value goes down only as far
     * as needed to stay below the next higher one, and equal ones stay equal.
     *
     * <p>In simulations, this found the best player as often as handing out the first values again in the order of all
     * games, and players improved faster: the averages also tell by how much players differ, which decides how many
     * children each species has.
     *
     * @param fitness of all players in the games that everybody plays; changed
     * @param best the positions of the players with extra games, from {@link #best}
     * @param allGames the fitness of each of these players in all its games, in the same order
     */
    static void useAllGames(double[] fitness, List<Integer> best, double[] allGames) {
        double limit = Arrays.stream(allGames).max().orElseThrow();
        double previous = Double.NaN;
        for (int player : best(fitness, fitness.length)) {
            if (!best.contains(player)) {
                double value = fitness[player];
                if (value != previous) {
                    limit = Math.min(value, Math.nextDown(limit));
                }
                fitness[player] = limit;
                previous = value;
            }
        }
        for (int i = 0; i < allGames.length; i++) {
            fitness[best.get(i)] = allGames[i];
        }
    }
}
