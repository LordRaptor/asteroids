package lu.unreal.asteroids;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.RandomPlayer;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.player.SpinAndFirePlayer;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.WorldHash;
import lu.unreal.asteroids.world.Worlds;

/** Plays the games whose exact course is recorded, and records them. */
final class GoldenGames {
    /** The recorded games for the current rules. */
    static final String FILE_NAME = "games-v" + World.RULES_VERSION + ".txt";

    private static final int SEEDS = 20;
    /** Games with the asteroids of a late level, because the others hardly get beyond level 1. */
    private static final int CROWDED_SEEDS = 5;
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
    static List<String> playAll() {
        List<String> games = new ArrayList<>();
        for (int seed = 1; seed <= SEEDS; seed++) {
            games.add(play(seed, "spin", new SpinAndFirePlayer(), new World(seed, World.NORMAL_EXTRA_SHIPS)));
            games.add(play(seed, "random", new RandomPlayer(seed), new World(seed, World.NORMAL_EXTRA_SHIPS)));
        }
        for (int seed = 1; seed <= CROWDED_SEEDS; seed++) {
            games.add(play(seed, "random-crowded", new RandomPlayer(seed),
                    Worlds.crowded(seed, CROWDED_LEVEL, PLENTY_OF_SHIPS)));
        }
        return games;
    }

    private static String play(long seed, String name, Player player, World world) {
        Senses senses = new Senses();
        double[] inputs = new double[Senses.INPUTS];
        long hash = 0;
        while (!world.gameOver() && world.steps() < MAX_STEPS) {
            world.step(player.decide(world));
            if (world.steps() % STEPS_BETWEEN_HASHES == 0 || world.gameOver()) {
                hash = WorldHash.mix(hash, WorldHash.of(world));
                senses.read(world, inputs);
                for (double input : inputs) {
                    hash = WorldHash.mix(hash, input);
                }
            }
        }
        return "seed=%d player=%s steps=%d score=%d level=%d hash=%016x"
                .formatted(seed, name, world.steps(), world.score(), world.level(), hash);
    }
}
