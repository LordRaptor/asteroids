package lu.unreal.asteroids.ui;

import lu.unreal.asteroids.world.World;

/** Tells how many steps of the game are due in real time. After a stall the game goes on where it was. */
public final class StepClock {
    private static final int MAX_STEPS = 5;
    private static final long NANOS_PER_SECOND = 1_000_000_000;
    private static final long STEPS_PER_SECOND = Math.round(1 / World.STEP_SECONDS);

    private boolean running;
    private long last;
    /** The time not yet turned into steps, in nanoseconds times {@link #STEPS_PER_SECOND}, which keeps it exact. */
    private long rest;

    /**
     * Returns how many steps have become due since the last call, at most 5. Any more are dropped. The first call
     * only starts the clock and returns 0.
     *
     * @param nowNanos the current {@link System#nanoTime()}
     */
    public int dueSteps(long nowNanos) {
        return dueSteps(nowNanos, 1);
    }

    /**
     * Like {@link #dueSteps(long)}, but the game runs faster than real time, and the limit grows with the speed.
     *
     * @param speed how many times faster
     */
    public int dueSteps(long nowNanos, int speed) {
        if (!running) {
            running = true;
            last = nowNanos;
            return 0;
        }
        rest += (nowNanos - last) * STEPS_PER_SECOND * speed;
        last = nowNanos;
        long due = rest / NANOS_PER_SECOND;
        if (due > MAX_STEPS * speed) {
            rest = 0;
            return MAX_STEPS * speed;
        }
        rest -= due * NANOS_PER_SECOND;
        return (int) due;
    }

    /** Starts anew with the next call of {@link #dueSteps}, so that the time until then does not count. */
    public void restart() {
        running = false;
        rest = 0;
    }
}
