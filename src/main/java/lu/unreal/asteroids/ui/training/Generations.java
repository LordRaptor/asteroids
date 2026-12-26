package lu.unreal.asteroids.ui.training;

import java.util.List;
import java.util.Optional;
import lu.unreal.asteroids.training.GenerationRecord;

/** Finds generations by their number in a list that is sorted by it. After damage to its file it can have gaps. */
final class Generations {
    private Generations() {
    }

    /** Returns the position of a generation or, if it is missing, -1 minus the position where it would be. */
    static int position(List<GenerationRecord> records, int generation) {
        int low = 0;
        int high = records.size() - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            int found = records.get(middle).generation();
            if (found == generation) {
                return middle;
            } else if (found < generation) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return -1 - low;
    }

    static Optional<GenerationRecord> find(List<GenerationRecord> records, int generation) {
        int position = position(records, generation);
        return position < 0 ? Optional.empty() : Optional.of(records.get(position));
    }
}
