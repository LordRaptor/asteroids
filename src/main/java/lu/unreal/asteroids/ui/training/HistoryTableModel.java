package lu.unreal.asteroids.ui.training;

import java.util.ArrayList;
import java.util.List;
import javax.swing.table.AbstractTableModel;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.omnius.genome.ConnectionGene;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.genome.NodeGene;
import lu.unreal.omnius.genome.NodeType;

/** One row for each generation, in the order of their numbers. */
@SuppressWarnings("serial") // never serialized
final class HistoryTableModel extends AbstractTableModel {
    static final int GENERATION = 0;
    static final int TEST_SCORE = 1;
    /** The average fitness, or the start level with the points from there if start levels rise. */
    static final int AVERAGE_FITNESS = 2;
    static final int NETWORK = 3;
    static final int WATCH = 4;
    private static final List<String> NAMES = List.of("Gen", "Test score", "Avg fitness", "Network", "");

    private final List<GenerationRecord> records = new ArrayList<>();
    /** The row of the best player so far, or -1. */
    private int champion = -1;
    private boolean risingLevels;
    private boolean hitRateCounts;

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

    /** Replaces all generations. They are in the order of their numbers. */
    void setHistory(List<GenerationRecord> history) {
        records.clear();
        records.addAll(history);
        champion = GenerationRecord.champion(history).map(best -> row(best.generation())).orElse(-1);
        fireTableDataChanged();
    }

    /** Adds the next generation. */
    void add(GenerationRecord record) {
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

    /** Returns the row of a generation, or a negative number if it is missing. */
    int row(int generation) {
        return Generations.position(records, generation);
    }

    GenerationRecord record(int row) {
        return records.get(row);
    }

    /** Whether this is the generation with the best player so far. */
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
        if (column == AVERAGE_FITNESS && risingLevels) {
            return "Start level";
        }
        return column == AVERAGE_FITNESS && hitRateCounts ? "Fitness \u00D7 hits" : NAMES.get(column);
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return switch (column) {
            case GENERATION -> Integer.class;
            case TEST_SCORE -> Double.class;
            case AVERAGE_FITNESS -> risingLevels ? Number.class : Double.class;
            default -> String.class;
        };
    }

    @Override
    public Object getValueAt(int row, int column) {
        GenerationRecord record = records.get(row);
        return switch (column) {
            case GENERATION -> record.generation();
            case TEST_SCORE -> record.testScore();
            case AVERAGE_FITNESS -> risingLevels
                    ? record.startLevel() + ": " + Look.number(record.startLevelScore()) : record.averageFitness();
            case NETWORK -> network(record.best());
            default -> "Watch";
        };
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
