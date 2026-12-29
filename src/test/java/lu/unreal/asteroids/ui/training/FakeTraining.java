package lu.unreal.asteroids.ui.training;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CountDownLatch;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.training.Evolution;
import lu.unreal.asteroids.training.HitRateReward;
import lu.unreal.asteroids.training.Origin;
import lu.unreal.asteroids.training.PlayerRecord;
import lu.unreal.asteroids.training.PpoRunSettings;
import lu.unreal.asteroids.training.Progress;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.Selection;
import lu.unreal.asteroids.training.TrainingLimit;
import lu.unreal.asteroids.training.TrainingListener;
import lu.unreal.asteroids.training.TrainingService;
import lu.unreal.asteroids.training.TrainingService.State;
import lu.unreal.asteroids.training.TrainingSettings;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;

/** A training that only does what a test says. */
final class FakeTraining implements Training {
    final CountDownLatch canClose = new CountDownLatch(1);
    volatile Throwable closeFailure;
    volatile State state = State.PAUSED;
    volatile int finishedGames;
    String name = "fake";
    boolean rulesChanged;
    boolean balanceChanged;
    List<String> warnings = List.of();
    /** Only needed if the history has gaps. */
    int nextGeneration = -1;
    List<? extends PlayerRecord> history = List.of();
    /** The settings of a run with PPO, or {@code null} for evolution. */
    PpoRunSettings ppo;
    volatile int unsaved;
    /** Used instead of the finished games, unless it is {@code null}. */
    volatile Progress progress;
    TrainingLimit limit;
    TrainingService.Limits limits = new TrainingService.Limits(OptionalInt.empty(), Optional.empty());
    int threads = 2;
    /** The player that a new training should start from. */
    Origin chosen;
    boolean risingStartLevels;
    HitRateReward hitRateReward = HitRateReward.OFF;
    Selection selection = Selection.DEFAULT;
    volatile int highestStartLevel = 1;
    final Session session = new Session(Path.of("runs"));
    private TrainingListener listener;

    TrainingScreen screen(boolean start, Runnable toMenu) {
        return new TrainingScreen(listener -> {
            this.listener = listener;
            return this;
        }, session, start, toMenu, origin -> chosen = origin);
    }

    void finish(PlayerRecord record, IOException saveFailure) {
        listener.progressed(record.number() + 1, Optional.of(record), Optional.ofNullable(saveFailure));
    }

    /** Finishes a round, of which no player is kept. */
    void finishRound(int next) {
        listener.progressed(next, Optional.empty(), Optional.empty());
    }

    void change(State newState, Throwable failure) {
        state = newState;
        listener.stateChanged(newState, failure);
    }

    @Override
    public TrainingSettings settings() {
        return ppo != null ? ppo : new RunSettings(name, 42, 150, 5, 7, GameMode.LEVELS, risingStartLevels, World.RULES_VERSION,
                Worlds.RULES,
                new Evolution(InputSet.BASIC, Evolution.allConnections(InputSet.BASIC), 0.125, 0.25, 0.5, hitRateReward,
                        selection),
                Instant.EPOCH);
    }

    @Override
    public List<? extends PlayerRecord> history() {
        return history;
    }

    @Override
    public boolean rulesChanged() {
        return rulesChanged;
    }

    @Override
    public boolean balanceChanged() {
        return balanceChanged;
    }

    @Override
    public List<String> warnings() {
        return warnings;
    }

    @Override
    public int unsaved() {
        return unsaved;
    }

    @Override
    public int next() {
        return nextGeneration < 0 ? history.size() : nextGeneration;
    }

    @Override
    public int highestStartLevel() {
        return highestStartLevel;
    }

    @Override
    public Path folder() {
        return Path.of("runs", "fake");
    }

    @Override
    public void start(TrainingLimit newLimit) {
        limit = newLimit;
        state = State.RUNNING;
    }

    @Override
    public TrainingService.Limits limits() {
        return limits;
    }

    @Override
    public int threads() {
        return threads;
    }

    @Override
    public void setThreads(int newThreads) {
        threads = newThreads;
    }

    @Override
    public void pause() {
        state = State.PAUSING;
    }

    @Override
    public State state() {
        return state;
    }

    @Override
    public Progress progress() {
        return progress != null ? progress
                : new Progress(finishedGames / 750.0, finishedGames, 750, OptionalInt.empty());
    }

    @Override
    public void close() {
        try {
            canClose.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        change(State.CLOSED, closeFailure);
    }
}
