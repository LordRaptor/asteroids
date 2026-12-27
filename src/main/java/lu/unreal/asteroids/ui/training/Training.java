package lu.unreal.asteroids.ui.training;

import java.nio.file.Path;
import java.util.List;
import lu.unreal.asteroids.training.GenerationRecord;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.TrainingLimit;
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

    /** The highest level at which games of the next generation start. Changes while the training runs. */
    int highestStartLevel();

    /** Whether a normal game uses other balance values than the run, which keeps its own. */
    boolean balanceChanged();

    /** Where the run is stored. */
    Path folder();

    /** Starts to count towards the limit, also if the training is running already. */
    void start(TrainingLimit limit);

    /** When the training will pause by itself. */
    TrainingService.Limits limits();

    /** How many games are played at the same time. */
    int threads();

    void setThreads(int threads);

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
            public int highestStartLevel() {
                return run.startLevels().highest();
            }

            @Override
            public Path folder() {
                return run.folder();
            }

            @Override
            public void start(TrainingLimit limit) {
                service.start(limit);
            }

            @Override
            public TrainingService.Limits limits() {
                return service.limits();
            }

            @Override
            public int threads() {
                return service.threads();
            }

            @Override
            public void setThreads(int threads) {
                service.setThreads(threads);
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
