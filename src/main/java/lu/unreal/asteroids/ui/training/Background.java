package lu.unreal.asteroids.ui.training;

import java.awt.EventQueue;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Does slow work away from Swing's thread. */
final class Background {
    private Background() {
    }

    /**
     * Starts the work on a new thread that doesn't keep the program alive.
     *
     * @param done gets the result on Swing's thread
     * @param failed gets the failure on Swing's thread
     */
    static <T> void run(String name, Callable<T> work, Consumer<T> done, Consumer<Throwable> failed) {
        Thread thread = new Thread(() -> {
            T result;
            try {
                result = work.call();
            } catch (Throwable e) {
                System.getLogger(Background.class.getName()).log(System.Logger.Level.WARNING, name + " failed", e);
                EventQueue.invokeLater(() -> failed.accept(e));
                return;
            }
            EventQueue.invokeLater(() -> done.accept(result));
        }, name);
        thread.setDaemon(true);
        thread.start();
    }
}
