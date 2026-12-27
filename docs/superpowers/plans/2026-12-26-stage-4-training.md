# Stage 4: Training Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Evolve players with Omnius from the command line, on several cores, saved after every generation and continued exactly.

**Architecture:** `TrainingRun` is one saved run: it trains one generation per call and saves it. `TrainingService` calls it in a loop on its own thread and tells listeners. The command line and the stage 5 window both use the service.

**Tech Stack:** Java 25, Omnius core 1.2.0, Gson 2.15.0 (own dependency, because Omnius does not pass it on), JUnit 5

**Spec:** `docs/superpowers/specs/2026-12-26-ai-player-design.md`

Names of `world` and `player` come from the stage 2 plan.

## Global Constraints

- All players of a generation play the same 5 seeds (default), and the next generation gets new ones.
- Training games: one ship (`extraShips` 0), at most 3 minutes of game time, or 20 seconds without hitting an asteroid.
- Fitness: average over the games of points plus one point per second survived.
- 10 fixed test seeds, never used in training. The best player so far is chosen by test score.
- Training uses `max(1, cores - 1)` threads. Results do not depend on the number of threads.
- Saved after every generation; replaced in one move; previous save kept; locked files retried; failure to save never stops training.
- Continuing gives the same results as never stopping, on the same machine, Java and game version.
- `training` imports nothing from Swing.

## Review Focus

- The same run is opened twice, for example window and command line: the second is refused with a clear message (Task 2).
- The computer loses power while saving: the run opens with at most one generation repeated (Task 2).
- A run name contains characters that Windows forbids, or is empty or a reserved name like `CON` (Task 2).
- The disk is full or a file stays locked for minutes: training goes on and nothing is missing later (Task 2).
- Ctrl+C on the command line: it stops cleanly and the run can continue (Task 4).

## Order

Tasks 1 and 2 in parallel, then 3, then 4, then 5. Tasks 1 and 2 may start while stage 3 is still optimizing. Merge after stage 3, because `RULES_VERSION` may still change there.

---

### Task 1: Games, seeds and fitness

**Files:** Create `training/TrainingGame.java`, `training/GameResult.java`, `training/Seeds.java`. Tests: `TrainingGameTest`, `SeedsTest`.

**Produces:**

```java
public record GameResult(int score, double seconds, long shotsFired, long shotsHit) { public double fitness(); } // score + seconds
public final class TrainingGame {   // also used for replays, so both follow the same limits
    public static final int MAX_STEPS = 10_800, MAX_STEPS_WITHOUT_HIT = 1_200;
    public TrainingGame(long seed, Rules rules, Player player);  // resets the player
    public World world(); public boolean finished(); public void step(); public GameResult result();
    public static GameResult play(long seed, Rules rules, Player player, BooleanSupplier cancelled); // checks every 600 steps; throws CancellationException
}
public final class Seeds {
    public static long training(long runSeed, int generation, int game); // SeededRandom.derived(runSeed, generation, game).nextLong()
    public static long test(int game);                                   // SeededRandom.derived(0x7E57_5EEDL, game).nextLong(), game 0..9
    public static final int TEST_GAMES = 10;
    public static long evaluation(int game);                             // SeededRandom.derived(0xE7A1_5EEDL, game).nextLong(), game 0..99
    public static final int EVALUATION_GAMES = 100;
}
```

`finished()`: game over, `steps() >= MAX_STEPS`, or `steps() - lastHitStep() >= MAX_STEPS_WITHOUT_HIT`.

- [x] **Step 1: Write the failing tests**
  - `idlePlayerEndsAfterTwentySeconds` at the latest; `hittingResetsTheLimit`; `neverLongerThanThreeMinutes` (use an invulnerable scripted case or a package-private limit).
  - `fitnessAddsPointsAndSeconds`: `new GameResult(300, 42.5, 9, 3).fitness() == 342.5`.
  - `generationsAndGamesGetDifferentSeeds`: 1,000 generations of 5 games for 3 run seeds give no duplicates and no test seed.
- [x] **Step 2:** `./gradlew test --tests '*TrainingGameTest' --tests '*SeedsTest'` fails.
- [x] **Step 3:** Implement.
- [x] **Step 4:** Same command passes.
- [x] **Step 5:** Commit `feat: add training games with fixed limits`.

### Task 2: Run folder

