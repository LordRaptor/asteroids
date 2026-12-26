package lu.unreal.asteroids.training;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** File operations that can fail and never really wait. */
class TestFiles extends FileOperations {
    /** How many of the next operations fail. */
    volatile int failures;
    /** How many operations work before that. */
    volatile int successesBeforeFailures;
    /** The name of a file that can never be written. */
    volatile String unwritable;
    /** The name of a file that can never be read. */
    volatile String unreadable;
    final List<Long> waits = new ArrayList<>();

    private void check() throws IOException {
        if (failures > 0 && successesBeforeFailures-- <= 0) {
            failures--;
            throw new IOException("the file is locked");
        }
    }

    @Override
    byte[] read(Path file) throws IOException {
        check();
        if (file.getFileName().toString().equals(unreadable)) {
            throw new IOException("the file is locked");
        }
        return super.read(file);
    }

    @Override
    void write(Path file, byte[] content) throws IOException {
        check();
        if (file.getFileName().toString().equals(unwritable)) {
            throw new IOException("the disk is full");
        }
        super.write(file, content);
    }

    @Override
    void writeFrom(Path file, long position, byte[] content) throws IOException {
        check();
        super.writeFrom(file, position, content);
    }

    @Override
    void replace(Path from, Path to) throws IOException {
        check();
        super.replace(from, to);
    }

    @Override
    void sleep(long millis) {
        waits.add(millis);
    }
}
