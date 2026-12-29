package lu.unreal.asteroids.ppo;

import java.util.List;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.omnius.ppo.Action;
import lu.unreal.omnius.ppo.LearningReport;
import lu.unreal.omnius.ppo.Policy;
import lu.unreal.omnius.ppo.Ppo;
import lu.unreal.omnius.ppo.PpoSettings;

/**
 * Trains a policy, round by round. The same setup and settings always give the same training, with any number of threads,
 * and also if it was stopped at a {@linkplain #atSavePoint save point} and goes on later. Not thread-safe, but uses the
 * threads of the pool that it is called in.
 */
final class PpoTraining {
    private final PpoSetup setup;
    private final Ppo ppo;
    private final SideBySideGames games;

    private PpoTraining(PpoSetup setup, Ppo ppo) {
        this.setup = setup;
        this.ppo = ppo;
        games = new SideBySideGames(setup, ppo.settings().worlds());
        games.startAll(ppo.round());
    }

    static PpoTraining create(PpoSetup setup, PpoSettings settings) {
        return new PpoTraining(setup, Ppo.create(settings, setup.seed()));
    }

    /** Goes on with a training that was saved at a save point. */
    static PpoTraining resume(PpoSetup setup, String saved) {
        PpoTraining training = new PpoTraining(setup, Ppo.fromJson(saved));
        if (!training.atSavePoint()) {
            throw new IllegalArgumentException("The training was not saved after a multiple of "
                    + setup.roundsBetweenSaves() + " rounds: " + training.round());
        }
        return training;
    }

    /** The usual settings, which the command can change. */
    static PpoSettings.Builder settings(int worlds) {
        return PpoSettings.builder(InputSet.BASIC.count(), Decisions.SPACE, worlds);
    }

    /** Plays a round and learns from it. */
    Round playRound() {
        boolean savePointNext = (ppo.round() + 1) % setup.roundsBetweenSaves() == 0;
        while (!ppo.readyToLearn()) {
            boolean cutAll = savePointNext && ppo.stepsUntilLearning() == 1;
            List<Action> actions = ppo.act(games.observations());
            games.play(i -> Decisions.controls(actions.get(i)), cutAll);
            ppo.reward(games.rewards(), games.ends(), games.lastObservations());
        }
        LearningReport report = ppo.learn(games.observations());
        if (savePointNext) {
            games.startAll(ppo.round());
        }
        return new Round(report, games.takeTally());
    }

    /**
     * What happened in a round.
     *
     * @param games all games of the round together
     */
    record Round(LearningReport report, SideBySideGames.Tally games) {
    }

    /** The number of finished rounds. */
    int round() {
        return ppo.round();
    }

    /** Whether all games have just started, so that nothing is lost by saving. */
    boolean atSavePoint() {
        return ppo.round() % setup.roundsBetweenSaves() == 0;
    }

    Policy policy() {
        return ppo.policy();
    }

    String toJson() {
        return ppo.toJson();
    }
}
