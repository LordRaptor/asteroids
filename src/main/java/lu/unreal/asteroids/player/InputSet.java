package lu.unreal.asteroids.player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * What a network senses, see {@link Senses}. A run keeps its set, because its networks would not understand another
 * one. The names are stored with the runs, so they must never change, nor may the inputs of a set.
 */
public enum InputSet {
    /** The nearest asteroid in every direction and in all, the ship itself and the nearest pickup. */
    BASIC("the nearest asteroids, the ship itself and the nearest pickup", List.of()),
    /** The basic ones, and the asteroid that will hit the ship soonest if neither changes its course or speed. */
    DANGER("as basic, and where the next collision comes from and how soon",
            List.of("danger: right", "danger: ahead", "danger: soon")),
    /** The basic ones, and how much armour the asteroids have that these describe. */
    TOUGHNESS("as basic, and how much armour the nearest asteroids have left", asteroidLabels("toughness")),
    /** The basic ones, and how many hit points the asteroids have left that these describe, armoured or not. */
    HEALTH("as basic, and how many hit points the nearest asteroids have left", asteroidLabels("health"));

    private final String description;
    private final List<String> labels;
    private final int count;

    /** @param added what the inputs after the basic ones are called */
    InputSet(String description, List<String> added) {
        this.description = description;
        labels = Stream.concat(basicLabels().stream(), added.stream()).toList();
        count = labels.size();
    }

    /** The number of inputs. */
    public int count() {
        return count;
    }

    /** What the set is called on the command line and in the window. */
    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Tells people what a network senses. */
    public String description() {
        return description;
    }

    /** What the inputs are called, in their order. */
    public List<String> labels() {
        return labels;
    }

    private static List<String> basicLabels() {
        List<String> labels = new ArrayList<>();
        for (String sector : sectors()) {
            labels.add(sector + ": near");
            labels.add(sector + ": closing");
        }
        labels.addAll(List.of("asteroid: right", "asteroid: ahead", "asteroid: near", "asteroid: sideways",
                "asteroid: size", "speed ahead", "speed right", "shield", "weapon ready",
                "pickup: right", "pickup: ahead", "pickup: near"));
        return labels;
    }

    /** One more input about each asteroid that the basic ones describe: those of the sectors and the nearest one. */
    private static List<String> asteroidLabels(String input) {
        return Stream.concat(sectors().stream(), Stream.of("asteroid")).map(place -> place + ": " + input).toList();
    }

    /** The directions, clockwise. A method, because the sets are created before any constant of this class. */
    private static List<String> sectors() {
        return List.of("ahead", "ahead right", "right", "behind right", "behind", "behind left", "left", "ahead left");
    }
}
