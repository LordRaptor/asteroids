package lu.unreal.asteroids.training;

import java.nio.file.Files;
import java.nio.file.Path;

/** A program that trains and is stopped from outside after the first generation, as by Ctrl+C. */
final class ExitWhileTraining {
    private ExitWhileTraining() {
    }

    /** @param args the runs folder and the folder of the run */
    public static void main(String[] args) throws Exception {
        Thread.ofPlatform().daemon().start(() ->
                TrainCommand.run(new String[] {"--train", "run", "--runs-dir", args[0]}, System.out, System.err));
        Path history = Path.of(args[1], "history.jsonl");
        while (!Files.exists(history) || Files.size(history) == 0) {
            Thread.sleep(5);
        }
        // Runs the shutdown hooks, like Ctrl+C.
        System.exit(3);
    }
}