**Files:** Create `training/RunSettings.java`, `training/GenerationRecord.java`, `training/RunFolder.java`, `training/RunSummary.java`, `training/RunLockedException.java`, `training/RunVersionException.java`. Test: `RunFolderTest`. Add `com.google.code.gson:gson:2.15.0`.

**Produces:**

```java
public record GenerationRecord(int generation, Genome best, double bestFitness, double averageFitness, double testScore, int species) {
    public static Optional<GenerationRecord> champion(List<GenerationRecord> history);  // best test score, the earliest on a tie
}
public record RunSettings(String name, long seed, int population, int gamesPerPlayer, int rulesVersion, Rules rules, Instant created) {} // population 2..10_000, games 1..100
public final class RunFolder implements AutoCloseable {
    public static Path defaultRoot();                       // ~/.asteroids/runs
    public static List<RunSummary> list(Path root);         // newest first; skips folders that are not runs
    public static RunFolder create(Path root, RunSettings settings);
    public static RunFolder open(Path folder);              // throws RunLockedException, an IOException
    // list, create, open and close can throw IOException, also in TrainingRun
    public RunSettings settings(); public List<GenerationRecord> history();
    public List<String> warnings(); public int nextGeneration();
    Optional<String> trainerJson();
    void save(GenerationRecord record, String trainerJson) throws IOException;
}
```

**Format:**

| File | Content |
|---|---|
| `run.json` | `format` 1 and the settings; seed as a string; the rules from `Rules.toJson()`; written once |
| `history.jsonl` | one generation per line, genome from `Genome.toJson()`; only ever appended |
| `trainer.json`, `trainer.json.bak` | `Trainer.toJson()`, and the one before |
| `run.lock` | held with a `FileLock` while the run is open |

- **Saving:** append the generation to the history and force it to disk. Write `trainer.json.tmp` and force it, move `trainer.json` to `.bak`, then move the new one into place (`ATOMIC_MOVE`). The history is therefore never behind the trainer.
- **Retry:** 10 tries, waiting 50 ms and doubling up to 1 s. After a failure the records stay in memory; the next save writes them first, then the newest trainer.
- **Opening:** opens with everything that can be used, changes no file, and puts what is wrong into `warnings()`. Let G be the generation of `trainer.json`, or of the backup if that is missing or damaged, or if only the backup has a complete history.
  - Records from G on are ignored and cut off at the next save, because training makes them again.
  - Records below G that are missing or damaged are lost, but training goes on exactly. `history()` then has gaps, and `nextGeneration()` counts. Damaged lines stay in the file, or are copied to `history.jsonl.old` before they are cut off.
  - The run starts again from generation 0 only if there is no trainer and no backup, or if the very first save was not finished. If trainer files exist but all are damaged, opening fails and no file is changed.
  - A file that stays locked is not a damaged one: opening fails. A damaged `trainer.json` never replaces the backup.
- **While open:** a history file that somebody deletes or empties is written again from memory.
- **Folder names:** the name with everything except letters, digits, space, `-` and `_` replaced by `_`, trimmed, at most 60 characters; reserved Windows names get a `_` in front; if taken, " 2", " 3" and so on. Empty names are rejected.

- [x] **Step 1: Write the failing tests** (with `@TempDir`)
  - `keepsEveryGeneration`: 50 saves, close, open: 50 equal records in order.
  - `damagedTrainerFallsBackToBackup`: cut `trainer.json` in half; the history ends one generation earlier, and the next save continues it without a duplicate.
  - `halfWrittenLastLineIsIgnored`.
  - `failedSaveIsMadeUpForLater`: with an injected file operation that fails for one whole save, the next save writes both generations.
  - `lockedFileIsRetried`: the injected operation fails 3 times, then works; nothing is reported.
  - `secondOpenIsRefused`; `closingReleasesTheLock`.
  - `namesBecomeSafeFolders`: `a/b:c`, `CON`, 100 characters, and the same name twice.
  - `damagedLineOnlyLosesItsOwnGeneration`, `deletedOrDamagedHistoryKeepsTheTrainer`: training goes on, with a warning.
- [x] **Step 2:** `./gradlew test --tests '*RunFolderTest'` fails.
- [x] **Step 3:** Implement.
- [x] **Step 4:** Same command passes.
- [x] **Step 5:** Commit `feat: save training runs safely`.

