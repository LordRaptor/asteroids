package lu.unreal.asteroids.ui.training;

import java.awt.Component;
import java.nio.file.Path;
import java.util.Optional;
import java.util.function.BiFunction;
import javax.swing.JFileChooser;
import lu.unreal.asteroids.training.TrainingRun;

/** What the user chose for all trainings and games, until the program ends. Only for Swing's thread. */
public final class Session {
    private final BiFunction<Component, Path, Optional<Path>> chooser;
    private Path runs;
    private boolean asteroidPoints = true;
    private int threads = TrainingRun.defaultThreads();

    /** @param runs the folder with the training runs; it does not have to exist */
    public Session(Path runs) {
        this(runs, Session::askForFolder);
    }

    /** @param chooser asks for another folder than the given one */
    Session(Path runs, BiFunction<Component, Path, Optional<Path>> chooser) {
        this.runs = runs;
        this.chooser = chooser;
    }

    /** The folder with the training runs. */
    Path runs() {
        return runs;
    }

    /** Lets the user choose another folder. Returns whether it has changed. */
    boolean chooseRuns(Component parent) {
        Path before = runs;
        chooser.apply(parent, runs).ifPresent(chosen -> runs = chosen);
        return !runs.equals(before);
    }

    /** How many training games are played at the same time. */
    int threads() {
        return threads;
    }

    void setThreads(int newThreads) {
        threads = newThreads;
    }

    /** Whether games and replays show the points for destroyed asteroids. */
    public boolean asteroidPoints() {
        return asteroidPoints;
    }

    public void setAsteroidPoints(boolean shown) {
        asteroidPoints = shown;
    }

    private static Optional<Path> askForFolder(Component parent, Path current) {
        JFileChooser dialog = new JFileChooser();
        dialog.setDialogTitle("Folder for trainings");
        dialog.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        dialog.setSelectedFile(current.toAbsolutePath().toFile());
        return dialog.showDialog(parent, "Use this folder") == JFileChooser.APPROVE_OPTION
                ? Optional.of(dialog.getSelectedFile().toPath()) : Optional.empty();
    }
}
