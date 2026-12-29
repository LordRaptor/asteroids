package lu.unreal.asteroids.ppo;

import java.util.function.IntFunction;
import java.util.stream.IntStream;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.world.Controls;
import lu.unreal.asteroids.world.Turn;
import lu.unreal.asteroids.world.World;
import lu.unreal.omnius.neat.SeededRandom;
import lu.unreal.omnius.ppo.StepEnd;

/**
 * The games of a training, played side by side in several places. Where a game ends, the next one starts at once. What
 * the policy is rewarded for is decided in {@link Penalties}. Games are played by the threads of a parallel stream, and
 * the results are the same with any number of them.
 */
final class SideBySideGames {
    private static final long GAME_SEED = 0x990_5EEDL;

    private final PpoSetup setup;
    private final Place[] places;
    private final double[][] observations;
    private final double[][] lastObservations;
    private final double[] rewards;
    private final StepEnd[] ends;
    private int startRound;
    private Penalties penalties = Penalties.NONE;
    private Tally tally = new Tally();

    /**
     * The seed of a game.
     *
     * @param startRound the round in which all games started anew for the last time
     * @param place where it is played, from 0
     * @param number how many games were played there since then
     */
    static long seed(PpoSetup setup, int startRound, int place, int number) {
        return SeededRandom.derived(GAME_SEED, setup.seed(), startRound, place, number).nextLong();
    }

    /** @param count how many games are played side by side */
    SideBySideGames(PpoSetup setup, int count) {
        this.setup = setup;
        places = new Place[count];
        observations = new double[count][setup.inputs().count()];
        lastObservations = new double[count][setup.inputs().count()];
        rewards = new double[count];
        ends = new StepEnd[count];
    }

    /**
     * Starts new games everywhere. The first ones have different limits of time, spread evenly up to the usual one.
     * Otherwise many games would reach the limit at the same moment from then on, and a round would see only early or only
     * late moments of games.
     *
     * @param round the number of the round that comes next, which decides the seeds of the games
     */
    void startAll(int round) {
        startRound = round;
        beginRound(round);
        for (int i = 0; i < places.length; i++) {
            places[i] = new Place(i);
        }
    }

    /**
     * Must be called before the first decision of a round, unless all games start anew. Running games go on.
     *
     * @param round its number, from 0, which decides whether penalties count yet
     */
    void beginRound(int round) {
        penalties = setup.penalties().next(round);
    }

    /**
     * Plays one decision everywhere.
     *
     * @param decisions the controls for each place, asked by several threads
     * @param cutAll whether all games are cut off afterwards. {@link #startAll} must come next.
     */
    void play(IntFunction<Controls> decisions, boolean cutAll) {
        IntStream.range(0, places.length).parallel()
                .forEach(i -> places[i].play(decisions.apply(i), cutAll));
        for (Place place : places) {
            place.addTo(tally);
        }
    }

    /** What the player in each place sees now. The same arrays all the time. */
    double[][] observations() {
        return observations;
    }

    /** What the players saw whose games were cut off by the last decision. The other rows mean nothing. */
    double[][] lastObservations() {
        return lastObservations;
    }

    /** What the last decision was worth in each place, see {@link Penalties}. */
    double[] rewards() {
        return rewards;
    }

    /** Whether the games went on after the last decision. */
    StepEnd[] ends() {
        return ends;
    }

    /** Returns what happened since the last call. */
    GameTotals takeTotals() {
        GameTotals taken = tally.totals();
        tally = new Tally();
        return taken;
    }

    /** Adds up what happens. */
    private static final class Tally {
        long steps;
        long points;
        long shotsFired;
        long shotsHit;
        int shipsLost;
        int finished;
        long finishedPoints;
        long finishedSteps;

        GameTotals totals() {
            return new GameTotals(steps, points, shotsFired, shotsHit, finished, shipsLost, finishedPoints,
                    finishedSteps);
        }
    }

    /** Where one game after the other is played. */
    private final class Place {
        private final int index;
        private final Senses senses = new Senses(setup.inputs());
        private int number;
        private World world;
        private int maxSteps;
        /** Where the ship turned in the last decision of this game. */
        private Turn turn;
        // What the last decision did.
        private int steps;
        private int points;
        private long fired;
        private long hit;
        /** The game that the last decision finished, or {@code null}. */
        private World finished;

        Place(int index) {
            this.index = index;
            start((int) ((long) setup.maxSteps() * (index + 1) / places.length));
        }

        private void start(int limit) {
            maxSteps = limit;
            turn = Turn.NONE;
            world = setup.newWorld(seed(setup, startRound, index, number++));
            senses.read(world, observations[index]);
        }

        void play(Controls controls, boolean cut) {
            long before = world.steps();
            int scoreBefore = world.score();
            long firedBefore = world.shotsFired();
            long hitBefore = world.shotsHit();
            for (int i = 0; i < setup.stepsPerDecision() && !world.gameOver() && world.steps() < maxSteps; i++) {
                world.step(controls);
            }
            steps = (int) (world.steps() - before);
            points = world.score() - scoreBefore;
            fired = world.shotsFired() - firedBefore;
            hit = world.shotsHit() - hitBefore;
            boolean turnChanged = turn != Turn.NONE && controls.turn() != Turn.NONE && controls.turn() != turn;
            turn = controls.turn();
            rewards[index] = penalties.reward(points, world.gameOver(), turnChanged);
            finished = maxSteps == setup.maxSteps() && (world.gameOver() || world.steps() >= maxSteps) ? world : null;
            ends[index] = world.gameOver() ? StepEnd.ENDED
                    : cut || world.steps() >= maxSteps ? StepEnd.CUT_OFF : StepEnd.RUNNING;
            if (ends[index] == StepEnd.CUT_OFF) {
                senses.read(world, lastObservations[index]);
            }
            if (ends[index] == StepEnd.RUNNING) {
                senses.read(world, observations[index]);
            } else if (!cut) {
                start(setup.maxSteps());
            }
        }

        void addTo(Tally sum) {
            sum.steps += steps;
            sum.points += points;
            sum.shotsFired += fired;
            sum.shotsHit += hit;
            if (finished != null) {
                sum.finished++;
                sum.finishedPoints += finished.score();
                sum.finishedSteps += finished.steps();
                if (finished.gameOver()) {
                    sum.shipsLost++;
                }
            }
        }
    }
}
