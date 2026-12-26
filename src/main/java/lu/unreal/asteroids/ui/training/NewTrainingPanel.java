package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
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
    /** The name in the form, unless the user changes it. */
    private String proposedName = "Training " + LocalDate.now();
    private final Field name = new Field("name", "Name", proposedName);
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
        Background.run("reading the names of the runs", () -> RunNames.read(root), this::proposeUniqueName, _ -> {
            // Creating the run reads them again, and then says what is wrong.
        });
    }

    private void proposeUniqueName(List<String> taken) {
        if (start.isEnabled() && name.text().equals(proposedName)) {
            proposedName = RunNames.unique(proposedName, taken);
            if (!name.text().equals(proposedName)) {
                name.input.setText(proposedName);
                name.input.selectAll();
            }
        }
    }

    /** Says that a name can't be used, because another run has it. */
    private static final class NameTakenException extends Exception {
        private static final long serialVersionUID = 1;

        NameTakenException() {
            super("There is already a training with this name");
        }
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

        private BigInteger number() {
            try {
                return new BigInteger(text());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Enter a whole number, such as 5", e);
            }
        }

        long seed() {
            try {
                return number().longValueExact();
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("Enter a number with at most 18 digits", e);
            }
        }

        int count() {
            return number().intValueExact();
        }

        /** Passes the number to a test with limits. */
        void checkCount(IntConsumer limits) {
            BigInteger typed = number();
            int nearest = typed.max(BigInteger.valueOf(Integer.MIN_VALUE)).min(BigInteger.valueOf(Integer.MAX_VALUE))
                    .intValue();
            try {
                limits.accept(nearest);
            } catch (IllegalArgumentException e) {
                // The message must contain what the user typed.
                throw new IllegalArgumentException(
                        e.getMessage().replace(String.valueOf(nearest), typed.toString()), e);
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

    private static RunSettings settings(String name, long seed, int population, int games) {
        return new RunSettings(name, seed, population, games, World.RULES_VERSION, Rules.standard(), Instant.now());
    }

    /** Checks every field on its own, so that all mistakes show at once. The limits are those of the settings. */
    boolean check() {
        int players = RunSettings.DEFAULT_POPULATION;
        int plays = RunSettings.DEFAULT_GAMES_PER_PLAYER;
        // No short circuit: every field shows its own error.
        return name.check(() -> settings(name.text(), 0, players, plays))
                & seed.check(seed::seed)
                & population.check(() -> population.checkCount(count -> settings("run", 0, count, plays)))
                & games.check(() -> games.checkCount(count -> settings("run", 0, players, count)));
    }

    private void create() {
        if (!start.isEnabled() || !check()) {
            return;
        }
        RunSettings settings = settings(name.text(), seed.seed(), population.count(), games.count());
        boolean proposed = settings.name().equals(proposedName);
        setBusy(true);
        say("Creating the training\u2026", false);
        RunOpener.open(this, () -> create(root, settings, proposed), created, e -> {
            setBusy(false);
            if (e instanceof NameTakenException) {
                say("Choose another name, so that you can tell the trainings apart.", true);
                name.error.setText(e.getMessage());
                requestFocusInWindow();
            } else {
                say(Problems.creating(e), true);
            }
        });
    }

    /** @param proposed whether the user has left the name to the form, which then makes it unique */
    private static TrainingRun create(Path root, RunSettings settings, boolean proposed)
            throws IOException, NameTakenException {
        List<String> taken = RunNames.read(root);
        if (!proposed && RunNames.isTaken(settings.name(), taken)) {
            throw new NameTakenException();
        }
        RunSettings named = settings(RunNames.unique(settings.name(), taken), settings.seed(), settings.population(),
                settings.gamesPerPlayer());
        return TrainingRun.create(root, named, TrainingRun.defaultThreads());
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
