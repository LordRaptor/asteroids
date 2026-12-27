package lu.unreal.asteroids.player;

import java.util.ArrayList;
import java.util.List;

/**
 * What a network senses, see {@link Senses}. A run keeps its set, because its networks would not understand another
 * one. The names are stored with the runs, so they must never change, nor may the inputs of a set.
 */
public enum InputSet {
    /** The nearest asteroid in every direction and in all, the ship itself and the nearest pickup. */
    BASIC(28),
    /** The basic ones, and the asteroid that will hit the ship soonest if neither changes its course. */
    DANGER(31);

    private static final List<String> ALL_LABELS = allLabels();

    private final int count;

    InputSet(int count) {
        this.count = count;
    }

    /** The number of inputs. */
    public int count() {
        return count;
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
