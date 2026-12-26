package lu.unreal.asteroids;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class GoldenGamesTest {
    /**
     * If this fails, seeded games turn out differently than before. If that is on purpose, raise
     * {@code World.RULES_VERSION} and run {@code ./gradlew updateGoldenGames}.
     */
    @Test
    void seededGamesTurnOutAsRecorded() throws IOException {
        List<String> expected = recorded();
        List<String> actual = GoldenGames.playAll();
        for (int i = 0; i < Math.min(expected.size(), actual.size()); i++) {
            assertEquals(expected.get(i), actual.get(i), "the first game that differs");
        }
        assertEquals(expected.size(), actual.size(), "number of games");
    }

    private static List<String> recorded() {
        try {
            return GoldenGames.read("/golden/" + GoldenGames.FILE_NAME).lines().toList();
        } catch (IOException e) {
            throw new AssertionError("No recorded games for these rules. Run ./gradlew updateGoldenGames", e);
        }
    }
}
