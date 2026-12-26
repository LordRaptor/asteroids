package lu.unreal.asteroids.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StepClockTest {
    private static final long MILLISECOND = 1_000_000;

    private final StepClock clock = new StepClock();

    @Test
    void oneSecondGivesSixtySteps() {
        assertEquals(60, stepsIn100Calls(0), 1);
    }

    @Test
    void timeLostInAStallIsNotCaughtUp() {
        clock.dueSteps(0);
        assertEquals(5, clock.dueSteps(10_000 * MILLISECOND));
        assertEquals(60, stepsIn100Calls(10_000 * MILLISECOND), 1);
    }

    @Test
    void timeBeforeARestartDoesNotCount() {
        clock.dueSteps(0);
        clock.restart();
        assertEquals(0, clock.dueSteps(50 * MILLISECOND));
        assertEquals(1, clock.dueSteps(67 * MILLISECOND));
    }

    private int stepsIn100Calls(long start) {
        int steps = clock.dueSteps(start);
        for (int i = 1; i <= 100; i++) {
            steps += clock.dueSteps(start + i * 10 * MILLISECOND);
        }
        return steps;
    }
}
