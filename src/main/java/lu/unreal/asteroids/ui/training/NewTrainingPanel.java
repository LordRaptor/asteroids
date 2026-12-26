package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/** Asks for the settings of a new run and creates it. */
@SuppressWarnings("serial") // never serialized
public final class NewTrainingPanel extends Form {
    private final Path root;
    private final Consumer<TrainingRun> created;
    private final JPanel fields = new JPanel(new GridBagLayout());
    private final Field name = new Field("name", "Name", "Training " + LocalDate.now());
    private final Field seed = new Field("seed", "Seed",
            String.valueOf(ThreadLocalRandom.current().nextInt(1_000_000)));
    private final Field population = new Field("population", "Players per generation",
            String.valueOf(RunSettings.DEFAULT_POPULATION));
    private final Field games = new Field("games", "Games per player",
            String.valueOf(RunSettings.DEFAULT_GAMES_PER_PLAYER));
    private final JButton start = Look.button("Start training", this::create);

    /**
     * Creates the form.
     *
     * @param root the folder with all runs
     * @param created takes over the new run, on Swing's thread
     * @param back leaves the form
     */
    public NewTrainingPanel(Path root, Consumer<TrainingRun> created, Runnable back) {
        super("New training", back);
        this.root = root;
        this.created = created;
        fields.setOpaque(false);
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(fields, BorderLayout.NORTH);
        fill(Look.scrollable(top), List.of(start, backButton()));
        say("The same seed and numbers always give the same training. More players and games make each generation"
                + " better, but slower.", false);
    }

    /** A text field below its name and what is wrong with its content. */
    private final class Field {
        final JTextField input;
        final JLabel error = Look.label(" ", Font.PLAIN, 13, Look.ERROR);

        Field(String id, String label, String value) {
            input = new JTextField(value, 18);
            input.setName(id);
            input.setFont(Look.font(Font.PLAIN, 15));
            input.setBackground(Look.RAISED);
            input.setForeground(Look.TEXT);
            input.setCaretColor(Look.TEXT);
            input.setSelectionColor(Look.TEST_SCORE);
            input.setSelectedTextColor(Look.TEXT);
            input.setDisabledTextColor(Look.DISABLED);
            input.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Look.DISABLED),
                    BorderFactory.createEmptyBorder(6, 8, 6, 8)));
            input.setMinimumSize(new Dimension(120, input.getPreferredSize().height));
            input.addActionListener(_ -> create());
            error.setName(id + "Error");
            GridBagConstraints at = new GridBagConstraints();
            at.gridy = GridBagConstraints.RELATIVE;
            at.gridx = 0;
            at.anchor = GridBagConstraints.WEST;
            at.fill = GridBagConstraints.HORIZONTAL;
            at.weightx = 1;
            at.insets = new Insets(0, 0, 3, 0);
            JLabel title = Look.label(label, Font.PLAIN, 14, Look.MUTED);
            title.setLabelFor(input);
            JPanel above = new JPanel(new BorderLayout(12, 0));
            above.setOpaque(false);
            above.add(title, BorderLayout.WEST);
            above.add(error);
            fields.add(above, at);
            at.insets = new Insets(0, 0, 10, 0);
            fields.add(input, at);
        }

        String text() {
            return input.getText().strip();
        }

        long number() {
            try {
                return Long.parseLong(text());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Enter a whole number, such as 5", e);
            }
        }

        /** Shows what is wrong. Returns whether everything is right. */
        boolean check(Runnable test) {
            try {
                test.run();
                error.setText(" ");
                return true;
            } catch (IllegalArgumentException e) {
                error.setText(e.getMessage());
                return false;
            }
        }
    }

    private static RunSettings settings(String name, long seed, long population, long games) {
        return new RunSettings(name, seed, Math.clamp(population, Integer.MIN_VALUE, Integer.MAX_VALUE),
                Math.clamp(games, Integer.MIN_VALUE, Integer.MAX_VALUE), World.RULES_VERSION, Rules.standard(), Instant.now());
    }

    /** Checks every field on its own, so that all mistakes show at once. The limits are those of the settings. */
    boolean check() {
        int players = RunSettings.DEFAULT_POPULATION;
        int plays = RunSettings.DEFAULT_GAMES_PER_PLAYER;
        // No short circuit: every field shows its own error.
        return name.check(() -> settings(name.text(), 0, players, plays))
                & seed.check(seed::number)
                & population.check(() -> settings("run", 0, population.number(), plays))
                & games.check(() -> settings("run", 0, players, games.number()));
    }

    private void create() {
        if (!start.isEnabled() || !check()) {
            return;
        }
        RunSettings settings = settings(name.text(), seed.number(), population.number(), games.number());
        setBusy(true);
        say("Creating the training\u2026", false);
        RunOpener.open(this, () -> TrainingRun.create(root, settings, TrainingRun.defaultThreads()), created, e -> {
            setBusy(false);
            say(Problems.creating(e), true);
        });
    }

    private void setBusy(boolean busy) {
        start.setEnabled(!busy);
        for (Field field : List.of(name, seed, population, games)) {
            field.input.setEnabled(!busy);
        }
    }

    @Override
    public boolean requestFocusInWindow() {
        name.input.selectAll();
        return name.input.requestFocusInWindow();
    }
}
