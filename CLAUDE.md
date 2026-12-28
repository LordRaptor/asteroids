# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Run

```bash
./gradlew build                          # Compile, test, build the distribution zip
./gradlew test --tests '*WorldTest'      # Run one test class
./gradlew run                            # Run the game, 1280x900 inside the frame
./gradlew run --args=1024x768            # Run with another window size
./gradlew run --args="--train test --minutes 1 --runs-dir build/runs"   # Train without a window
./gradlew jmh -PjmhInclude=GameBenchmark  # Measure speed on one thread, about a minute
./gradlew updateGoldenGames              # Record seeded games again, after raising RULES_VERSION
```

Java 25, with all compiler warnings treated as errors. The zip in `build/distributions` contains start scripts. Tests use JUnit Jupiter and run without a display.

Omnius (`omniusVersion` in `gradle.properties`) comes from GitHub Packages, which needs a token even for public packages: `packagesToken` in `~/.gradle/gradle.properties`, or the environment variable `PACKAGES_TOKEN`. To use a local checkout instead, add `-PlocalOmnius=<absolute path to omnius>`.

## Commits and releases

Commits must follow Conventional Commits; pull requests are checked. Every push to `master` runs semantic-release, which releases by itself when there is a `feat`, `fix`, `perf` or breaking commit. Never set the version by hand. Use merge commits, not squash merges. `package.json` holds only the release tooling.

## Architecture

**Entry point:** `lu.unreal.asteroids.Asteroids` opens `ui.GameWindow` with the start menu if `WindowOptions` understands the arguments: an optional `WIDTHxHEIGHT` and `--runs-dir PATH`. All others go to `training.TrainCommand`, which must not load any window class.

**World (`world`):** `World` holds one game and advances by exactly 1/60 s with `step(Controls)`. It has no clock, window, threads or mutable statics, so many worlds can run in parallel. The same seed and controls always give the same game with the same rules; raise `World.RULES_VERSION` when a change to the code changes that outcome, but not for a new balance value. Random numbers come only from `SeededRandom.derived`, and sine, cosine and the like from `StrictMath`. The playfield is always 1280x900 units and wraps at its edges: compare positions with `Field.deltaX` and `deltaY`, but those of asteroids as seen by a player with `Asteroid.wayX`, `wayY` and `visible()`.

**Entering asteroids** (armoured ones and those of survival, but not those at the start) begin just outside the playfield and glide in over one edge. Until one is completely inside, `Asteroid.enteringX` or `enteringY` is true, its position is not wrapped, and nothing of it exists on the opposite side: `EntryCollisions` counts only contacts inside the playfield, and `Senses` and `WorldPainter` show it only where it really is. `Asteroid.startOutside` refuses every way in that is too slow or reaches over a second edge; if extreme rules leave no way, the asteroid appears on the edge. Parts of a broken one enter too.

**Balance:** tune fire rates, damage, drop chances, points, speeds, asteroids and levels in `src/main/resources/balance.json`. It is loaded once into an immutable `Rules`, which every world gets; `new World(seed, extraShips)` uses these standard rules. `Rules` checks every value and names the key if one is wrong. Drop shares are relative to each other, and ammunition must be a multiple of the shots in a volley. `ship.slowdownHalfLifeSeconds` is the time in which a ship without thrust loses half of its speed; 0 switches that off. The reasons for its value are in `docs/benchmarks/ship-slowdown.md`. Tests never check the numbers in the file: they use `Worlds.RULES` or `Worlds.rulesWith("ship.thrust = 90")`, so changing the balance breaks none. A new key makes rules that were stored earlier unreadable, unless `Rules` lets the whole group be missing, as it does with armoured asteroids: runs started before those existed go on without them.

**Shots in flight:** `maxShotsInFlight` limits them for each weapon, 0 is no limit. A `Weapon` counts only its own shots, so whoever removes a shot from a world while its weapon stays in use must call `Shot.gone()`. Only whole volleys are fired. `Weapon.ready()` ignores the limit, because it is an input of released sets. Every weapon pickup must stay better than the basic weapon: `docs/benchmarks/shot-limit.md` has the measurements.

**Armoured asteroids** make it dangerous to stay in one place: they enter during a level, over an edge at a safe distance, and fly straight at where the ship is at that moment. With the basic weapon, a ship that stays can't break one in time. Keep both when tuning, and keep them avoidable: `docs/benchmarks/armoured-asteroids.md` has the measurements. A network senses the armour only with the inputs `toughness`.

**Survival:** `World.survival` starts a game without levels (`GameMode`): asteroids enter at a steady rate, whatever the field looks like, and armoured ones at the times of a level but without end. The values are under `survival` in `balance.json`. Time gives points in the game itself (`pointsPerSecond`), so training, test scores, the best player and `Evaluation` need no score of their own. Keep the order of players that `docs/benchmarks/survival.md` measured: whoever dodges and shoots lives longer than whoever only dodges, and the better the aim, the longer. The size of the entering asteroids decides that: large ones break into so many parts that a poor aim shortens life. `TrainingGame` has no limit without a hit there, and `RunSettings` refuses rising start levels.