### Task 3: Training a run

**Files:** Create `training/Evaluation.java`, `training/TrainingLimit.java`, `training/TrainingRun.java`, `training/TrainingService.java`, `training/TrainingListener.java`, `training/NeatDefaults.java`. Tests: `TrainingRunTest`, `TrainingServiceTest`.

**Produces:**

```java
public final class TrainingRun implements AutoCloseable {
    public static TrainingRun create(Path root, RunSettings settings, int threads);
    public static TrainingRun open(Path folder, int threads);
    public RunSettings settings(); public boolean rulesChanged();   // saved version differs from World.RULES_VERSION
    public List<String> warnings();                                 // damage found while opening, for the user
    public int nextGeneration();                                    // also the number of finished generations
    public boolean balanceChanged();                                // stored rules differ from Rules.standard(); no error
    public List<GenerationRecord> history();                        // unmodifiable copy, safe from any thread
    public Optional<GenerationRecord> champion();                   // best test score, the earliest on a tie
    public GenerationRecord trainGeneration(BooleanSupplier cancelled); // CancellationException leaves the run unchanged
    public Optional<IOException> lastSaveFailure();                 // empty again after a successful save
    public static int defaultThreads();                             // leaves one core free
    public Path folder();
    public void close() throws IOException;                         // tries once more to save what could not be saved
}
public final class TrainingService implements AutoCloseable {
    public enum State { PAUSED, RUNNING, PAUSING, FAILED, CLOSED }
    public TrainingService(TrainingRun run, TrainingListener listener); // starts PAUSED
    public void start(); public void pause();                       // pause: after the running generation
    public void start(TrainingLimit limit);                         // pauses by itself; replaces an earlier limit
    public record Limits(OptionalInt lastGeneration, Optional<Duration> timeLeft) {}
    public Limits limits();                                         // when it will pause by itself; empty if not running
    public int threads(); public void setThreads(int threads);      // at any time; also in TrainingRun
    public State state(); public int finishedGames(), gamesPerGeneration(); // progress, from any thread
    public void close();                                            // cancels the running generation and waits
}
public record TrainingLimit(OptionalInt generations, Optional<Duration> time) {} // NONE, generations(n), time(d)
public record Evaluation(Result player, Result spinAndFire) {       // used by --evaluate and the window
    public static final int GAMES = 2 * Seeds.EVALUATION_GAMES;
    public record Result(double score, double hitRate) {}
    public static Evaluation of(Genome genome, Rules rules, IntConsumer progress, BooleanSupplier cancelled); // on the calling thread
    public OptionalDouble ratio();
}
public interface TrainingListener { void generationFinished(GenerationRecord record, Optional<IOException> saveFailure); void stateChanged(TrainingService.State state, Throwable failure); }
```

**Rules:** a new run stores `Rules.standard()`. All its training, test and replay games use the stored rules, also after `balance.json` changes. `World.RULES_VERSION` only stands for the behaviour of the code. Rules of a run that lack a key of the current code cannot be read; opening it then says so, and the run stays in the list.

**Threads:** the service has one thread, "training", which alone uses the `Trainer`. Games run on a fixed pool of named daemon threads at below-normal priority. The service takes over the run, and `close()` closes it too. Listener calls come from the training thread; a window must pass them on with `invokeLater`. `PAUSING` is therefore not reported to listeners: `pause()` changes `state()` at once. An exception from a listener is logged and does not stop training.

**A generation:** call `trainer.evolveTogether`. Submit one task per genome and game, each with its own `BrainPlayer`. Average the fitness in game order, so that thread timing cannot change the sum. Then the generation's best plays the 10 test seeds; the test score is the average of the points. Both happen inside the scorer, because `evolveTogether` moves the trainer on as soon as the scorer returns: cancelling during the test games must leave it unchanged too. Save, then return.

**NeatDefaults:** 28 inputs, 3 outputs, `BrainKind.withoutMemory()`, output `TANH`, hidden `TANH` and `RELU`, 6 random starting connections, new node 0.1, new connection 0.2, `removeConnectionProbability(0.02)`, `weightNudge(0.6)`, `replaceWeightProbability(0.02)`, compatibility threshold 1.5, `SpeciationSettings.towards(10)`, species stagnation limit 30, population stagnation limit 0 (off), `parallel(false)`. Changed by Task 5, see `docs/benchmarks/training.md`.

