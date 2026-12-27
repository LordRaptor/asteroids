package lu.unreal.asteroids.world;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Takes the values of {@link Rules} out of JSON, checks them, and writes them down again in a uniform way. A key is the
 * path to a value, such as {@code ship.thrust}.
 */
final class RulesReader {
    private final Map<String, String> values = new LinkedHashMap<>();
    private final JsonObject uniform = new JsonObject();

    RulesReader(String json) {
        try (JsonReader reader = new JsonReader(new StringReader(json))) {
            reader.setStrictness(Strictness.STRICT);
            readObject(reader, "");
            reader.peek(); // fails if anything follows
        } catch (IOException | IllegalStateException e) {
            throw new IllegalArgumentException("The balance values are not a valid JSON object: " + e.getMessage(), e);
        }
    }

    private void readObject(JsonReader reader, String path) throws IOException {
        reader.beginObject();
        while (reader.hasNext()) {
            String key = path + reader.nextName();
            if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                readObject(reader, key + ".");
            } else if (reader.peek() != JsonToken.NUMBER) {
                throw problem(key, "must be a number");
            } else if (values.put(key, reader.nextString()) != null) {
                throw problem(key, "is there twice");
            }
        }
        reader.endObject();
    }

    static IllegalArgumentException problem(String key, String problem) {
        return new IllegalArgumentException("Balance value " + key + " " + problem);
    }

    /** Whether there is a value in the given group that was not read yet. */
    boolean hasAny(String group) {
        return values.keySet().stream().anyMatch(key -> key.startsWith(group + "."));
    }

    double decimal(String key, double min, double max) {
        String value = take(key);
        double number = Double.parseDouble(value);
        if (number < min || number > max) {
            throw problem(key, "must be from " + min + " to " + max + ": " + value);
        }
        number += 0.0; // turns -0.0 into 0.0
        write(key, number);
        return number;
    }

    int whole(String key, int min, int max) {
        String value = take(key);
        int number;
        try {
            number = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw problem(key, "must be a whole number from " + min + " to " + max + ": " + value);
        }
        if (number < min || number > max) {
            throw problem(key, "must be from " + min + " to " + max + ": " + value);
        }
        write(key, number);
        return number;
    }

    private String take(String key) {
        String value = values.remove(key);
        if (value == null) {
            throw problem(key, "is missing");
        }
        return value;
    }

    private void write(String key, Number value) {
        String[] path = key.split("\\.");
        JsonObject parent = uniform;
        for (int i = 0; i < path.length - 1; i++) {
            if (!parent.has(path[i])) {
                parent.add(path[i], new JsonObject());
            }
            parent = parent.getAsJsonObject(path[i]);
        }
        parent.addProperty(path[path.length - 1], value);
    }

    /** Makes sure that nothing is left over and returns all values that were read, as JSON. */
    String finish() {
        if (!values.isEmpty()) {
            throw problem(values.keySet().iterator().next(), "is unknown");
        }
        return new GsonBuilder().setPrettyPrinting().create().toJson(uniform);
    }
}