**Speed:** changes that only make the game faster must not change any seeded game. `GoldenGamesTest` compares 110 games bit by bit with `src/test/resources/golden`, which has balance values of its own. Results and rejected ideas are in `docs/benchmarks/game.md`.

**Players (`player`):** a `Player` turns the state of a world into `Controls` before each step. `Senses` turns a world into the inputs of a network, those of the `InputSet` that is stored with the run and chosen with `--inputs` or under *Advanced*; released sets must never change (so `danger` still assumes that the ship keeps its speed, which is only an approximation since it slows down by itself), `BrainPlayer` plays with an Omnius genome, `SpinAndFirePlayer` is the scripted yardstick, and `ui.KeyboardPlayer` is the person at the keyboard. `world` and `player` must not use AWT, Swing or `ui`.

**Training (`training`):** `TrainingRun` trains one generation per call with Omnius and saves it; `TrainingService` does that in the background and tells a `TrainingListener`; `TrainCommand` is the command line. Everything it can do is in classes that the window uses too, such as `TrainingLimit` and `Evaluation`; only reading arguments and printing belong into the command. Results must not depend on the number of threads or on closing and continuing a run, so every game gets its seed from `Seeds`, and scores are added in a fixed order. `TrainingGame` is the only place that creates worlds for training, tests and replays, and all of them have the mode and last as long as the `RunSettings` say. In runs with `risingStartLevels`, `StartLevels` says at which levels training games start; the best player of a generation plays `StartLevels.GAMES` other games to decide whether they rise, because its training games were also its luckiest. The start level changes only after a finished generation and is saved in `trainer.json`, because the history can be lost. Test games and `Evaluation` always start at level 1, and "best so far" means those games. `Evaluation` also scores after 3 minutes for every run, because longer games give more points. `HitRateReward` can make the hit rate count in the fitness of training games, and only there: test games, `Evaluation` and "best so far" use points, and start levels rise by the same rule. It is off by default, and wherever fitness is shown with it on, the label must say that it is not points; `docs/benchmarks/hit-rate-reward.md` has the reasons for the formula. Values of evolution that experiments change belong into `Evolution`, which is stored with the run, so that a changed default leaves old runs as they are. `Selection` holds those that say how the best players are chosen: extra games for the best, the same games in every generation, and survivors per species. After extra games, `Selection.useAllGames` keeps everybody else below the best of the players that had them, so record, replay and Omnius agree on the best player. Get the seeds of training games from `RunSettings.trainingSeed`, never from `Seeds.training`, which knows nothing of the same games. `RunFolder` owns the files of a run and describes their format. It reads only its own format; raise `RunFolder.FORMAT` when the files change, and older runs are refused without changing them. A save must leave files that can be opened after every single step. Use `--runs-dir` or `@TempDir` for trials, never the owner's `~/.asteroids`. This package must not use AWT, Swing or `ui`.

**Window (`ui`):** `GameWindow` is only the frame, and `AppIcon` draws its icon, with a simpler picture below 32 pixels. `Screens` shows one screen at a time and works without a display, so that tests can use it. `PlayPanel` runs a game: a Swing timer asks `StepClock` how many steps are due, plays them and repaints. Everything happens on Swing's thread, so painting never sees a half-finished step; no other thread may touch a visible world. `WorldPainter` scales the playfield to the panel and keeps its shape. It shows the points for destroyed asteroids from `World.recentAsteroidPoints()`, which keeps only the newest few, so that long games need no more memory; `setSpeed` makes points last equally long to the eye at every replay speed. `TextMenu` is the list of entries shared by the start menu, pause and game over; it ignores Space on purpose, because players still hold the fire key when the game ends.

**Training window (`ui.training`):** `TrainingScreen` shows a run that a `TrainingService` trains. The training only sends messages with `invokeLater` and never waits for the display; opening, creating, listing and closing runs goes through `Background`, never on Swing's thread. `ReplayChoice` decides which player is shown, without any Swing: the newest one in its first training game, or one from the history in `Seeds.test(0)`. `ReplayPanel` plays it with the rules of the run. `ProgressChart` and `HistoryPanel` must stay quick with thousands of generations. A history can have gaps, so a position in a list is not the number of a generation. `OptionsPanel` holds what is rarely needed. Everything the command line can do must also work in the window; the README has the table, so extend both together. `Session` keeps the folder, the number of threads and whether points for asteroids are shown (also for `PlayPanel`) until the program ends. `Look` holds the colours, `Problems` the error messages. Tests paint panels into images with `Records.paint` and use `FakeTraining` instead of a real run.

## Key Packages

| Package | Purpose |
|---|---|
| `world/` | Rules and state: Rules, World, GameMode, Ship, Asteroid, Shot, Pickup, Weapon, Level, Field |
| `player/` | Who controls the ship: Player, Senses, InputSet, BrainPlayer, SpinAndFirePlayer |
| `training/` | Evolving players: TrainingRun, TrainingService, RunFolder, TrainingGame, TrainCommand |
| `ui/` | GameWindow, Screens, MenuPanel, PlayPanel, WorldPainter, KeyboardPlayer, StepClock |
| `ui/training/` | TrainingScreen, NewTrainingPanel, RunListPanel, ReplayPanel, ProgressChart, HistoryPanel, OptionsPanel, Session |
