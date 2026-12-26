package lu.unreal.asteroids.ui.training;

import java.util.List;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.TrainingListener;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.training.TrainingService;

/** What the training screen needs from a run. Only {@link #close} waits, so everything else fits Swing's thread. */
interface Training {
    RunSettings settings();

    /** The generations so far, before the training starts. */
    List<GenerationRecord> history();

    /** Whether the rules of the game have changed since the run was started. */
    boolean rulesChanged();

    /** What was wrong with the files of the run, in sentences for the user. */
    List<String> warnings();

    /** The number of the next generation, before the training starts. The history can be shorter if a part of it is lost. */
    int nextGeneration();

    /** Whether a normal game uses other balance values than the run, which keeps its own. */
    boolean balanceChanged();

    void start();

    void pause();

    TrainingService.State state();

    int finishedGames();

    int gamesPerGeneration();

    /** Gives up the running generation, saves what is not saved yet and waits until the run is closed. */
    void close();

    /** Trains an open run in the background, at first paused. */
    static Training of(TrainingRun run, TrainingListener listener) {
        List<GenerationRecord> history = run.history();
        int next = run.nextGeneration();
        TrainingService service = new TrainingService(run, listener);
        return new Training() {
            @Override
            public RunSettings settings() {
                return run.settings();
            }

            @Override
            public List<GenerationRecord> history() {
                return history;
            }

            @Override
            public boolean rulesChanged() {
                return run.rulesChanged();
            }

            @Override
            public boolean balanceChanged() {
                return run.balanceChanged();
            }

            @Override
            public List<String> warnings() {
                return run.warnings();
            }

            @Override
            public int nextGeneration() {
                return next;
            }

            @Override
            public void start() {
                service.start();
            }

            @Override
            public void pause() {
                service.pause();
            }

            @Override
            public TrainingService.State state() {
                return service.state();
            }

            @Override
            public int finishedGames() {
                return service.finishedGames();
            }

            @Override
            public int gamesPerGeneration() {
                return service.gamesPerGeneration();
            }

            @Override
            public void close() {
                service.close();
            }
        };
    }
}
