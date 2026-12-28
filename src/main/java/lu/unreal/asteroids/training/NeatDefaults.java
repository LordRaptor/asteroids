package lu.unreal.asteroids.training;

import java.util.List;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.omnius.genome.Activation;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.neat.InitialConnections;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.neat.Settings;
import lu.unreal.omnius.species.SpeciationSettings;
import lu.unreal.omnius.training.Trainer;
import lu.unreal.omnius.training.TrainerSettings;

/**
 * How new runs evolve. A saved run keeps the settings it was started with, except if its first generation was never
 * saved or the state of its trainer was lost. So a value that changes here must move to {@link Evolution}, which is
 * stored with the run.
 */
final class NeatDefaults {
    private NeatDefaults() {
    }

    static Trainer newTrainer(RunSettings run) {
        int connections = run.evolution().startingConnections();
        boolean all = run.evolution().startsWithAll();
        Settings settings = Settings.builder(run.evolution().inputs().count(), Senses.OUTPUTS,
                        BrainKind.withoutMemory())
                .outputActivation(Activation.TANH)
                .hiddenActivations(List.of(Activation.TANH, Activation.RELU))
                .initialConnections(all ? InitialConnections.ALL : InitialConnections.NONE)
                .randomInitialConnections(all ? 0 : connections)
                .addNodeProbability(run.evolution().addNode())
                .addConnectionProbability(run.evolution().addConnection())
                .removeConnectionProbability(0.02)
                .weightNudge(run.evolution().weightNudge())
                // With the larger default of Omnius, most children play much worse than their parents. See
                // docs/benchmarks/training.md.
                .replaceWeightProbability(0.02)
                .compatibilityThreshold(1.5)
                .build();
        TrainerSettings training = TrainerSettings.builder()
                .populationSize(run.population())
                .speciation(SpeciationSettings.towards(10))
                .elitesPerSpecies(run.evolution().selection().survivorsPerSpecies())
                // Every generation usually plays other games, so a high score can be luck that is hard to repeat.
                // Rising start levels don't stop more species, see docs/benchmarks/rising-start-levels.md.
                .speciesStagnationLimit(30)
                .populationStagnationLimit(0)
                .parallel(false)
                .build();
        Neat neat = Neat.create(settings, run.seed());
        return run.origin()
                .map(origin -> Descendants.trainer(neat, training, origin.withInputs(run.evolution().inputs())))
                .orElseGet(() -> Trainer.create(neat, training));
    }
}
