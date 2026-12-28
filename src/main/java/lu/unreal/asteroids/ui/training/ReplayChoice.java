package lu.unreal.asteroids.ui.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.Seeds;

/**
 * Decides which player is shown. At first it follows the training: whenever a replay ends, the newest generation is
 * next, and those in between are skipped. Once the user chooses a player, that one stays until {@link #latest}.
 *
 * <p>The newest generation repeats its first training game. Players chosen by the user all play the same test game, so
 * that they can be compared.
 */
public final class ReplayChoice {
    private final RunSettings settings;
    private final List<GenerationRecord> records;
    private Replay current;

    /**
     * Creates a choice that follows the training.
     *
     * @param settings decide which games were played
     * @param history the generations so far, in their order
     */
    public ReplayChoice(RunSettings settings, List<GenerationRecord> history) {
        this.settings = settings;
        records = new ArrayList<>(history);
        follow();
    }

    /** Adds the next generation. It is not shown yet, unless it is the first one. */
    public void generationFinished(GenerationRecord record) {
        records.add(record);
        if (current == null) {
            follow();
        }
    }

    /** What to show, or nothing before the first generation. */
    public Optional<Replay> current() {
        return Optional.ofNullable(current);
    }

    /** Moves on after a replay. Returns whether there is something to play. */
    public boolean replayEnded() {
        if (followingLatest()) {
            follow();
        }
        return current != null;
    }

    /** Whether the newest generation is shown next. */
    public boolean followingLatest() {
        return current == null || !current.fromHistory();
    }

    public boolean hasOlder() {
        return current != null && position() > 0;
    }

    public boolean hasNewer() {
        return current != null && position() < records.size() - 1;
    }

    /** Chooses the generation before the shown one, if there is one. */
    public void older() {
        if (hasOlder()) {
            watch(records.get(position() - 1));
        }
    }

    /** Chooses the generation after the shown one, if there is one. */
    public void newer() {
        if (hasNewer()) {
            watch(records.get(position() + 1));
        }
    }

    /** Shows the newest generation and follows the training again. */
    public void latest() {
        follow();
    }

    /** Chooses a player. */
    public void watch(GenerationRecord record) {
        current = new Replay(record, Seeds.test(0), true);
    }

    private int position() {
        return Generations.position(records, current.record().generation());
    }

    private void follow() {
        if (!records.isEmpty()) {
            GenerationRecord newest = records.getLast();
            if (current == null || current.fromHistory() || current.record() != newest) {
                current = new Replay(newest, settings.trainingSeed(newest.generation(), 0), false);
            }
        }
    }
}
