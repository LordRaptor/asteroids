package lu.unreal.asteroids.player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a network senses, see {@link Senses}. A run keeps its set, because its networks would not understand another
 * one. The names are stored with the runs, so they must never change, nor may the inputs of a set.
 */
public enum InputSet {
    /** The nearest asteroid in every direction and in all, the ship itself and the nearest pickup. */
    BASIC(28, "the nearest asteroids, the ship itself and the nearest pickup"),
    /** The basic ones, and the asteroid that will hit the ship soonest if neither changes its course or speed. */
    DANGER(31, "as basic, and where the next collision comes from and how soon");

    private static final List<String> ALL_LABELS = allLabels();

    private final int count;
    private final String description;

    InputSet(int count, String description) {
        this.count = count;
        this.description = description;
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
        return ALL_LABELS.subList(0, count);
    }

    private static List<String> allLabels() {
        List<String> labels = new ArrayList<>();
        for (String sector : List.of("ahead", "ahead right", "right", "behind right", "behind", "behind left",
                "left", "ahead left")) {
            labels.add(sector + ": near");
            labels.add(sector + ": closing");
        }
        labels.addAll(List.of("asteroid: right", "asteroid: ahead", "asteroid: near", "asteroid: sideways",
                "asteroid: size", "speed ahead", "speed right", "shield", "weapon ready",
                "pickup: right", "pickup: ahead", "pickup: near",
                "danger: right", "danger: ahead", "danger: soon"));
        return List.copyOf(labels);
    }
}
