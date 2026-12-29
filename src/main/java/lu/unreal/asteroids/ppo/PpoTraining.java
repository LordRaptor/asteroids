package lu.unreal.asteroids.ppo;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import lu.unreal.omnius.ppo.Action;
import lu.unreal.omnius.ppo.LearningReport;
import lu.unreal.omnius.ppo.Policy;
import lu.unreal.omnius.ppo.Ppo;

/**
 * Trains a policy, round by round. The same setup and settings always give the same training, with any number of threads,
 * and also if it was closed at a {@linkplain #atSavePoint save point} and goes on later. Not thread-safe, but uses the
 * threads of the pool that it is called in.
 */
public final class PpoTraining {
    private final PpoSetup setup;
    private final Ppo ppo;
    private final SideBySideGames games;

    private PpoTraining(PpoSetup setup, Ppo ppo) {
        this.setup = setup;
        this.ppo = ppo;
        games = new SideBySideGames(setup, ppo.settings().worlds());
        games.startAll(ppo.round());
    }

    public static PpoTraining create(PpoSetup setup, PpoLearning learning) {
        return new PpoTraining(setup, Ppo.create(learning.settings(setup.inputs()), setup.seed()));
    }

    /**
     * Goes on with a training that was saved at a save point.
     *
     * @throws IllegalArgumentException if it was saved at another moment, or doesn't belong to the setup
     */
    public static PpoTraining resume(PpoSetup setup, String saved) {
        Ppo ppo = Ppo.fromJson(saved);
        if (ppo.settings().inputs() != setup.inputs().count() || !ppo.settings().actions().equals(Decisions.SPACE)) {
            throw new IllegalArgumentException("it belongs to another training");
        }
        PpoTraining training = new PpoTraining(setup, ppo);
        if (!training.atSavePoint() || ppo.stepsUntilLearning() != ppo.settings().stepsPerRound()) {
            throw new IllegalArgumentException("it was not saved after a multiple of " + setup.roundsBetweenSaves()
                    + " rounds: " + training.round());
        }
        return training;
    }

    /** Reads only how a saved training learns. */
    public static PpoLearning learning(String saved) {
        return PpoLearning.of(Ppo.fromJson(saved).settings());
    }

    public PpoLearning learning() {
        return PpoLearning.of(ppo.settings());
    }

    /**
     * Plays a round and learns from it.
     *
     * @param stop asked before every decision
     * @return what happened, or nothing if it was stopped: then the next call goes on with the same round, and the
     *         results are the same as without the stop
     */
    public Optional<Round> playRound(BooleanSupplier stop) {
        boolean savePointNext = (ppo.round() + 1) % setup.roundsBetweenSaves() == 0;
        while (!ppo.readyToLearn()) {
            if (stop.getAsBoolean()) {
                return Optional.empty();
            }
            boolean cutAll = savePointNext && ppo.stepsUntilLearning() == 1;
            List<Action> actions = ppo.act(games.observations());
            games.play(i -> Decisions.controls(actions.get(i)), cutAll);
            ppo.reward(games.rewards(), games.ends(), games.lastObservations());
        }
        LearningReport report = ppo.learn(games.observations());
        if (savePointNext) {
            games.startAll(ppo.round());
        } else {
            games.beginRound(ppo.round());
        }
        return Optional.of(new Round(report, games.takeTotals()));
    }

    /**
     * What happened in a round.
     *
     * @param games all games of the round together
     */
    public record Round(LearningReport report, GameTotals games) {
    }

    /** The number of finished rounds. */
    public int round() {
        return ppo.round();
    }

    /** Whether all games have just started, so that nothing is lost by saving. */
    public boolean atSavePoint() {
        return ppo.round() % setup.roundsBetweenSaves() == 0;
    }

    public Policy policy() {
        return ppo.policy();
    }

    public String toJson() {
        return ppo.toJson();
    }
}
