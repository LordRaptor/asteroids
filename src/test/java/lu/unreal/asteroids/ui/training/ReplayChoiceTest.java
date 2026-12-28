package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.record;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import lu.unreal.asteroids.training.Seeds;
import lu.unreal.asteroids.training.Selection;
import org.junit.jupiter.api.Test;

class ReplayChoiceTest {
    private final FakeTraining training = new FakeTraining();
    private final ReplayChoice choice = new ReplayChoice(training.settings(), List.of());

    @Test
    void emptyRunHasNothingToShow() {
        assertTrue(choice.current().isEmpty());
        assertTrue(choice.followingLatest());
        assertFalse(choice.replayEnded());
        choice.older();
        choice.newer();
        choice.latest();
        assertTrue(choice.current().isEmpty());
        assertFalse(choice.hasOlder());
        assertFalse(choice.hasNewer());
        finish(0);
        assertEquals(0, shown());
        assertTrue(choice.followingLatest());
    }

    @Test
    void newestRepeatsTheGameThatAllGenerationsPlay() {
        training.selection = new Selection(0, true, 1);
        ReplayChoice same = new ReplayChoice(training.settings(), Records.history(20));
        assertEquals(Seeds.training(training.settings().seed(), 0, 0), same.current().orElseThrow().seed());
    }

    @Test
    void newestPlaysNextWithoutQueue() {
        finish(0);
        for (int i = 1; i <= 5; i++) {
            finish(i);
            assertEquals(0, shown());
        }
        assertTrue(choice.replayEnded());
        assertEquals(5, shown());
        Replay last = choice.current().orElseThrow();
        assertTrue(choice.replayEnded());
        assertEquals(last, choice.current().orElseThrow());
    }

    @Test
    void steppingBackStaysThere() {
        for (int i = 0; i <= 5; i++) {
            finish(i);
        }
        choice.latest();
        choice.older();
        assertFalse(choice.followingLatest());
        for (int i = 6; i <= 9; i++) {
            finish(i);
            choice.replayEnded();
            assertEquals(4, shown());
        }
        choice.newer();
        assertEquals(5, shown());
        choice.latest();
        assertEquals(9, shown());
        assertTrue(choice.followingLatest());
    }

    @Test
    void stepsStopAtBothEnds() {
        finish(0);
        finish(1);
        choice.latest();
        choice.newer();
        assertTrue(choice.followingLatest());
        choice.older();
        assertFalse(choice.hasOlder());
        choice.older();
        assertEquals(0, shown());
        choice.newer();
        assertEquals(1, shown());
        assertFalse(choice.hasNewer());
        assertFalse(choice.followingLatest());
    }

    @Test
    void liveUsesTrainingFieldAndHistoryUsesTestField() {
        finish(0);
        finish(1);
        choice.latest();
        assertEquals(new Replay(record(1), Seeds.training(training.settings().seed(), 1, 0), false), choice.current().orElseThrow());
        choice.older();
        assertEquals(new Replay(record(0), Seeds.test(0), true), choice.current().orElseThrow());
        choice.watch(record(1));
        assertEquals(new Replay(record(1), Seeds.test(0), true), choice.current().orElseThrow());
    }

    @Test
    void latestDoesNotRestartWhatIsAlreadyShown() {
        finish(0);
        Replay shown = choice.current().orElseThrow();
        choice.latest();
        assertSame(shown, choice.current().orElseThrow());
    }

    @Test
    void savedRunStartsWithItsNewest() {
        ReplayChoice saved = new ReplayChoice(training.settings(), Records.history(20));
        assertEquals(19, saved.current().orElseThrow().record().generation());
        assertFalse(saved.current().orElseThrow().fromHistory());
        assertTrue(saved.hasOlder());
    }

    private void finish(int generation) {
        choice.generationFinished(record(generation));
    }

    private int shown() {
        return choice.current().orElseThrow().record().generation();
    }

    @Test
    void stepsOverGaps() {
        ReplayChoice damaged = new ReplayChoice(training.settings(), List.of(record(3), record(4), record(9)));
        damaged.older();
        assertEquals(4, damaged.current().orElseThrow().record().generation());
        damaged.older();
        assertFalse(damaged.hasOlder());
        damaged.generationFinished(record(10));
        damaged.newer();
        damaged.newer();
        assertEquals(9, damaged.current().orElseThrow().record().generation());
        assertTrue(damaged.hasNewer());
    }
}
