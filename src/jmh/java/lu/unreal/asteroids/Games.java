package lu.unreal.asteroids;

import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.Activation;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.genome.Genome;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.neat.Settings;

/** Plays the same 20 games over and over, with the rules of training: one ship and a limited time. */
final class Games {
    private static final int SEEDS = 20;
    private static final long MAX_STEPS = 3 * 60 * 60;
    private static final long MAX_STEPS_WITHOUT_HIT = 20 * 60;

    private final Player player;
    private World world;
    private int seed;

    Games(Player player) {
        this.player = player;
        startNext();
    }

    /** A player with a network of a typical size. Every call gives the same network. */
    static BrainPlayer brainPlayer() {
        Neat neat = Neat.create(Settings.builder(InputSet.BASIC.count(), Senses.OUTPUTS, BrainKind.withoutMemory())
                .outputActivation(Activation.TANH).build(), 1);
        Genome genome = neat.newGenome();
        for (int i = 0; i < 50; i++) {
            genome = neat.mutate(genome);
        }
        return new BrainPlayer(genome, InputSet.BASIC);
    }

    private void startNext() {
        seed = seed % SEEDS + 1;
        world = new World(seed, 0, Worlds.RULES);
        player.reset();
    }

    /** Plays on, starting the next game whenever one ends. */
    World play(int steps) {
        for (int i = 0; i < steps; i++) {
            if (world.gameOver() || world.steps() >= MAX_STEPS
                    || world.steps() - world.lastHitStep() >= MAX_STEPS_WITHOUT_HIT) {
                startNext();
            }
            world.step(player.decide(world));
        }
        return world;
    }
}
