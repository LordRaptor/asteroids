package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class StartLevelsTest {
    @Test
    void gamesAreSpreadFromTheFirstToTheHighestLevel() {
        assertEquals(List.of(1, 1, 1, 1, 1), spread(1, 5));
        assertEquals(List.of(1, 1, 2, 2, 2), spread(2, 5));
        assertEquals(List.of(1, 2, 2, 3, 3), spread(3, 5));
        assertEquals(List.of(1, 2, 3, 4, 5), spread(5, 5));
        assertEquals(List.of(1, 4, 6, 9, 11), spread(11, 5));
        assertEquals(List.of(1, 7), spread(7, 2));
        assertEquals(List.of(1), spread(1, 1));
        assertEquals(List.of(1, 1 << 30, Integer.MAX_VALUE), spread(Integer.MAX_VALUE, 3));
    }

    private static List<Integer> spread(int highest, int games) {
        StartLevels levels = new StartLevels(highest, 0);
        return IntStream.range(0, games).mapToObj(game -> levels.of(game, games)).toList();
    }

    @Test
    void risesAfterTwoGenerationsInARow() {
        StartLevels levels = StartLevels.FIRST;
        boolean[] mastered = {true, false, true, true, true, false, false, true, true, true, true};
        int[] highest = {1, 1, 1, 2, 2, 2, 2, 2, 3, 3, 4};
        for (int i = 0; i < mastered.length; i++) {
            levels = levels.after(mastered[i]);
            assertEquals(highest[i], levels.highest(), "after generation " + i);
        }
    }

    @Test
    void impossibleValuesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new StartLevels(0, 0));
        assertThrows(IllegalArgumentException.class, () -> new StartLevels(1, -1));
        assertThrows(IllegalArgumentException.class, () -> new StartLevels(1, 2));
    }
}
