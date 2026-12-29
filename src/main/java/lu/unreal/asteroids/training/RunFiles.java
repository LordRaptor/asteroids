package lu.unreal.asteroids.training;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import lu.unreal.asteroids.player.InputSet;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;

/** What the folders of all runs have in common, whatever trains them. */
final class RunFiles {
    /** The settings, which make a folder a run. */
    static final String SETTINGS = "run.json";
    /** The state of the training after the last save. */
    static final String TRAINER = "trainer.json";
    /** The one before. */
    static final String BACKUP = "trainer.json.bak";
    /** Locked while the run is open. */
    static final String LOCK = "run.lock";
    static final String TEMPORARY = ".tmp";
    static final String NEWER = " was written by a newer version of the game";

    private static final int TRIES = 10;
    private static final long FIRST_WAIT = 50;
    private static final long LONGEST_WAIT = 1000;
    private static final int LONGEST_NAME = 60;
    private static final Pattern RESERVED = Pattern.compile("(?i)con|prn|aux|nul|com\\d|lpt\\d");

    private RunFiles() {
    }

    /**
     * Keeps others from opening a run until the channel is closed.
     *
     * @throws RunLockedException if it is already open
     */
    static FileChannel lock(Path folder, FileOperations files) throws IOException {
        List<FileChannel> opened = new ArrayList<>();
        retry(files, () -> opened.add(
                FileChannel.open(folder.resolve(LOCK), StandardOpenOption.CREATE, StandardOpenOption.WRITE)));
        FileChannel channel = opened.getFirst();
        try {
            FileLock lock = channel.tryLock();
            if (lock != null) {
                return channel;
            }
        } catch (OverlappingFileLockException e) {
            // Open in this program.
        } catch (Throwable e) {
            closeAfter(e, channel);
            throw e;
        }
        channel.close();
        throw new RunLockedException(folder);
    }

