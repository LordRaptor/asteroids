package lu.unreal.asteroids.ui.training;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import lu.unreal.asteroids.training.RunFolder;
import lu.unreal.asteroids.training.RunSummary;

/** Keeps the names of runs apart. Names that only differ in capital letters count as the same. */
final class RunNames {
    private RunNames() {
    }

    /** Reads the names of the saved runs, which can take a moment. */
    static List<String> read(Path root) throws IOException {
        return RunFolder.list(root).stream().map(RunSummary::name).toList();
    }

    static boolean isTaken(String name, List<String> names) {
        return names.stream().anyMatch(name::equalsIgnoreCase);
    }

    /** Returns the name, with a number behind it if it is taken. */
    static String unique(String name, List<String> names) {
        String unique = name;
        for (int number = 2; isTaken(unique, names); number++) {
            unique = name + " (" + number + ")";
        }
        return unique;
    }
}
