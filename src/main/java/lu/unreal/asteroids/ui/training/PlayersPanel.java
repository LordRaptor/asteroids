package lu.unreal.asteroids.ui.training;

import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import lu.unreal.asteroids.training.Origin;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.SavedPlayers;

/** Lists the best players of a run that need not be open, to start a new training from one of them. */
@SuppressWarnings("serial") // never serialized
public final class PlayersPanel extends Form {
    private final HistoryPanel history = new HistoryPanel(null);

    /**
     * Creates the list, with the best player selected.
     *
     * @param newTraining asks for the settings of a new training that starts from the chosen player
     * @param back leaves the list
     */
    public PlayersPanel(SavedPlayers players, Consumer<Origin> newTraining, Runnable back) {
        super("Players of \u201c" + players.run() + "\u201d", back);
        JButton start = Look.button("", () -> players.origin(history.selected()).ifPresent(newTraining));
        start.setName("startFrom");
        history.showOnlyPlayers();
        history.setHistory(players.generations());
        history.onSelect(generation -> name(start, generation));
        history.onWatch(record -> players.origin(record.number()).ifPresent(newTraining));
        int best = PlayerRecord.champion(players.generations()).orElseThrow().generation();
        history.select(best);
        name(start, best);
        fill(history, List.of(start, backButton()));
        say(players.warning().map(warning -> warning + "\n").orElse("") + "Choose the player that a new training starts from. The star marks the best one. This training stays as it"
                + " is.\nInputs: " + players.inputs().label() + ", " + players.inputs().description(),
                players.warning().isPresent());
    }

    private static void name(JButton start, int generation) {
        start.setText("Start new training from generation " + Look.number(generation));
    }

    @Override
    public boolean requestFocusInWindow() {
        return history.table().requestFocusInWindow();
    }
}
