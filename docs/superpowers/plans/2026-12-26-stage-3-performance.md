# Stage 3: Performance Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Measure how fast games run without a window, then speed them up without changing how any seeded game turns out.

**Architecture:** A golden file records the exact state of many seeded games. A benchmark plays the same games and reports game time per second. Each optimization is one commit that keeps the first and improves the second.

**Tech Stack:** Java 25, Gradle, JUnit 5, JMH through `me.champeau.jmh` 0.7.4 (as in Omnius)

**Spec:** `docs/superpowers/specs/2026-12-26-ai-player-design.md`

**Owner:** the performance teammate, for all tasks. Names come from the stage 2 plan.

## Global Constraints

- Speed changes must not change the outcome of a seeded game: positions are compared bit by bit.
- Target: at least 1,000 seconds of game time per second on one core, including the network. If the baseline shows it is wrong, adjust it and say why.
- A benchmark run takes about a minute. Nothing else heavy runs on the computer meanwhile.
- `docs/benchmarks/game.md` names the CPU, JDK, commit and command for every number.
- `world` and `Senses` keep using `StrictMath`.

## Review Focus

- Crowded late levels: speed is measured at level 9 too, not only at the easy start (Task 2).
- An optimization is right only while no object crosses an edge: golden games last long enough to wrap often (Task 1).
- Cached outlines go stale after a step or a split (Task 3).
- Many worlds at once: reused buffers must never be shared between worlds (Task 3).
- Garbage collection eats the gain on several cores: allocation per step is reported (Task 2).

## Order

Tasks 1 and 2 can run in parallel after stage 2 is merged. Tasks 3 and 4 follow in order. Task 5 runs after stage 4 and again after stage 5. Stage 4's Tasks 1 and 2 can run at the same time as Task 3: they only use the public API of `world` and `player`.

---

### Task 1: Golden games

**Files:** Create `src/test/java/lu/unreal/asteroids/world/WorldHash.java`, `src/test/java/lu/unreal/asteroids/GoldenGamesTest.java`, `src/test/java/lu/unreal/asteroids/player/RandomPlayer.java`, `src/test/resources/golden/games-v3.txt`.

**Produces:** `WorldHash.of(World): long` over the raw bits of every public value of world, ship, asteroids with corners, shots and pickups. `RandomPlayer(long seed)`: changes its controls every 10 steps.

- [ ] **Step 1:** Write `seededGamesTurnOutAsRecorded`. It plays seeds 1 to 20, each with `SpinAndFirePlayer` and `RandomPlayer(seed)`, 3 extra ships, up to 7,200 steps. The games use fixed rules from the test sources (`Worlds.RULES`), never `balance.json`, so that tuning the balance does not break the test. Every 60 steps it mixes in `WorldHash` and the bits of the 28 senses. Each line of the file holds seed, player, steps, score, level and hash. The message names the first game that differs.
- [ ] **Step 2:** Add `./gradlew updateGoldenGames`, which writes `games-v<RULES_VERSION>.txt`. The test fails with a clear message if the file for the current version is missing.
- [ ] **Step 3:** Record the file and run `./gradlew test --tests '*GoldenGamesTest'`: passes. Change `STEP_SECONDS` to 1.0 / 61 for a moment: it fails. Undo.
- [ ] **Step 4:** Check that CI on Linux passes with the file recorded on Windows.
- [ ] **Step 5:** Commit `test: record how seeded games turn out`.

Changing the file for an existing version is only right if the behaviour of the code changed on purpose. Then `RULES_VERSION` goes up in the same commit.

### Task 2: Benchmark and baseline

**Files:** Modify `build.gradle`. Create `src/jmh/java/lu/unreal/asteroids/GameBenchmark.java`, `docs/benchmarks/game.md`.

- [ ] **Step 1:** Write the benchmark with throughput in steps per second:
  - `spinAndFire`: whole games with one ship over a fixed list of 20 seeds.
  - `brain`: the same with `BrainPlayer` and a fixed genome from `Neat.create(settings, 1)`, all inputs connected, mutated 50 times.
  - `crowded`: level 9 restored for every iteration, shield always up, 600 steps. Add a package-private way to start at a level if needed; do not change public behaviour.
  - `sensesOnly`: `Senses.read` on a crowded world.
- [ ] **Step 2:** Settings: 2 forks, 3 warm-up and 3 measured iterations of 1 s each, profiler `gc`. Four benchmarks then take about a minute. `./gradlew jmh -PjmhInclude=GameBenchmark` prints results; `check` compiles the benchmark but does not run it.
- [ ] **Step 3:** Record the baseline in `docs/benchmarks/game.md`: steps per second, seconds of game time per second (steps / 60), bytes per step, and error. State whether the target is met.
- [ ] **Step 4:** Commit `perf: measure how fast games run`.

### Task 3: Speed up the world and the senses

**Files:** Modify `world/*.java`, `player/Senses.java`. Test: add `CachedOutlineTest`.

Profile first (JMH `stack` profiler or JFR) and work from the largest cost down. Candidates:

1. Cache each asteroid's rotated outline once per step and only when needed.
2. Compare squared distances to `outerRadius` before any outline work.
3. Reuse per-world buffers instead of new collections; remove finished objects in one pass that keeps the order.
4. In `Senses`, skip `atan2` where comparing cross and dot products gives the same sector.

- [ ] **Step 1:** Write `outlineFollowsEveryStep` (the cached outline equals one computed fresh, after 1, 2 and 100 steps and after a split) and `worldsDoNotShareBuffers` (8 worlds in parallel give the same hashes as one after the other).
- [ ] **Step 2:** For each change: apply it, run `./gradlew test --tests '*GoldenGamesTest' --tests '*CachedOutlineTest'`, run the benchmark, and note both numbers. Drop changes that gain less than the measured error, unless they simplify the code.
- [ ] **Step 3:** Commit each kept change on its own as `perf: ...` with before and after in the message.
- [ ] **Step 4:** Stop when the target is met and the profile shows no single large cost, or when three changes in a row gain nothing.

If a worthwhile change alters rounding and so the golden hashes, it may go in only before stage 4 is merged, with a new `RULES_VERSION`, and the pull request must say so.

### Task 4: Several cores

**Files:** Create `src/jmh/java/lu/unreal/asteroids/ParallelBenchmark.java`. Modify `docs/benchmarks/game.md`.

- [ ] **Step 1:** Measure `brain` games with 1, 2, 4 and (cores - 1) threads, one world each.
- [ ] **Step 2:** If (cores - 1) threads give less than 60% of perfect scaling, find out whether allocation or shared data is the cause and fix it as in Task 3.
- [ ] **Step 3:** Record the results and commit `perf: measure games on several cores`.

### Task 5: Measure again after stages 4 and 5

- [ ] **Step 1:** Run both benchmarks on the merged stage and add the numbers to `docs/benchmarks/game.md`.
- [ ] **Step 2:** After stage 4, also record the time per generation, taken from a 60-second training run. After stage 5, measure it with the window open and closed.
- [ ] **Step 3:** If games are more than 10% slower than after Task 4, or the window costs more than 15% of training speed, find the cause and fix it before the next stage starts.
- [ ] **Step 4:** Commit `docs: update benchmark results after stage N`.
