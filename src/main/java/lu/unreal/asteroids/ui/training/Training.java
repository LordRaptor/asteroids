package lu.unreal.asteroids.ui.training;

import java.nio.file.Path;
import java.util.List;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.Progress;
import lu.unreal.asteroids.training.Run;
import lu.unreal.asteroids.training.TrainingLimit;
import lu.unreal.asteroids.training.TrainingListener;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.training.TrainingService;
import lu.unreal.asteroids.training.TrainingSettings;

/** What the training screen needs from a run. Only {@link #close} waits, so everything else fits Swing's thread. */
interface Training {
    TrainingSettings settings();

    /** The players so far, before the training starts. */
    List<? extends PlayerRecord> history();

    /** Whether the rules of the game have changed since the run was started. */
    boolean rulesChanged();

    /** What was wrong with the files of the run, in sentences for the user. */
    List<String> warnings();

    /**
     * The number of the next generation or round, before the training starts. The history can be shorter if a part of
     * it is lost.
     */
    int next();

    /** How many finished rounds are lost if the run is closed now, see {@link Run#unsaved}. */
    int unsaved();

    /**
     * The highest level at which games of the next generation start, or 1 if they always start there. Changes while the
     * training runs.
     */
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

    /** How far the running generation or round is. */
    Progress progress();

    /** Gives up the running generation or round, saves what is not saved yet and waits until the run is closed. */
    void close();

    /** Trains an open run in the background, at first paused. */
    static Training of(Run run, TrainingListener listener) {
        List<? extends PlayerRecord> history = run.history();
        int next = run.next();
        TrainingService service = new TrainingService(run, listener);
        return new Training() {
            @Override
            public TrainingSettings settings() {
                return run.settings();
            }

            @Override
            public List<? extends PlayerRecord> history() {
                return history;
            }

            @Override
            public boolean rulesChanged() {
                return run.settings().rulesChanged();
            }

            @Override
            public boolean balanceChanged() {
                return run.settings().balanceChanged();
            }

            @Override
            public List<String> warnings() {
                return run.warnings();
            }

            @Override
            public int next() {
                return next;
            }

            @Override
            public int unsaved() {
                return run.unsaved();
            }

            @Override
            public int highestStartLevel() {
                return run instanceof TrainingRun neat ? neat.startLevels().highest() : 1;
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
            public Progress progress() {
                return service.progress();
            }

            @Override
            public void close() {
                service.close();
            }
        };
    }
}
