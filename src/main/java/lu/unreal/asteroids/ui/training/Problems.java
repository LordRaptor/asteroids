package lu.unreal.asteroids.ui.training;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.NoSuchFileException;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.RunLockedException;
import lu.unreal.asteroids.training.RunVersionException;

/** Says in plain words what went wrong with a run, and what the user can do. */
final class Problems {
    private Problems() {
    }

    static String opening(String name, Throwable failure) {
        String start = "\u201c" + name + "\u201d can't be opened. ";
        return switch (failure) {
            case RunVersionException e -> start + "Another version of the game made it. Its files are not damaged:"
                    + " open it with that version." + (e.playersReadable() ? " With \u201cPlayers\u2026\u201d you can start a"
                    + " new training from one of its players here." : "") + "\n" + details(failure);
            case RunLockedException _ -> start + "It is already open in another window or program. Close it there,"
                    + " then try again.";
            case NoSuchFileException _ -> start + "Some of its files are missing. If you moved or deleted them, put"
                    + " them back, then try again.\n" + details(failure);
            case FileSystemException _ -> start + "Its files can't be read right now. Another program may be using"
                    + " them. Wait a moment, then try again.\n" + details(failure);
            default -> start + "Its files are damaged. Nothing was changed."
                    + " You can put back a copy of its folder if you have one, or start a new training.\n"
                    + details(failure);
        };
    }

    static String readingPlayers(String name, Throwable failure) {
        return "The players of \u201c" + name + "\u201d can't be used here. Nothing was changed.\n" + details(failure);
    }

    static String creating(Throwable failure) {
        return "The training could not be created. Check that the disk is not full and that you may write to the"
                + " folder, then try again.\n" + details(failure);
    }

    static String listing(Throwable failure) {
        return "The saved trainings can't be read. Another program may be using the folder. Go back and try again.\n"
                + details(failure);
    }

    static String saving(IOException failure) {
        return "Saving failed, but training can go on: every save tries again. Check that the disk is not full and"
                + " that no other program uses the files. " + details(failure);
    }

    static String closing(Method method, Throwable failure) {
        return "The last " + method.units(2) + " could not be saved. They are trained again when you continue this run, with the"
                + " same results. " + details(failure);
    }

    static String lastAttempt(Method method, IOException failure) {
        return "The last " + method.units(2) + " are not saved yet. This is the last attempt. If it fails, they are trained again"
                + " when you continue this run, with the same results. " + details(failure);
    }

    /**
     * Says that the window does not wait any longer.
     *
     * @param failure why the last save failed, or {@code null} if it did not
     */
    static String givingUp(Method method, IOException failure) {
        return "Saving takes too long. " + (failure == null ? "Another program may be using the files."
                : "The last save failed.") + " What is not saved of the last " + method.units(2) + " is trained again when you continue this"
                + " run, with the same results." + (failure == null ? "" : " " + details(failure));
    }

    static String training(Method method, Throwable failure) {
        return "Training stopped because of an error. Everything up to the last saved " + method.unit() + " is safe. "
                + switch (method) {
                    case NEAT -> "Press Start to try again. ";
                    case PPO -> "Go to the menu and open this training again to go on from there. ";
                } + details(failure);
    }

    private static String details(Throwable failure) {
        String text = failure.getMessage();
        if (failure instanceof FileSystemException e && e.getReason() == null) {
            // The message is only the name of the file.
            text = (failure instanceof AccessDeniedException ? "access denied: "
                    : failure instanceof NoSuchFileException ? "not found: " : "") + e.getFile();
        }
        return "Details: " + (text == null ? failure.getClass().getSimpleName() : text);
    }
}
