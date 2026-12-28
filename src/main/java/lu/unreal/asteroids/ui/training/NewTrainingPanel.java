package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.training.Evolution;
import lu.unreal.asteroids.training.HitRateReward;
import lu.unreal.asteroids.training.Origin;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.Selection;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/** Asks for the settings of a new run and creates it. */
@SuppressWarnings("serial") // never serialized
public final class NewTrainingPanel extends Form {
    private final Session session;
    private final Consumer<TrainingRun> created;
    private final JPanel fields = new JPanel(new GridBagLayout());
    /** The player that the first networks are copies of, or nothing for random networks. */
    private Optional<Origin> origin = Optional.empty();
    private final JPanel originRow = new JPanel(new BorderLayout(12, 4));
    private final JLabel originError = Look.label(" ", Font.PLAIN, 13, Look.ERROR);
    private final JButton removeOrigin = Look.button("Remove", this::removeOrigin);
    /** The name in the form, unless the user changes it. */
    private String proposedName = "Training " + LocalDate.now();
    private final Field name = new Field(fields, "name", "Name", proposedName);
    private final Field seed = new Field(fields, "seed", "Seed",
            String.valueOf(ThreadLocalRandom.current().nextInt(1_000_000)));
    private final Field population = new Field(fields, "population", "Players per generation",
            String.valueOf(RunSettings.DEFAULT_POPULATION));
    private final Field games = new Field(fields, "games", "Games per player",
            String.valueOf(RunSettings.DEFAULT_GAMES_PER_PLAYER));
    private final Map<GameMode, JRadioButton> modeChoices = new EnumMap<>(GameMode.class);
    private GameMode mode = GameMode.LEVELS;
    private final JPanel advanced = new JPanel(new GridBagLayout());
    private final JButton showAdvanced = Look.button("Advanced", () -> showAdvanced(!advanced.isVisible()));
    private final Map<InputSet, JRadioButton> inputChoices = new EnumMap<>(InputSet.class);
    private InputSet inputs = Evolution.DEFAULT.inputs();
    /** What the user chose, or the usual inputs: not those that only came with the origin. */
    private InputSet ownInputs = inputs;
    private final Field startConnections;
    private final Field addNode;
    private final Field addConnection;
    private final Field weightNudge;
    private final Field hitRatePower;
    private final Field survivors;
    private final Field extraGamesFor;
    private final JCheckBox sameGames =
            Look.checkBox("sameGames", "Play the same training games in every generation, instead of new ones");
    private final Field gameMinutes;
    private final JCheckBox risingLevels =
            Look.checkBox("risingLevels", "Also start at later levels, once the earlier ones are mastered");
    private final JButton start = Look.button("Start training", this::create);
    private final JButton folder = Look.button("Other folder\u2026", this::chooseFolder);

    /**
     * Creates the form.
     *
     * @param session knows the folder with all runs
     * @param created takes over the new run, on Swing's thread
     * @param back leaves the form
     */
    public NewTrainingPanel(Session session, Consumer<TrainingRun> created, Runnable back) {
        this(session, Optional.empty(), created, back);
    }

    /**
     * Creates the form for a training that starts from a player, unless the user removes that.
     *
     * @param origin the player
     */
    public NewTrainingPanel(Session session, Origin origin, Consumer<TrainingRun> created, Runnable back) {
        this(session, Optional.of(origin), created, back);
    }

