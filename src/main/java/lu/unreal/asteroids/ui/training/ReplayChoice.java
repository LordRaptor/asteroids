package lu.unreal.asteroids.ui.training;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.Seeds;
import lu.unreal.asteroids.training.TrainingSettings;

/**
 * Decides which player is shown. At first it follows the training: whenever a replay ends, the newest player is next,
 * and those in between are skipped. Once the user chooses a player, that one stays until {@link #latest}. A
 * {@linkplain #tour tour} shows one player after the other.
 *
 * <p>The newest generation repeats its first training game. With PPO, no training game belongs to a single player, so
 * the newest one plays the test games in turn. Players chosen by the user all play the same test game, so that they can
 * be compared.
 */
public final class ReplayChoice {
    private final TrainingSettings settings;
    private final List<PlayerRecord> records;
    private Replay current;
    private boolean touring;

    /**
     * Creates a choice that follows the training.
     *
     * @param settings decide which games were played
     * @param history the players so far, in the order of their numbers
     */
    public ReplayChoice(TrainingSettings settings, List<? extends PlayerRecord> history) {
        this.settings = settings;
        records = new ArrayList<>(history);
        follow();
    }

    /** Adds the next player. It is not shown yet, unless it is the first one. */
    public void add(PlayerRecord record) {
        records.add(record);
        if (current == null) {
            follow();
        }
    }

    /** What to show, or nothing before the first player. */
    public Optional<Replay> current() {
        return Optional.ofNullable(current);
    }

    /** Moves on after a replay. Returns whether there is something to play. */
    public boolean replayEnded() {
        if (touring && hasNewer()) {
            show(records.get(position() + 1));
        } else if (touring) {
            latest();
        } else if (followingLatest()) {
            follow();
        }
        return current != null;
    }

    /** Whether the newest player is shown next. */
    public boolean followingLatest() {
        return current == null || !current.fromHistory();
    }

    public boolean hasOlder() {
        return current != null && position() > 0;
    }

    public boolean hasNewer() {
        return current != null && position() < records.size() - 1;
    }

    /** Chooses the player before the shown one, if there is one. */
    public void older() {
        if (hasOlder()) {
            watch(records.get(position() - 1));
        }
    }

    /** Chooses the player after the shown one, if there is one. */
    public void newer() {
        if (hasNewer()) {
            watch(records.get(position() + 1));
        }
    }

    /** Shows the newest player and follows the training again. */
    public void latest() {
        touring = false;
        if (!followingLatest()) {
            current = null;
        }
        if (current == null || current.record() != records.getLast()) {
            follow();
        }
    }

    /** Shows all players, each for one game, beginning with the first one. After the last, it follows the training. */
    public void tour() {
        if (!records.isEmpty()) {
            show(records.getFirst());
            touring = true;
        }
    }

    public boolean touring() {
        return touring;
    }

    /** Chooses a player. */
    public void watch(PlayerRecord record) {
        touring = false;
        show(record);
    }

    private void show(PlayerRecord record) {
        current = new Replay(record, Seeds.test(0), 0, true);
    }

    private int position() {
        return Players.position(records, current.record().number());
    }

    private void follow() {
        if (records.isEmpty()) {
            return;
        }
        PlayerRecord newest = records.getLast();
        boolean same = current != null && !current.fromHistory() && current.record() == newest;
        if (settings instanceof RunSettings neat) {
            if (!same) {
                current = new Replay(newest, neat.trainingSeed(newest.number(), 0), -1, false);
            }
        } else {
            int game = same ? (current.testGame() + 1) % settings.testGames() : 0;
            current = new Replay(newest, Seeds.test(game), game, false);
        }
    }
}
