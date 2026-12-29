package lu.unreal.asteroids.training;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import lu.unreal.asteroids.world.World;
import lu.unreal.asteroids.world.Worlds;
import lu.unreal.omnius.genome.BrainKind;
import lu.unreal.omnius.neat.Neat;
import lu.unreal.omnius.neat.Settings;
import lu.unreal.omnius.training.GenerationReport;
import lu.unreal.omnius.training.Trainer;
import lu.unreal.omnius.training.TrainerSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class TrainingServiceTest {
    @TempDir
    private Path root;
    private final Events events = new Events();

    @Test
    void startsPaused() throws Exception {
        try (TrainingService service = service(20)) {
            assertEquals(TrainingService.State.PAUSED, service.state());
            assertEquals(40, service.progress().all());
            assertEquals(0, service.progress().done());
        }
    }

    @Test
    void pauseWaitsForTheGeneration() throws Exception {
        try (TrainingService service = service(300)) {
            service.start();
            await(() -> service.progress().done() > 0);
            assertEquals(TrainingService.State.RUNNING, service.state());
            service.pause();
            assertEquals(TrainingService.State.PAUSING, service.state());
            assertEquals(TrainingService.State.RUNNING, events.nextState());
            assertEquals(TrainingService.State.PAUSED, events.nextState());
            assertEquals(TrainingService.State.PAUSED, service.state());
            assertEquals(1, events.generations.size());
            assertEquals(0, service.progress().done());
            assertEquals("training", events.thread);

            service.start();
            events.nextGeneration();
            events.nextGeneration();
        }
        assertEquals(TrainingService.State.RUNNING, events.nextState());
        assertEquals(TrainingService.State.CLOSED, events.nextState());
    }

    @Test
    void startWhilePausingGoesOn() throws Exception {
        try (TrainingService service = service(100)) {
            service.start();
            await(() -> service.progress().done() > 0);
            service.pause();
            service.start();
            assertEquals(TrainingService.State.RUNNING, service.state());
            events.nextGeneration();
            events.nextGeneration();
        }
    }

    @Test
    void pausesAfterTheWantedGenerations() throws Exception {
        try (TrainingService service = service(20)) {
            service.start(TrainingLimit.generations(2));
            assertEquals(TrainingService.State.RUNNING, events.nextState());
            assertEquals(TrainingService.State.PAUSED, events.nextState());
            assertEquals(2, events.generations.size());
            // Counted from the new start.
            service.start(TrainingLimit.generations(3));
            assertEquals(TrainingService.State.RUNNING, events.nextState());
            assertEquals(TrainingService.State.PAUSED, events.nextState());
            assertEquals(5, events.generations.size());
        }
    }

    @Test
    void pausesWhenTheTimeIsOver() throws Exception {
        AtomicLong minutes = new AtomicLong();
        TrainingRun run = TrainingRun.create(root, settings(20, 2), 4, 600, new TestFiles());
        // The clock is read at the start and after each generation, and is one minute later every time.
        LongSupplier clock = () -> Duration.ofMinutes(minutes.incrementAndGet()).toNanos();
        try (TrainingService service = new TrainingService(run, events, clock)) {
            service.start(TrainingLimit.time(Duration.ofMinutes(3)));
            events.nextState();
            assertEquals(TrainingService.State.PAUSED, events.nextState());
            assertEquals(3, events.generations.size());
        }
    }

    @Test
    void tellsWhenItWillPause() throws Exception {
        AtomicLong minutes = new AtomicLong();
        TrainingRun run = TrainingRun.create(root, settings(20, 2), 4, 600, new TestFiles());
        List<TrainingService.Limits> seen = new CopyOnWriteArrayList<>();
        TrainingService[] service = new TrainingService[1];
        Events listener = new Events() {
            @Override
            public void progressed(int next, Optional<PlayerRecord> player, Optional<IOException> saveFailure) {
                GenerationRecord record = (GenerationRecord) player.orElseThrow();
                seen.add(service[0].limits());
                minutes.addAndGet(4);
            }
        };
        try (TrainingService created = new TrainingService(run, listener,
                () -> Duration.ofMinutes(minutes.get()).toNanos())) {
            service[0] = created;
            TrainingService.Limits none = new TrainingService.Limits(OptionalInt.empty(), Optional.empty());
            assertEquals(none, created.limits());
            for (int first = 0; first < 6; first += 3) {
                seen.clear();
                created.start(new TrainingLimit(OptionalInt.of(3), Optional.of(Duration.ofMinutes(60))));
                assertEquals(TrainingService.State.RUNNING, listener.nextState());
                assertEquals(TrainingService.State.PAUSED, listener.nextState());
                OptionalInt last = OptionalInt.of(first + 2);
                assertEquals(List.of(new TrainingService.Limits(last, Optional.of(Duration.ofMinutes(60))),
                        new TrainingService.Limits(last, Optional.of(Duration.ofMinutes(56))), none), seen);
                assertEquals(none, created.limits());
            }
            created.start();
            assertEquals(none, created.limits());
        }
    }

    @Test
    void startWithoutLimitRemovesTheLimit() throws Exception {
        try (TrainingService service = service(20)) {
            service.start(TrainingLimit.generations(1));
            service.start();
            for (int i = 0; i < 3; i++) {
                events.nextGeneration();
            }
        }
    }

    @Test
    void limitsMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> TrainingLimit.generations(0));
        assertThrows(IllegalArgumentException.class, () -> TrainingLimit.time(Duration.ZERO));
    }

    @Test
    void threadsCanBeChangedWhileRunning() throws Exception {
        try (TrainingService service = service(100)) {
            assertEquals(4, service.threads());
            service.start();
            events.nextGeneration();
            service.setThreads(1);
            assertEquals(1, service.threads());
            events.nextGeneration();
            assertThrows(IllegalArgumentException.class, () -> service.setThreads(0));
            service.setThreads(6);
            events.nextGeneration();
        }
    }

    @Test
    void closeStopsQuickly() throws Exception {
        TrainingService service = new TrainingService(
                TrainingRun.create(root, settings(2000, 20), 4), events);
        service.start();
        await(() -> service.progress().done() > 0);
        long start = System.nanoTime();
        service.close();
        assertTrue(System.nanoTime() - start < Duration.ofSeconds(10).toNanos());
        assertEquals(TrainingService.State.CLOSED, service.state());
        service.close();
        service.start();
        assertEquals(TrainingService.State.CLOSED, service.state());
        // The run is free again.
        try (TrainingRun run = TrainingRun.open(root.resolve("run"), 1)) {
            assertEquals(0, run.history().size());
        }
    }

    @Test
    void trainingGoesOnWhenSavingFails() throws Exception {
        TestFiles files = new TestFiles();
        try (TrainingService service = service(20, files)) {
            files.failures = Integer.MAX_VALUE;
            service.start();
            assertTrue(events.nextGeneration().saveFailure.isPresent());
            assertTrue(events.nextGeneration().saveFailure.isPresent());
            files.failures = 0;
            while (events.nextGeneration().saveFailure.isPresent()) {
                // Generations that were finished before the files worked again.
            }
        }
        try (RunFolder run = RunFolder.open(root.resolve("run"))) {
            assertTrue(run.history().size() >= 3);
        }
    }

    @Test
    void failedSaveWhileClosingIsReported() throws Exception {
        TestFiles files = new TestFiles();
        try (TrainingService service = service(20, files)) {
            files.failures = Integer.MAX_VALUE;
            service.start();
            events.nextGeneration();
        }
        events.nextState();
        assertEquals(TrainingService.State.CLOSED, events.nextState());
        assertInstanceOf(IOException.class, events.failure);
    }

    @Test
    void failureIsReported() throws Exception {
        // Networks that don't fit the game.
        RunSettings settings = settings(4, 2);
        Trainer trainer = Trainer.create(
                Neat.create(Settings.builder(Evolution.DEFAULT.inputs().count(), 1, BrainKind.withoutMemory()).build(),
                        settings.seed()),
                TrainerSettings.builder().populationSize(4).build());
        GenerationReport report = trainer.evolve((genome, random) -> 1);
        try (RunFolder folder = RunFolder.create(root, settings)) {
            folder.save(new GenerationRecord(0, report.best(), 1, 1, 1, 1), trainer.toJson(), StartLevels.FIRST);
        }
        try (TrainingService service = new TrainingService(TrainingRun.open(root.resolve("run"), 2), events)) {
            service.start();
            assertEquals(TrainingService.State.RUNNING, events.nextState());
            assertEquals(TrainingService.State.FAILED, events.nextState());
            assertInstanceOf(IllegalArgumentException.class, events.failure);
            assertEquals(TrainingService.State.FAILED, service.state());
        }
    }

    @Test
    void failingListenerDoesNotStopTraining() throws Exception {
        BlockingQueue<Integer> generations = new LinkedBlockingQueue<>();
        TrainingListener listener = new TrainingListener() {
            @Override
            public void progressed(int next, Optional<PlayerRecord> player, Optional<IOException> saveFailure) {
                GenerationRecord record = (GenerationRecord) player.orElseThrow();
                generations.add(record.generation());
                throw new IllegalStateException("expected in this test");
            }

            @Override
            public void stateChanged(TrainingService.State state, Throwable failure) {
                throw new IllegalStateException("expected in this test");
            }
        };
        TrainingRun run = TrainingRun.create(root, settings(20, 2), 4, 600, new TestFiles());
        try (TrainingService service = new TrainingService(run, listener)) {
            service.start();
            assertEquals(0, generations.poll(30, TimeUnit.SECONDS));
            assertEquals(1, generations.poll(30, TimeUnit.SECONDS));
        }
    }

    @Test
    void listenerCanCloseTheService() throws Exception {
        TrainingService[] service = new TrainingService[1];
        TrainingRun run = TrainingRun.create(root, settings(20, 2), 4, 600, new TestFiles());
        service[0] = new TrainingService(run, new Events() {
            @Override
            public void progressed(int next, Optional<PlayerRecord> player, Optional<IOException> saveFailure) {
                GenerationRecord record = (GenerationRecord) player.orElseThrow();
                service[0].close();
            }
        });
        service[0].start();
        await(() -> service[0].state() == TrainingService.State.CLOSED);
        assertEquals(1, run.history().size());
    }

    private TrainingService service(int population) throws IOException {
        return service(population, new TestFiles());
    }

    private TrainingService service(int population, TestFiles files) throws IOException {
        return new TrainingService(TrainingRun.create(root, settings(population, 2), 4, 600, files), events);
    }

    private static RunSettings settings(int population, int games) {
        return new RunSettings("run", 42, population, games, World.RULES_VERSION, Worlds.RULES, Instant.now());
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        while (!condition.getAsBoolean()) {
            Thread.sleep(1);
        }
    }

    private record Generation(GenerationRecord record, Optional<IOException> saveFailure) {
    }

    private static class Events implements TrainingListener {
        final BlockingQueue<Generation> generations = new LinkedBlockingQueue<>();
        final BlockingQueue<TrainingService.State> states = new LinkedBlockingQueue<>();
        volatile Throwable failure;
        volatile String thread;

        @Override
        public void progressed(int next, Optional<PlayerRecord> player, Optional<IOException> saveFailure) {
                GenerationRecord record = (GenerationRecord) player.orElseThrow();
            thread = Thread.currentThread().getName();
            generations.add(new Generation(record, saveFailure));
        }

        @Override
        public void stateChanged(TrainingService.State state, Throwable failure) {
            this.failure = failure;
            states.add(state);
        }

        Generation nextGeneration() throws InterruptedException {
            return generations.take();
        }

        TrainingService.State nextState() throws InterruptedException {
            return states.take();
        }
    }
}