    private NewTrainingPanel(Session session, Optional<Origin> from, Consumer<TrainingRun> created, Runnable back) {
        super("New training", back);
        this.session = session;
        this.created = created;
        fields.setOpaque(false);
        advanced.setOpaque(false);
        addModeChoices();
        addInputChoices();
        startConnections = new Field(advanced, "startConnections", startConnectionsLabel(),
                String.valueOf(Evolution.DEFAULT.startingConnections()));
        addNode = new Field(advanced, "addNode", "Probability of a new node",
                String.valueOf(Evolution.DEFAULT.addNode()));
        addConnection = new Field(advanced, "addConnection", "Probability of a new connection",
                String.valueOf(Evolution.DEFAULT.addConnection()));
        weightNudge = new Field(advanced, "weightNudge", "How far a child's weights move (0 to 5)",
                String.valueOf(Evolution.DEFAULT.weightNudge()));
        hitRatePower = new Field(advanced, "hitRatePower",
                "Reward for aiming: power of the hit rate (0: off, 1: in proportion, 2: squared)",
                String.valueOf(Evolution.DEFAULT.hitRateReward().power()));
        survivors = new Field(advanced, "survivors",
                "Best of each species that go on unchanged (0 to " + Selection.MOST_SURVIVORS
                        + "; many leave few places for children)",
                String.valueOf(Evolution.DEFAULT.selection().survivorsPerSpecies()));
        extraGamesFor = new Field(advanced, "extraGamesFor",
                "Best players that play " + Selection.EXTRA_GAMES + " extra games, against luck (0: none)",
                String.valueOf(Evolution.DEFAULT.selection().playersWithExtraGames()));
        sameGames.setSelected(Evolution.DEFAULT.selection().sameGames());
        gameMinutes = new Field(advanced, "gameMinutes",
                "Longest game in minutes (1 to " + RunSettings.LONGEST_GAME_MINUTES + ")",
                String.valueOf(RunSettings.defaultGameMinutes(mode)));
        advanced.add(sameGames, below());
        advanced.add(risingLevels, below());
        risingLevels.addActionListener(_ -> {
            if (games.isWrong()) {
                checkGames(); // It may be right now.
            }
        });
        showAdvanced(false);
        JPanel toggle = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toggle.setOpaque(false);
        toggle.add(showAdvanced);
        toggle.setBorder(BorderFactory.createEmptyBorder(0, -8, 12, 0));
        JPanel all = new JPanel(new BorderLayout());
        all.setOpaque(false);
        JPanel basics = new JPanel(new BorderLayout());
        basics.setOpaque(false);
        basics.add(originRow, BorderLayout.NORTH);
        basics.add(fields);
        all.add(basics, BorderLayout.NORTH);
        all.add(toggle);
        all.add(advanced, BorderLayout.SOUTH);
        originRow.setOpaque(false);
        originRow.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
        originRow.setVisible(false);
        JPanel top = new JPanel(new BorderLayout()) {
            /** As narrow as the scroll pane, even if a message about a mistake is wider. */
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(0, super.getPreferredSize().height);
            }
        };
        top.setOpaque(false);
        top.add(all, BorderLayout.NORTH);
        from.ifPresent(this::startFrom);
        fill(Look.scrollable(top), List.of(start, folder, backButton()));
        useFolder();
    }

    private void startFrom(Origin player) {
        origin = Optional.of(player);
        String text = "Starts from generation " + Look.number(player.generation()) + " of \u201c" + player.run()
                + "\u201d: one exact copy, the others changed";
        JLabel title = Look.label(text, Font.PLAIN, 14, Look.CHAMPION);
        title.setName("origin");
        title.setToolTipText(text);
        originError.setName("originError");
        originRow.add(title);
        originRow.add(removeOrigin, BorderLayout.EAST);
        originRow.add(originError, BorderLayout.SOUTH);
        originRow.setVisible(true);
        // The first networks have the connections of the player.
        startConnections.setVisible(false);
        inputChoices.get(player.inputs()).setSelected(true);
        choose(player.inputs());
    }

    private void removeOrigin() {
        origin = Optional.empty();
        originRow.setVisible(false);
        startConnections.setVisible(true);
        inputChoices.get(ownInputs).setSelected(true);
        choose(ownInputs);
        requestFocusInWindow();
    }

    /** Shows whether the player can do without the inputs that the chosen ones lack. */
    private boolean checkOrigin() {
        try {
            origin.ifPresent(player -> player.withInputs(inputs));
            originError.setText(" ");
            return true;
        } catch (IllegalArgumentException e) {
            originError.setText(e.getMessage());
            originError.setToolTipText(e.getMessage());
            return false;
        }
    }

    private void addModeChoices() {
        fields.add(Look.label("Game", Font.PLAIN, 14, Look.MUTED), below());
        ButtonGroup group = new ButtonGroup();
        for (GameMode choice : GameMode.values()) {
            JRadioButton button = Look.radioButton("mode " + choice.label(), switch (choice) {
                case LEVELS -> "levels: destroy all asteroids to reach the next one";
                case SURVIVAL -> "survival: asteroids keep coming, and the time counts most";
            });
            button.setSelected(choice == mode);
            button.addActionListener(_ -> choose(choice));
            group.add(button);
            modeChoices.put(choice, button);
            GridBagConstraints at = below();
            at.insets = new Insets(0, 0, choice.ordinal() == GameMode.values().length - 1 ? 10 : 3, 0);
            fields.add(button, at);
        }
    }

    private void choose(GameMode chosen) {
        // Whoever typed another length still wants it.
        if (gameMinutes.text().equals(String.valueOf(RunSettings.defaultGameMinutes(mode)))) {
            gameMinutes.input.setText(String.valueOf(RunSettings.defaultGameMinutes(chosen)));
        }
        mode = chosen;
        if (mode != GameMode.LEVELS) {
            risingLevels.setSelected(false);
        }
        risingLevels.setEnabled(mode == GameMode.LEVELS);
        if (games.isWrong()) {
            checkGames(); // It may be right now.
        }
    }

    private void addInputChoices() {
        advanced.add(Look.label("What the networks sense", Font.PLAIN, 14, Look.MUTED), below());
        ButtonGroup group = new ButtonGroup();
        for (InputSet set : InputSet.values()) {
            JRadioButton choice = Look.radioButton("inputs " + set.label(), set.label() + ": " + set.description());
            choice.setSelected(set == inputs);
            choice.addActionListener(_ -> {
                ownInputs = set;
                choose(set);
            });
            group.add(choice);
            inputChoices.put(set, choice);
            GridBagConstraints at = below();
            at.insets = new Insets(0, 0, set.ordinal() == InputSet.values().length - 1 ? 10 : 3, 0);
            advanced.add(choice, at);
        }
    }

    private void choose(InputSet set) {
        // Whoever wanted all connections still does.
        boolean all = startConnections.text().equals(String.valueOf(Evolution.allConnections(inputs)));
        inputs = set;
        startConnections.title.setText(startConnectionsLabel());
        if (all) {
            startConnections.input.setText(String.valueOf(Evolution.allConnections(inputs)));
        }
        if (startConnections.isWrong()) {
            checkStartConnections(); // It may be right now.
        }
        checkOrigin();
    }

    private String startConnectionsLabel() {
        return "Connections of each first network (" + Evolution.allConnections(inputs) + ": all, fewer: random ones)";
    }

    private void showAdvanced(boolean visible) {
        advanced.setVisible(visible);
        showAdvanced.setSelected(visible);
        revalidate();
        repaint();
        if (visible) {
            scrollTo(advanced, () -> new Rectangle(advanced.getSize()));
        }
    }

    /** Scrolls once the form has its new layout, because only then the place is known. */
    private void scrollTo(JPanel panel, Supplier<Rectangle> place) {
        EventQueue.invokeLater(() -> {
            validate();
            panel.scrollRectToVisible(place.get());
        });
    }

    private static GridBagConstraints below() {
        GridBagConstraints at = new GridBagConstraints();
        at.gridy = GridBagConstraints.RELATIVE;
        at.gridx = 0;
        at.anchor = GridBagConstraints.WEST;
        at.fill = GridBagConstraints.HORIZONTAL;
        at.weightx = 1;
        at.insets = new Insets(0, 0, 3, 0);
        return at;
    }

    private void useFolder() {
        Path root = session.runs();
        say("The same seed and numbers always give the same training. More players and games make each generation"
                + " better, but slower.\nFolder: " + root, false);
        Background.run("reading the names of the runs", () -> RunNames.read(root), taken -> {
            if (root.equals(session.runs())) {
                proposeUniqueName(taken);
            }
        }, _ -> {
            // Creating the run reads them again, and then says what is wrong.
        });
    }

    private void chooseFolder() {
        if (session.chooseRuns(this)) {
            useFolder();
        }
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
        private final JPanel parent;
        private final JPanel above = new JPanel(new BorderLayout(12, 0));
        final JLabel title;
        final JTextField input;
        final JLabel error = Look.label(" ", Font.PLAIN, 13, Look.ERROR);

        Field(JPanel parent, String id, String label, String value) {
            this.parent = parent;
            input = Look.input(id, value, 18);
            input.setMinimumSize(new Dimension(120, input.getPreferredSize().height));
            input.addActionListener(_ -> create());
            error.setName(id + "Error");
            GridBagConstraints at = below();
            title = Look.label(label, Font.PLAIN, 14, Look.MUTED);
            title.setLabelFor(input);
            above.setOpaque(false);
            above.add(title, BorderLayout.WEST);
            above.add(error);
            above.setMinimumSize(new Dimension(0, above.getPreferredSize().height));
            parent.add(above, at);
            at.insets = new Insets(0, 0, 10, 0);
            parent.add(input, at);
        }

        void show() {
            scrollTo(parent, () -> above.getBounds().union(input.getBounds()));
        }

        void setVisible(boolean visible) {
            above.setVisible(visible);
            input.setVisible(visible);
        }

        boolean isWrong() {
            return !error.getText().isBlank();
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

        double decimal() {
            try {
                return Double.parseDouble(text().replace(',', '.'));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Enter a number, such as 0.05", e);
            }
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

    private static RunSettings settings(String name, long seed, int population, int games, int gameMinutes,
                                        GameMode mode, boolean risingLevels, Evolution evolution) {
        return settings(name, seed, population, games, gameMinutes, mode, risingLevels, evolution, Optional.empty());
    }

    private static RunSettings settings(String name, long seed, int population, int games, int gameMinutes,
                                        GameMode mode, boolean risingLevels, Evolution evolution,
                                        Optional<Origin> origin) {
        return new RunSettings(name, seed, population, games, gameMinutes, mode, risingLevels, World.RULES_VERSION,
                Rules.standard(), evolution, Instant.now(), origin);
    }

    /** Checks every field on its own, so that all mistakes show at once. The limits are those of the settings. */
    boolean check() {
        int players = RunSettings.DEFAULT_POPULATION;
        int plays = RunSettings.DEFAULT_GAMES_PER_PLAYER;
        int length = RunSettings.defaultGameMinutes(mode);
        Evolution usual = Evolution.DEFAULT;
        boolean populationIsRight = population.check(() -> population.checkCount(
                count -> settings("run", 0, count, plays, length, mode, false, usual)));
        boolean startIsRight = checkStartConnections();
        int connections = startIsRight ? startConnections.count() : Evolution.allConnections(inputs);
        boolean growthIsRight = startIsRight
                & addNode.check(() -> new Evolution(inputs, connections, addNode.decimal(), 1,
                        usual.weightNudge()))
                & addConnection.check(
                        () -> new Evolution(inputs, connections, usual.addNode(), addConnection.decimal(),
                                usual.weightNudge()))
                & weightNudge.check(() -> new Evolution(inputs, connections, usual.addNode(), 1,
                        weightNudge.decimal()))
                & hitRatePower.check(() -> HitRateReward.ofPower(hitRatePower.decimal()))
                & survivors.check(() -> survivors.checkCount(count -> new Selection(0, false, count)))
                & checkExtraGames(populationIsRight);
        boolean advancedIsRight = growthIsRight & gameMinutes.check(
                () -> gameMinutes.checkCount(count -> settings("run", 0, players, plays, count, mode, false, usual)));
        if (!advancedIsRight) {
            showAdvanced(true); // Otherwise nobody would see what is wrong.
        }
        // No short circuit: every field shows its own error.
        boolean right = advancedIsRight & name.check(() -> settings(name.text(), 0, players, plays, length,
                        mode, false, usual))
                & seed.check(seed::seed)
                & populationIsRight
                & checkGames();
        Stream.of(name, seed, population, games, startConnections, addNode, addConnection, weightNudge,
                        hitRatePower, survivors, extraGamesFor, gameMinutes)
                .filter(Field::isWrong).findFirst()
                .ifPresent(Field::show);
        if (!checkOrigin()) {
            scrollTo(originRow, () -> new Rectangle(originRow.getSize()));
            return false;
        }
        return right;
    }

    private boolean checkStartConnections() {
        Evolution usual = Evolution.DEFAULT;
        return startConnections.check(() -> startConnections.checkCount(
                count -> new Evolution(inputs, count, usual.addNode(), 1, usual.weightNudge())));
    }

    /** The number of players is only a limit if it is right itself. Otherwise its own field says what is wrong. */
    private boolean checkExtraGames(boolean populationIsRight) {
        Selection usual = Selection.DEFAULT;
        return extraGamesFor.check(() -> extraGamesFor.checkCount(count -> {
            Evolution evolution = Evolution.DEFAULT.with(new Selection(count, false, usual.survivorsPerSpecies()));
            if (populationIsRight) {
                settings("run", 0, population.count(), RunSettings.DEFAULT_GAMES_PER_PLAYER,
                        RunSettings.defaultGameMinutes(mode), mode, false, evolution);
            }
        }));
    }

    private boolean checkGames() {
        return games.check(() -> games.checkCount(count -> settings("run", 0, RunSettings.DEFAULT_POPULATION, count,
                RunSettings.defaultGameMinutes(mode), mode, risingLevels.isSelected(), Evolution.DEFAULT)));
    }

    private void create() {
        if (!start.isEnabled() || !check()) {
            return;
        }
        RunSettings settings = settings(name.text(), seed.seed(), population.count(), games.count(),
                gameMinutes.count(), mode, risingLevels.isSelected(),
                new Evolution(inputs, startConnections.count(), addNode.decimal(),
                        addConnection.decimal(), weightNudge.decimal(),
                        HitRateReward.ofPower(hitRatePower.decimal()),
                        new Selection(extraGamesFor.count(), sameGames.isSelected(), survivors.count())), origin);
        boolean proposed = settings.name().equals(proposedName);
        setBusy(true);
        say("Creating the training\u2026", false);
        Path root = session.runs();
        int threads = session.threads();
        RunOpener.open(this, () -> create(root, settings, proposed, threads), created, e -> {
            setBusy(false);
            if (e instanceof NameTakenException) {
                say("Choose another name, so that you can tell the trainings apart.", true);
                name.error.setText(e.getMessage());
                name.show();
                requestFocusInWindow();
            } else {
                say(Problems.creating(e), true);
            }
        });
    }

    /** @param proposed whether the user has left the name to the form, which then makes it unique */
    private static TrainingRun create(Path root, RunSettings settings, boolean proposed, int threads)
            throws IOException, NameTakenException {
        List<String> taken = RunNames.read(root);
        if (!proposed && RunNames.isTaken(settings.name(), taken)) {
            throw new NameTakenException();
        }
        RunSettings named = settings(RunNames.unique(settings.name(), taken), settings.seed(), settings.population(),
                settings.gamesPerPlayer(), settings.gameMinutes(), settings.mode(), settings.risingStartLevels(),
                settings.evolution(), settings.origin());
        return TrainingRun.create(root, named, threads);
    }

    private void setBusy(boolean busy) {
        start.setEnabled(!busy);
        folder.setEnabled(!busy);
        removeOrigin.setEnabled(!busy);
        for (Field field : List.of(name, seed, population, games, startConnections, addNode, addConnection,
                weightNudge, hitRatePower, survivors, extraGamesFor, gameMinutes)) {
            field.input.setEnabled(!busy);
        }
        sameGames.setEnabled(!busy);
        risingLevels.setEnabled(!busy && mode == GameMode.LEVELS);
        modeChoices.values().forEach(choice -> choice.setEnabled(!busy));
        inputChoices.values().forEach(choice -> choice.setEnabled(!busy));
    }

    @Override
    public boolean requestFocusInWindow() {
        name.input.selectAll();
        return name.input.requestFocusInWindow();
    }
}
