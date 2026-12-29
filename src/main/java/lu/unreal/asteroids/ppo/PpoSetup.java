package lu.unreal.asteroids.ppo;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Objects;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/**
 * What the games of a training are like. It never changes during a training. How the policy learns is in the
 * {@link lu.unreal.omnius.ppo.PpoSettings}.
 *
 * @param seed decides everything that is random
 * @param stepsPerDecision for how many steps of the game a decision counts
 * @param gameSeconds the longest time of a game
 * @param roundsBetweenSaves after how many rounds the training is saved. All games are cut off then, because they can't
 *        be saved, so it should take much longer than a game
 */
record PpoSetup(long seed, int stepsPerDecision, int gameSeconds, int roundsBetweenSaves, Rules rules) {
    private static final int FORMAT = 1;

    PpoSetup {
        Objects.requireNonNull(rules, "rules");
        if (stepsPerDecision < 1 || stepsPerDecision > 60) {
            throw new IllegalArgumentException("The steps per decision must be from 1 to 60: " + stepsPerDecision);
        }
        if (gameSeconds < 1 || gameSeconds > 3600) {
            throw new IllegalArgumentException("The seconds of a game must be from 1 to 3600: " + gameSeconds);
        }
        if (roundsBetweenSaves < 1) {
            throw new IllegalArgumentException("The rounds between saves must be at least 1: " + roundsBetweenSaves);
        }
    }

    /** The number of steps after which a game is cut off. */
    int maxSteps() {
        return (int) Math.round(gameSeconds / World.STEP_SECONDS);
    }

    String toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("format", FORMAT);
        json.addProperty("rulesVersion", World.RULES_VERSION);
        json.addProperty("seed", Long.toString(seed));
        json.addProperty("stepsPerDecision", stepsPerDecision);
        json.addProperty("gameSeconds", gameSeconds);
        json.addProperty("roundsBetweenSaves", roundsBetweenSaves);
        json.add("rules", JsonParser.parseString(rules.toJson()));
        return json.toString();
    }

    /** @throws IllegalArgumentException if this version of the game can't go on with it */
    static PpoSetup fromJson(String text) {
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        if (json.get("format").getAsInt() != FORMAT || json.get("rulesVersion").getAsInt() != World.RULES_VERSION) {
            throw new IllegalArgumentException("The training was made by another version of the game");
        }
        return new PpoSetup(Long.parseLong(json.get("seed").getAsString()), json.get("stepsPerDecision").getAsInt(),
                json.get("gameSeconds").getAsInt(), json.get("roundsBetweenSaves").getAsInt(),
                Rules.fromJson(json.get("rules").toString()));
    }
}