    static void closeAfter(Throwable failure, FileChannel channel) {
        try {
            channel.close();
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
    }

    /** Reads how a run trains. Runs that don't say so are older than the choice, or come from the prototype of PPO. */
    static Method method(JsonObject json, Path file) throws RunVersionException {
        JsonElement name = json.get("method");
        for (Method method : Method.values()) {
            if (new JsonPrimitive(method.name()).equals(name)) {
                return method;
            }
        }
        if (name != null) {
            throw new RunVersionException("This version of the game doesn't know the method " + name + " in " + file
                    + ". Use a version that does", false, null);
        }
        return PpoFolder.isFromPrototype(json) ? Method.PPO : Method.NEAT;
    }

    static byte[] readSettingsFile(Path file, FileOperations files) throws IOException {
        byte[] content = readIfThere(file, files);
        if (content == null) {
            throw new NoSuchFileException(file.toString(), null, "this folder is not a training run");
        }
        return content;
    }

    /**
     * Reads only the beginning of the state of a trainer, which can have many megabytes.
     *
     * @param name of the number
     * @return the number, or -1 if the file is missing, incomplete or can't be read now
     */
    static int quickNumber(Path trainer, String name) {
        try (SeekableByteChannel channel = Files.newByteChannel(trainer)) {
            ByteBuffer last = ByteBuffer.allocate(1);
            channel.position(Math.max(0, channel.size() - 1));
            if (channel.read(last) != 1 || last.get(0) != '}') {
                return -1;
            }
            channel.position(0);
            JsonReader json = new JsonReader(new InputStreamReader(Channels.newInputStream(channel),
                    StandardCharsets.UTF_8));
            json.beginObject();
            while (json.hasNext()) {
                if (json.nextName().equals(name)) {
                    return json.nextInt();
                }
                json.skipValue();
            }
        } catch (IOException | RuntimeException e) {
            // Whoever needs the number reads the files completely.
        }
        return -1;
    }

    /** Makes a name that is allowed for a folder on Windows and Linux. */
    static String folderName(String name) {
        String safe = name.strip().codePoints().limit(LONGEST_NAME)
                .map(c -> Character.isLetterOrDigit(c) || c == ' ' || c == '-' ? c : '_')
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString().strip();
        return RESERVED.matcher(safe).matches() ? "_" + safe : safe;
    }

    /** Creates a new folder, with a number behind its name if that is taken. */
    static Path createFolder(Path root, String name) throws IOException {
        for (int number = 1; ; number++) {
            try {
                return Files.createDirectory(root.resolve(number == 1 ? name : name + " " + number));
            } catch (FileAlreadyExistsException e) {
                // Try the next number.
            }
        }
    }

    /** When a run was saved for the last time, or created if it never was. */
    static Instant lastSaved(Path folder, Instant created, FileOperations files) throws IOException {
        Instant[] lastSaved = {created};
        for (String trainer : List.of(BACKUP, TRAINER)) {
            retry(files, () -> {
                try {
                    lastSaved[0] = Files.getLastModifiedTime(folder.resolve(trainer)).toInstant();
                } catch (NoSuchFileException e) {
                    // Nothing was saved yet.
                }
            });
        }
        return lastSaved[0];
    }

    static JsonObject parse(byte[] content) {
        return JsonParser.parseString(new String(content, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    static GameMode readMode(JsonObject run) {
        JsonElement name = run.get("mode");
        for (GameMode mode : GameMode.values()) {
            if (new JsonPrimitive(mode.name()).equals(name)) {
                return mode;
            }
        }
        throw new IllegalArgumentException("mode must be one of " + List.of(GameMode.values()) + ": "
                + (name == null ? "it is missing" : name));
    }

    static boolean trueOrFalse(JsonObject json, String name) {
        JsonElement value = json.get(name);
        if (value instanceof JsonPrimitive primitive && primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        throw new IllegalArgumentException(name + " must be true or false: "
                + (value == null ? "it is missing" : value));
    }

    static InputSet readInputs(JsonObject json, Path file) throws RunVersionException {
        JsonElement name = json.get("inputs");
        for (InputSet set : InputSet.values()) {
            if (new JsonPrimitive(set.name()).equals(name)) {
                return set;
            }
        }
        if (name instanceof JsonPrimitive primitive && primitive.isString()) {
            throw new RunVersionException("This version of the game doesn't know the inputs " + name + " in " + file
                    + ". Use a version that does", false, null);
        }
        throw new IllegalArgumentException("inputs must be one of " + List.of(InputSet.values()) + ": "
                + (name == null ? "it is missing" : name));
    }

    /** Reads a number without rounding it or cutting anything off. */
    static int wholeNumber(JsonObject json, String name) {
        BigDecimal number = number(json, name);
        try {
            return number.intValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(name + " must be a whole number in the usual range: " + number, e);
        }
    }

    static BigDecimal number(JsonObject json, String name) {
        JsonElement value = json.get(name);
        if (value instanceof JsonPrimitive primitive && primitive.isNumber()) {
            try {
                return new BigDecimal(primitive.getAsString());
            } catch (NumberFormatException e) {
                // Such as NaN. Same message as for anything else that is no number.
            }
        }
        throw new IllegalArgumentException(name + " must be a number: " + (value == null ? "it is missing" : value));
    }

    static Rules readRules(JsonObject rules, Path file) throws IOException {
        if (rules == null) {
            throw new RunVersionException(file + " has no rules. It was written by another version of the game", true,
                    null);
        }
        try {
            return Rules.fromJson(rules.toString());
        } catch (IllegalArgumentException e) {
            throw new RunVersionException("This version of the game can't read the rules in " + file + ". The run was "
                    + "started with another version of the game and can only be continued there: " + e.getMessage(), true, e);
        }
    }

    /** Returns the content of a file, or {@code null} if it does not exist. */
    static byte[] readIfThere(Path file, FileOperations files) throws IOException {
        byte[][] content = new byte[1][];
        retry(files, () -> {
            try {
                content[0] = files.read(file);
            } catch (NoSuchFileException e) {
                content[0] = null;
            }
        });
        return content[0];
    }

    interface Action {
        void run() throws IOException;
    }

    /** Tries several times, because another program can lock a file for a moment. */
    static void retry(FileOperations files, Action action) throws IOException {
        long wait = FIRST_WAIT;
        for (int attempt = 1; ; attempt++) {
            try {
                action.run();
                return;
            } catch (IOException e) {
                if (attempt == TRIES) {
                    throw e;
                }
            }
            try {
                files.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted while waiting for a locked file", e);
            }
            wait = Math.min(2 * wait, LONGEST_WAIT);
        }
    }
    /** Creates or replaces a file. Whoever reads it finds either the old content or all of the new one. */
    static void writeSafely(Path file, byte[] content, FileOperations files) throws IOException {
        Path temporary = file.resolveSibling(file.getFileName() + TEMPORARY);
        retry(files, () -> files.write(temporary, content));
        retry(files, () -> files.replace(temporary, file));
    }

    /**
     * Replaces the state of a trainer, and keeps the one before as a copy.
     *
     * @param keepsOld whether the present one is good; otherwise it must not replace the copy
     * @param moved called once the present one has become the copy, because then only that is left if the rest fails
     */
    static void replaceTrainer(Path folder, byte[] content, boolean keepsOld, Runnable moved, FileOperations files)
            throws IOException {
        Path current = folder.resolve(TRAINER);
        Path temporary = folder.resolve(TRAINER + TEMPORARY);
        retry(files, () -> files.write(temporary, content));
        if (keepsOld) {
            retry(files, () -> {
                try {
                    files.replace(current, folder.resolve(BACKUP));
                } catch (NoSuchFileException e) {
                    // Somebody deleted it, so there is nothing to keep.
                }
            });
            moved.run();
        }
        retry(files, () -> files.replace(temporary, current));
    }
}
