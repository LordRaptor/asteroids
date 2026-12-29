package lu.unreal.asteroids.ui.training;

import java.util.ArrayList;
import java.util.List;
import javax.swing.table.AbstractTableModel;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.PpoRunSettings;
import lu.unreal.asteroids.training.RoundRecord;
import lu.unreal.asteroids.training.TrainingSettings;
import lu.unreal.omnius.genome.ConnectionGene;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.genome.NodeGene;
import lu.unreal.omnius.genome.NodeType;

/** One row for each player, in the order of the generations or rounds. */
@SuppressWarnings("serial") // never serialized
final class HistoryTableModel extends AbstractTableModel {
    static final int NUMBER = 0;
    static final int TEST_SCORE = 1;
    /**
     * The average fitness, the points per minute of training with PPO, or the start level with the points from there if
     * start levels rise.
     */
    static final int AVERAGE_FITNESS = 2;
    /** The size of the network or, with PPO, where it never changes, how long it has played. */
    static final int NETWORK = 3;
    static final int WATCH = 4;
    private static final List<String> NAMES = List.of("Gen", "Test score", "Avg fitness", "Network", "");

    private static final List<String> NAMES_FOR_PPO = List.of("Round", "Test score", "Points/min", "Has played", "");

    /** Those of a run with PPO, or {@code null} for evolution. */
    private final PpoRunSettings ppo;
    private final List<PlayerRecord> records = new ArrayList<>();
    /** The row of the best player so far, or -1. */
    private int champion = -1;
    private boolean risingLevels;
    private boolean hitRateCounts;

    /** @param settings those of the run, or {@code null} for players of any run that evolved */
    HistoryTableModel(TrainingSettings settings) {
        ppo = settings instanceof PpoRunSettings found ? found : null;
    }

    /**
     * Shows the start levels instead of the average fitness, which can't be compared between different
     * ones. Call it before there are any rows.
     */
    void showStartLevels() {
        risingLevels = true;
    }

    /** Says that the fitness is not points, because the hit rate counts. Call it before there are any rows. */
    void showThatHitRateCounts() {
        hitRateCounts = true;
    }

    /** Replaces all players. They are in the order of their numbers. */
    void setHistory(List<? extends PlayerRecord> history) {
        records.clear();
        records.addAll(history);
        champion = PlayerRecord.champion(history).map(best -> row(best.number())).orElse(-1);
        fireTableDataChanged();
    }

    /** Adds the next player. */
    void add(PlayerRecord record) {
        int row = records.size();
        int before = champion;
        records.add(record);
        if (before < 0 || record.testScore() > records.get(before).testScore()) {
            champion = row;
        }
        fireTableRowsInserted(row, row);
        if (champion != before && before >= 0) {
            fireTableRowsUpdated(before, before);
        }
    }

    /** Returns the row of a generation or round, or a negative number if it is missing. */
    int row(int number) {
        return Players.position(records, number);
    }

    PlayerRecord record(int row) {
        return records.get(row);
    }

    /** Whether this is the best player so far. */
    boolean isChampion(int row) {
        return row == champion;
    }

    @Override
    public int getRowCount() {
        return records.size();
    }

    @Override
    public int getColumnCount() {
        return NAMES.size();
    }

    @Override
    public String getColumnName(int column) {
        if (ppo != null) {
            return NAMES_FOR_PPO.get(column);
        }
        if (column == AVERAGE_FITNESS && risingLevels) {
            return "Start level";
        }
        return column == AVERAGE_FITNESS && hitRateCounts ? "Fitness \u00D7 hits" : NAMES.get(column);
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return switch (column) {
            case NUMBER -> Integer.class;
            case TEST_SCORE -> Double.class;
            case AVERAGE_FITNESS -> risingLevels ? Number.class : Double.class;
            default -> String.class;
        };
    }

    @Override
    public Object getValueAt(int row, int column) {
        PlayerRecord record = records.get(row);
        return switch (column) {
            case NUMBER -> record.number();
            case TEST_SCORE -> record.testScore();
            case AVERAGE_FITNESS -> risingLevels && record instanceof GenerationRecord generation
                    ? generation.startLevel() + ": " + Look.number(generation.startLevelScore())
                    : record.trainingAverage();
            case NETWORK -> switch (record) {
                case GenerationRecord generation -> network(generation.best());
                case RoundRecord round -> ppo == null ? "" : duration(ppo.minutesPlayed(round.round()));
            };
            default -> "Watch";
        };
    }

    /** Writes a time in the unit that fits it. */
    static String duration(double minutes) {
        return minutes < 120 ? Look.number(minutes) + " min" : minutes < 48 * 60 ? Look.number(minutes / 60) + " hours"
                : Look.number(minutes / 60 / 24) + " days";
    }

    /** Counts what evolution can change: the hidden nodes and the connections in use. */
    static String network(Genome genome) {
        int nodes = 0;
        for (NodeGene node : genome.nodes()) {
            nodes += node.type() == NodeType.HIDDEN ? 1 : 0;
        }
        int links = 0;
        for (ConnectionGene connection : genome.connections()) {
            links += connection.enabled() ? 1 : 0;
        }
        return nodes + (nodes == 1 ? " node, " : " nodes, ") + links + (links == 1 ? " link" : " links");
    }
}
