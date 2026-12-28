package lu.unreal.asteroids;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.RandomPlayer;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.WorldHash;
import lu.unreal.asteroids.world.Worlds;

/** Plays the games whose exact course is recorded, and records them. */
final class GoldenGames {
    /** The recorded games for the current version of the rules. */
    static final String FILE_NAME = "games-v" + World.RULES_VERSION + ".txt";

    /**
     * The balance to play with. It stays the same when someone tunes the game. Pickups give no points in it, because
     * the games were recorded before they did.
     */
    private static final String RULES_FILE = "/golden/rules.json";
    /** The same with armoured asteroids. They have few hit points, so that players without aim break them too. */
    private static final String ARMOURED_RULES_FILE = "/golden/rules-armoured.json";
    /** The same as the last, but the ship slows down by itself. In the others it doesn't, as when they were recorded. */
    private static final String SLOWDOWN_RULES_FILE = "/golden/rules-slowdown.json";
    /** The same as the last, but with limits for the shots in flight, and more weapons to find. */
    private static final String SHOT_LIMIT_RULES_FILE = "/golden/rules-shot-limit.json";
    private static final int EXTRA_SHIPS = 3;
    private static final int SEEDS = 20;
    /** Games with the asteroids of a late level, because the others hardly get beyond level 1. */
    private static final int CROWDED_SEEDS = 5;
    private static final int ARMOURED_SEEDS = 10;
    private static final int SLOWDOWN_SEEDS = 10;
    private static final int SHOT_LIMIT_SEEDS = 10;
    private static final int SURVIVAL_SEEDS = 5;
    private static final int CROWDED_LEVEL = 9;
    private static final int PLENTY_OF_SHIPS = 1_000_000;
    private static final int MAX_STEPS = 7_200;
    private static final int STEPS_BETWEEN_HASHES = 60;

    private GoldenGames() {
    }

    /**
     * Writes the file for the current rules.
     *
     * @param arguments the folder to write to
     */
    public static void main(String[] arguments) throws IOException {
        Path file = Path.of(arguments[0], FILE_NAME);
        Files.createDirectories(file.getParent());
        Files.writeString(file, String.join("\n", playAll()) + "\n");
        System.out.println("Recorded " + file);
    }

    /** Plays all games and describes each in one line. */
    static List<String> playAll() throws IOException {
        Rules rules = Rules.fromJson(read(RULES_FILE));
        List<String> games = new ArrayList<>();
        for (int seed = 1; seed <= SEEDS; seed++) {
            games.add(play(seed, "spin", new SpinAndFirePlayer(), new World(seed, EXTRA_SHIPS, rules)));
            games.add(play(seed, "random", new RandomPlayer(seed), new World(seed, EXTRA_SHIPS, rules)));
        }
        for (int seed = 1; seed <= CROWDED_SEEDS; seed++) {
            games.add(play(seed, "random-crowded", new RandomPlayer(seed),
                    Worlds.crowded(seed, CROWDED_LEVEL, PLENTY_OF_SHIPS, rules)));
        }
        for (int seed = 1; seed <= CROWDED_SEEDS; seed++) {
            games.add(play(seed, "random-crowded-danger", new RandomPlayer(seed),
                    Worlds.crowded(seed, CROWDED_LEVEL, PLENTY_OF_SHIPS, rules), InputSet.DANGER));
        }
        Rules armoured = Rules.fromJson(read(ARMOURED_RULES_FILE));
        for (int seed = 1; seed <= ARMOURED_SEEDS; seed++) {
            games.add(play(seed, "spin-armoured", new SpinAndFirePlayer(),
                    new World(seed, PLENTY_OF_SHIPS, armoured)));
            games.add(play(seed, "random-armoured", new RandomPlayer(seed),
                    new World(seed, PLENTY_OF_SHIPS, armoured), InputSet.DANGER));
        }
        // Only the random player ever thrusts.
        Rules slowdown = Rules.fromJson(read(SLOWDOWN_RULES_FILE));
        for (int seed = 1; seed <= SLOWDOWN_SEEDS; seed++) {
            games.add(play(seed, "random-slowdown", new RandomPlayer(seed),
                    new World(seed, PLENTY_OF_SHIPS, slowdown), InputSet.DANGER));
        }
        Rules shotLimit = Rules.fromJson(read(SHOT_LIMIT_RULES_FILE));
        for (int seed = 1; seed <= SHOT_LIMIT_SEEDS; seed++) {
            games.add(play(seed, "spin-shot-limit", new SpinAndFirePlayer(),
                    new World(seed, PLENTY_OF_SHIPS, shotLimit)));
            games.add(play(seed, "random-shot-limit", new RandomPlayer(seed),
                    new World(seed, PLENTY_OF_SHIPS, shotLimit), InputSet.DANGER));
        }
        for (int seed = 1; seed <= SURVIVAL_SEEDS; seed++) {
            games.add(play(seed, "random-survival", new RandomPlayer(seed), World.survival(seed, armoured),
                    InputSet.DANGER));
            World shielded = World.survival(seed, armoured);
            Player spinner = new SpinAndFirePlayer();
            games.add(play(seed, "spin-survival-shielded", world -> {
                Worlds.raiseShield(world); // So that the game becomes crowded.
                return spinner.decide(world);
            }, shielded));
        }
        return games;
    }

    /** Reads a resource of the tests. */
    static String read(String name) throws IOException {
        try (InputStream file = GoldenGames.class.getResourceAsStream(name)) {
            if (file == null) {
                throw new IOException(name + " is missing");
            }
            return new String(file.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String play(long seed, String name, Player player, World world) {
        return play(seed, name, player, world, InputSet.BASIC);
    }

    private static String play(long seed, String name, Player player, World world, InputSet set) {
        Senses senses = new Senses(set);
        double[] inputs = new double[set.count()];
        long hash = 0;
        int shieldHits = 0;
        while (!world.gameOver() && world.steps() < MAX_STEPS) {
            boolean heldShield = world.ship().holdsShield();
            world.step(player.decide(world));
            if (heldShield && !world.ship().holdsShield()) {
                shieldHits++;
            }
            if (world.steps() % STEPS_BETWEEN_HASHES == 0 || world.gameOver()) {
                hash = WorldHash.mix(hash, WorldHash.of(world));
                senses.read(world, inputs);
                for (double input : inputs) {
                    hash = WorldHash.mix(hash, input);
                }
            }
        }
        return "seed=%d player=%s steps=%d score=%d level=%d shieldHits=%d hash=%016x"
                .formatted(seed, name, world.steps(), world.score(), world.level(), shieldHits, hash);
    }
}
