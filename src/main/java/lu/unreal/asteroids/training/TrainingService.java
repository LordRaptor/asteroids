package lu.unreal.asteroids.training;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CancellationException;
import java.util.function.LongSupplier;

/**
 * Trains a run in the background, generation after generation or round after round. It takes over the run: nobody else
 * may train or close it. All methods are safe from any thread, and only {@link #close} waits.
 */
public final class TrainingService implements AutoCloseable {
    /** What the service is doing. */
    public enum State {
        PAUSED, RUNNING,
        /** The training will pause as soon as it can, which is after the running generation or within a round. */
        PAUSING,
        /** Training stopped because of an error. It can be started again. */
        FAILED,
        /** The run is closed too. */
        CLOSED
    }

    private static final System.Logger LOG = System.getLogger(TrainingService.class.getName());

    private final Run run;
    private final TrainingListener listener;
    /** The time in nanoseconds. */
    private final LongSupplier clock;
    private final Thread thread;
    private final Object monitor = new Object();
    // Guarded by the monitor.
    private State state = State.PAUSED;
    private TrainingLimit limit = TrainingLimit.NONE;
    /** The generation or round that is running or comes next, as counted for the limit. */
    private int next;
    /** The first one that counts for the limit. */
    private int first;
    private long startTime;
    private volatile boolean closing;

    /** Creates a service that is paused. */
    public TrainingService(Run run, TrainingListener listener) {
        this(run, listener, System::nanoTime);
    }

    TrainingService(Run run, TrainingListener listener, LongSupplier clock) {
        this.clock = clock;
        next = run.next();
        first = next;
        this.run = Objects.requireNonNull(run, "run");
        this.listener = Objects.requireNonNull(listener, "listener");
        thread = new Thread(this::work, "training");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        thread.start();
    }

    /** Starts or continues training without a limit. Does nothing after {@link #close}. */
    public void start() {
        start(TrainingLimit.NONE);
    }

    /**
     * Starts or continues training, and pauses when a limit is reached. If training is running already, the limit
     * replaces the one before and counts from now; the running generation or round counts as the first one. Does
     * nothing after {@link #close}.
     */
    public void start(TrainingLimit limit) {
        Objects.requireNonNull(limit, "limit");
        synchronized (monitor) {
            if (!closing) {
                this.limit = limit;
                first = next;
                startTime = clock.getAsLong();
                state = State.RUNNING;
                monitor.notifyAll();
            }
        }
    }

    /**
     * When the training will pause by itself. Both are empty if there is no such limit, or if it is not running or is
     * already pausing.
     *
     * @param last the number of the last generation or round before the pause
     * @param timeLeft how long new ones are started; never negative
     */
    public record Limits(OptionalInt last, Optional<Duration> timeLeft) {
        private static final Limits NONE = new Limits(OptionalInt.empty(), Optional.empty());
    }

    /** Says when the training will pause by itself. */
    public Limits limits() {
        synchronized (monitor) {
            if (closing || state != State.RUNNING) {
                return Limits.NONE;
            }
            OptionalInt last = OptionalInt.empty();
            if (limit.generations().isPresent()) {
                long number = (long) first + limit.generations().getAsInt() - 1;
                last = OptionalInt.of((int) Math.min(number, Integer.MAX_VALUE));
            }
            Duration elapsed = Duration.ofNanos(clock.getAsLong() - startTime);
            return new Limits(last, limit.time().map(time -> time.minus(elapsed))
                    .map(left -> left.isNegative() ? Duration.ZERO : left));
        }
    }

    /** Pauses after the running generation, or at once if the run can go on within a round. */
    public void pause() {
        synchronized (monitor) {
            if (!closing && state == State.RUNNING) {
                state = State.PAUSING;
            }
        }
    }

    public State state() {
        synchronized (monitor) {
            return state;
        }
    }

    /** How far the running generation or round is. */
    public Progress progress() {
        return run.progress();
    }

    /** How many games are played at the same time. */
    public int threads() {
        return run.threads();
    }

    /** Changes how many games are played at the same time, see {@link Run#setThreads}. */
    public void setThreads(int threads) {
        run.setThreads(threads);
    }

    /**
     * Gives up the running generation or round, closes the run and waits until that is done. If files are locked, that
     * can take some seconds. A listener may call this too, but then it does not wait.
     */
    @Override
    public void close() {
        synchronized (monitor) {
            closing = true;
            monitor.notifyAll();
        }
        if (Thread.currentThread() == thread) {
            return;
        }
        boolean interrupted = false;
        while (true) {
            try {
                thread.join();
                break;
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void work() {
        while (waitForStart()) {
            tellState(State.RUNNING, null);
            Throwable failure = null;
            try {
                while (trainsOn()) {
                    Optional<PlayerRecord> player = run.train(() -> closing, () -> state() == State.PAUSING);
                    pauseAtLimit();
                    tell(() -> listener.progressed(run.next(), player, run.lastSaveFailure()));
                }
            } catch (Throwable e) {
                if (closing && e instanceof CancellationException) {
                    break;
                }
                LOG.log(System.Logger.Level.ERROR, "Training failed", e);
                failure = e;
            }
            if (failure != null) {
                change(State.FAILED, failure);
            } else if (!closing) {
                tellState(State.PAUSED, null);
            }
        }
        Throwable failure = null;
        try {
            run.close();
        } catch (Throwable e) {
            LOG.log(System.Logger.Level.ERROR, "The end of the training could not be saved", e);
            failure = e;
        }
        change(State.CLOSED, failure);
    }

    /** Waits until there is something to do. Returns false if the service is being closed. */
    private boolean waitForStart() {
        synchronized (monitor) {
            while (!closing && state != State.RUNNING && state != State.PAUSING) {
                try {
                    monitor.wait();
                } catch (InterruptedException e) {
                    // Nobody has a reason to interrupt this thread. Closing works without it.
                }
            }
            return !closing;
        }
    }

    private void pauseAtLimit() {
        synchronized (monitor) {
            next = run.next();
            Duration elapsed = Duration.ofNanos(clock.getAsLong() - startTime);
            if (state == State.RUNNING && limit.reached(next - first, elapsed)) {
                state = State.PAUSING;
            }
        }
    }

    /** Decides after each generation or round whether another one follows, and otherwise pauses. */
    private boolean trainsOn() {
        synchronized (monitor) {
            if (closing) {
                return false;
            }
            if (state == State.PAUSING) {
                state = State.PAUSED;
            }
            return state == State.RUNNING;
        }
    }

    private void change(State newState, Throwable failure) {
        synchronized (monitor) {
            state = newState;
        }
        tellState(newState, failure);
    }

    private void tellState(State newState, Throwable failure) {
        tell(() -> listener.stateChanged(newState, failure));
    }

    private void tell(Runnable call) {
        try {
            call.run();
        } catch (RuntimeException | Error e) {
            LOG.log(System.Logger.Level.ERROR, "A training listener failed", e);
        }
    }
}