- [x] **Step 1: Write the failing tests** (population 20, 2 games, 5 generations; use a package-private step limit so each takes seconds)
  - `threadsDoNotChangeResults`: 1 and 4 threads give equal histories, genomes included.
  - `continuingEqualsNeverStopping`: 5 generations at once equal 2, close, open, 3 more.
  - `cancelledGenerationIsRepeatedTheSame`: cancel in generation 3, close, open; the result equals the uninterrupted run.
  - `championIsChosenByTestScore`: a record with lower fitness and higher test score wins.
  - `replayRepeatsTheFirstTrainingGame`: `TrainingGame.play(Seeds.training(seed, g, 0), settings.rules(), new BrainPlayer(record.best()), ...)` twice gives equal results.
  - `rulesChangedIsReported`: `run.json` with another version.
  - Service: `pauseWaitsForTheGeneration`, `closeStopsQuickly` (below 2 s), `trainingGoesOnWhenSavingFails`, `failureIsReported`.
- [x] **Step 2:** `./gradlew test --tests '*TrainingRunTest' --tests '*TrainingServiceTest'` fails.
- [x] **Step 3:** Implement.
- [x] **Step 4:** Same command passes.
- [x] **Step 5:** Commit `feat: train players that can be saved and continued`.

### Task 4: Command line

**Files:** Create `training/TrainCommand.java`. Modify `Asteroids.java`, `README.md` (create if missing), `CLAUDE.md`. Test: `TrainCommandTest`.

```
asteroids --train NAME [--seed N] [--population N] [--games N] [--generations N] [--minutes N] [--threads N] [--runs-dir PATH]
asteroids --evaluate NAME [--runs-dir PATH]
```

- `--train` continues the run if it exists; giving a different seed, population or games for it is an error. Without `--generations` and `--minutes` it runs until Ctrl+C. It prints one line per generation: number, best and average fitness, test score, species, seconds. It never loads Swing classes.
- `--evaluate` plays the champion and `SpinAndFirePlayer` on 100 evaluation seeds, with the rules of the run. Nothing else uses these seeds: the 10 test games also choose the champion, so its score there is partly luck. It prints both average scores, their ratio and both hit rates.
- Changed rules print the warning and go on. Wrong arguments print the usage and exit with 2.

- [x] **Step 1: Write the failing tests:** `trainsThenContinues` (2 + 2 generations give 4 records), `rejectsOtherSettingsForAnExistingRun`, `unknownOptionShowsUsage`, `worksWithoutADisplay` (with `java.awt.headless=true`).
- [x] **Step 2:** `./gradlew test --tests '*TrainCommandTest'` fails.
- [x] **Step 3:** Implement. Ctrl+C uses a shutdown hook that closes the service.
- [x] **Step 4:** The same command passes. Also press Ctrl+C in a real run and continue it; report the output.
- [x] **Step 5:** Commit `feat: train from the command line`.

### Task 5: Do players learn?

**Files:** Modify `training/NeatDefaults.java` if needed. Extend `docs/benchmarks/training.md`.

- [x] **Step 1:** Train one run with default settings for 5 minutes, then `--evaluate`. If the test score does not rise, find out why before a longer run: watch the senses and outputs of the champion, the number of species and the share of games that end by the 20-second limit.
- [x] **Step 2:** Train with the final defaults for one hour (`--minutes 60`). The champion must reach at least 1.5 times the average score of `SpinAndFirePlayer` on the evaluation seeds (`--evaluate`). Record the result either way, with seed, commit and generations. **Result:** 13.4 and 14.6 times the script with seeds 301 and 302, see `docs/benchmarks/training.md`.
- [x] **Step 3:** If it misses, look at its hit rate and turning. If it spins and fires all the time, change the fitness to `score * (0.5 + 0.5 * shotsHit / max(1, shotsFired)) + seconds`, update its test and repeat Step 2. Make at most three one-hour attempts, then report to the coordinator.
  Not needed: it did not miss.
- [x] **Step 4:** Do all of this in a runs folder of its own (`--runs-dir`), never in the owner's `~/.asteroids/runs`. Say in the report where the final run is, so the owner can watch it.
- [x] **Step 5:** Commit `docs: record training results`.
