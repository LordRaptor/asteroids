package lu.unreal.asteroids.ui.training;

import static lu.unreal.asteroids.ui.training.Records.await;
import static lu.unreal.asteroids.ui.training.Records.onSwingThread;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.ref.Reference;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import lu.unreal.asteroids.training.RunLockedException;
import lu.unreal.asteroids.training.RunSettings;
import lu.unreal.asteroids.training.TrainingRun;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class RunOpenerTest {
    @Test
    void runForALeftScreenIsClosed(@TempDir Path root) throws Exception {
        TrainingRun run = TrainingRun.create(root,
                new RunSettings("run", 1, 2, 1, World.RULES_VERSION, Worlds.RULES, Instant.now()), 1);
        AtomicBoolean told = new AtomicBoolean();
        onSwingThread(() -> {
            Form form = new Form("Form", () -> { }) { };
            RunOpener.open(form, () -> run, _ -> told.set(true), _ -> told.set(true));
            form.leave();
        });
        await(() -> {
            try {
                TrainingRun.open(run.folder(), 1).close();
                return true;
            } catch (RunLockedException e) {
                return false;
            }
        });
        assertFalse(told.get());
        // Without this, the garbage collector could unlock a run that nobody has closed.
        Reference.reachabilityFence(run);
    }
}
