package lu.unreal.asteroids.training;

import java.util.Locale;

/** How a run trains. The names are stored with the runs, so they must never change. */
public enum Method {
    /** Many networks play, and the best ones have children, see {@link TrainingRun}. */
    NEAT("generation", "evolution: many networks play, and the best have children that differ a little"),
    /** One network learns from every decision it makes, see {@link PpoRun}. */
    PPO("round", "one network plays, and learns from its own games what pays off");

    private final String unit;
    private final String description;

    Method(String unit, String description) {
        this.unit = unit;
        this.description = description;
    }

    /** What the method is called on the command line. */
    public String label() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Tells people how it works. */
    public String description() {
        return description;
    }

    /** What a step of the training is called: a generation or a round. */
    public String unit() {
        return unit;
    }

    /** The same for several, as in "3 rounds", or for one if there is only one. */
    public String units(int number) {
        return number == 1 ? unit : unit + "s";
    }
}
