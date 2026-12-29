package lu.unreal.asteroids.ui.training;

import java.util.List;
import java.util.Optional;
import lu.unreal.asteroids.training.PlayerRecord;

/** Finds players by the number of their generation or round in a list that is sorted by it. It can have gaps. */
final class Players {
    private Players() {
    }

    /** Returns the position of a player or, if it is missing, -1 minus the position where it would be. */
    static int position(List<? extends PlayerRecord> records, int number) {
        int low = 0;
        int high = records.size() - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            int found = records.get(middle).number();
            if (found == number) {
                return middle;
            } else if (found < number) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return -1 - low;
    }

    static <R extends PlayerRecord> Optional<R> find(List<R> records, int number) {
        int position = position(records, number);
        return position < 0 ? Optional.empty() : Optional.of(records.get(position));
    }
}
