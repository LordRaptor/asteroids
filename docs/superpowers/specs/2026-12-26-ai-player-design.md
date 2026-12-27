# Asteroids with an evolving AI player: design

Status: approved by the owner on 2026-12-26

Items marked **(call)** were decided by Claude, not by the owner, and are open to change.

## Intent

The owner built this Asteroids game and the Omnius NEAT library. They want Omnius to evolve an AI that plays the
game, and they want to watch the players get better during training instead of only seeing a finished player.

## Goals

- The owner can still play the game with the keyboard.
- Training runs without a display, much faster than real time, on several cores.
- While training runs, the window shows the best player of a recent generation playing in real time.
- Training can be saved, closed and continued later.
- Each run keeps the best player of every generation, and the owner can watch any of them play, also after training.
- The same seed gives the same game, and each generation gets new seeds.
- The issues found while exploring the game are fixed (listed below).
- The project uses Gradle, Java 25, GitHub Actions and semantic-release.

## Non-goals

- Showing a whole generation on screen at once. The owner finds that cluttered.
- Other learning methods, online play, sound, or high-score tables.
- Pixel-identical looks or identical game feel compared with version 1.1.0.

## Failures to avoid

- Training and playing use different rules, so the AI learns another game.
- ArtificialLife, the other consumer of Omnius, breaks.
- Training results are lost through a crash or a locked file.
- The chart shows progress that is really just luck.

## Constraints

- Omnius needs Java 25. It has no callbacks: `Trainer.evolve` and `evolveTogether` run one generation per call.
- A sync program on the owner's machine sometimes locks files for a moment. Saving must retry.
- Pull requests are merged with regular merge commits, and their branches are deleted afterwards.
- Omnius may be changed if needed, only by adding to its public API. ArtificialLife's tests must pass against the
  changed library before that change is merged. Test its `origin/master` in a separate worktree: its local `master` is
  older and does not use Omnius yet.

## Approaches

1. **One standalone game world used by everything (picked).** The rules move out of `GameLoop` into a world with no
   clock, window or threads. Playing, training and replays share it. Classes are rewritten where that helps.
2. **Rewrite the simulation around flat arrays.** Probably fastest, but harder to read, and nothing shows yet that the
   speed is needed.
3. **A second, fast simulation only for training.** Leaves the game alone, but the two sets of rules drift apart.

The owner gave full freedom to rewrite the game as long as it stays playable. Claude picked 1 on that basis.

## Design

### Game world

- A world is created from a seed and advanced with `step(controls)`. Controls are turn (left, none, right), thrust and
  fire. One step is always 1/60 s of game time. **(call)**
- The world has no Swing, wall clock, static mutable state or threads. Many worlds can run in parallel.
- The same seed and controls always give the same game. The asteroids of level N depend only on the seed and N, not on
  how the player got there. Item drops use a separate random stream.
- The playfield is always 1280x900 units. The window scales it to fit, keeping its shape. The resolution argument on
  the command line sets the window size. **(call)**
- After game over, nothing changes any more.

### Fixes to the rules

- The game no longer restarts itself after game over.
- Starting asteroids move in all directions.
- Levels get harder. Level 1 starts with 4 large asteroids and no huge ones. Each level adds one large asteroid up to
  12, every third level adds a huge one up to 3, and starting speed rises by 10% per level up to double. **(call)**
- No asteroid starts within 200 units of the ship's starting point. **(call)**
- Collisions, shots and pickups work across the screen edges, matching what is drawn.
- Fast shots cannot skip over small asteroids. Ship speed is capped at 800 units/s. **(call)**
- The ship collides when its outline touches an asteroid's outline. This includes the way it took during a step, so a fast ship cannot skip over an asteroid either.
- Fire rates are measured in game time and do not depend on the step size.
- A Gatling shot does 12 damage instead of 5. Until now the pickup did less damage per second than the basic
  weapon. **(call)**
- The basic weapon fires 4 shots per second instead of 6.7. The owner found the old rate too high after playing.
- A destroyed asteroid drops a weapon in 4% of cases instead of 10%, and a shield in 3% instead of 5%. The owner always had a
  pickup weapon with the old rates.
- The shield of a pickup has no time limit. The owner found a temporary one useless. It lasts until the first impact, which
  destroys the asteroid. The details are Claude's: **(call)**
  - The asteroid leaves no parts and no pickup. The player gets its points, but it does not count as a shot that hit.
  - All asteroids that touch the ship in the same step are destroyed, and the shield is used up once.
  - The shield stays through a level change. A second one adds nothing.
  - The 3-second shield of a new ship only blocks. It destroys nothing and does not use up the other shield.
  - The held shield is a solid blue disc with a thick ring. The 3-second shield is a thin dashed ring that runs down like a
    clock.
- Releasing one turn key while holding the other turns the ship the other way.
- Minimising and restoring the window can no longer start a second game thread. Drawing never sees a half-finished step.
- Ship sizes, turn rate, thrust, lives and scores otherwise keep their current values.

### Balance

- Values that someone would tune, such as fire rates, drop chances and speeds, are in `balance.json` and not in the code. The
  owner asked for a config file in JSON. The numbers in this document are the starting values; the file is what counts.
- Tests check what a value does, with values of their own. No test pins the balance.
- A wrong or missing value stops the game at the start and names the key.
- Shapes, the step length, the size of the playfield and the way things are calculated stay in the code.

### Start menu

```
        ASTEROIDS

        Play
        New training
        Continue training
        Quit
```

- **Play** starts a normal game. Escape pauses, with a way back to the menu. Losing focus pauses too. Game over offers
  another game or the menu.
- **New training** asks for a name and offers a seed, population size (default 150) and games per player (default 5).
- **Continue training** lists saved runs with name, generation and date. Opening one shows its history and best players;
  training goes on when the user presses Start.

### Training

- Each player controls its own world. All players of a generation play the same 5 seeds, derived from the run's seed,
  the generation number and the game number. The next generation gets new ones.
- Training games give the player one ship, and end after 3 minutes of game time or after 20 seconds without hitting an
  asteroid. **(call)** The 3 minutes are only the default since longer games can be chosen for a run.
- Fitness is the average over the games of the points scored plus one point per second survived. **(call)**
- Players sense only what a human could see: asteroids by direction, distance and closing speed, their own motion,
  shield, weapon readiness and pickups. Directions are relative to the ship and take the screen edges into account. The
  exact inputs are left to the builder.
- Networks have no memory at first. **(call)**
- After each generation, its best player also plays 10 fixed test seeds that never appear in training. The chart shows
  this test score and the generation's average fitness. The best player so far is chosen by test score, not by Omnius's
  all-time best score, which can be a lucky one.
- Omnius's stagnation limits compare scores across generations, which new seeds make noisy. The builder raises them or
  adds a suitable option to Omnius.
- Training leaves one core free for the display. Omnius's `evolve` uses all cores, so the game uses `evolveTogether` with
  its own threads. Results do not depend on the number of threads.

### Watching

```
+------------------------------+------------------+
|                              | live network     |
|  best player of gen 42,      |                  |
|  playing in real time        +------------------+
|                              | score per gen    |
+------------------------------+------------------+
 training: gen 57 [Pause]  [< older] [newer >] [latest]
```

- Training never waits for the display. When a replay ends, the best player of the newest finished generation is next.
- A replay repeats the first training game of that player exactly, by running the world again from its seed.
- Stepping back shows earlier best players and stays there until "latest" is pressed.
- The network view is Omnius's Swing `GenomeView`. The chart is drawn by the game. **(call)**
- Pause takes effect when the running generation ends. Losing focus does not pause training.
- Replays run at 1, 2, 4, 8 or 16 times real time, chosen with buttons or the keys + and -. The speed stays for the next
  replays, but is not saved. It never changes the game itself; a computer that can't keep up shows it slower.

### Options

- Everything the command line can do also works in the window. The owner asked for it. The README has a table of both.
- Rarely used things are behind "Options" in the training window, and training works without opening it: **(call)**
  - Training pauses by itself after a number of generations or minutes.
  - The number of games played at the same time can change while training runs.
  - The best player so far, or the selected generation, plays 100 new games against the simple script. The window shows both
    average scores, the factor and the hit rates. This runs beside the training, can be cancelled and doesn't change the run.
  - The folder, the settings and the numbers of a generation that neither the chart nor the history shows.
- Another folder for the runs can be chosen when a training is created or continued. It is used until the program ends. **(call)**

### History of best players

```
 Run "first try"                       sort: generation
   gen    test score    avg fitness    network
   57     8400          3100           9 nodes, 31 links   [Watch]
   56     7900          2950           9 nodes, 30 links   [Watch]
   ...
   0      150           60             0 nodes, 24 links   [Watch]
```

- Lists the best player of every generation, during training or later in a stopped run. It can be sorted by generation
  or test score, and the best player so far is marked. Clicking a point in the chart selects that generation. **(call)**
- "Watch" runs the player's network in a new game; no game session is stored. From the history, all players play the
  same test field, so they can be compared. The live view keeps showing each player's first training game. **(call)**
- A family tree was considered and dropped by the owner in favour of this history.

### Saving

- A run is a folder under `.asteroids/runs` in the user's home directory. It holds the Omnius trainer state, the run's
  settings, and for every generation the best player and its scores. **(call)**
- It is saved automatically after every generation, and no generation is ever dropped from the history. Files are replaced in one move, the previous save is kept as a
  backup, and a locked file is retried. If saving still fails, the window says so and training goes on.
- Closing the window abandons the unfinished generation, which is repeated on continue. If more generations are lost because
  saving fails, the window says so for 4 seconds before it closes. Closing it again skips that. **(call)**
- A continued run gives the same results as one that was never interrupted, on the same machine, Java and game version.
- A run stores the balance values it was created with and keeps using them, also for replays, when `balance.json` changes.
- Saves also record a version number of the code that plays the game. If that has changed, continuing is allowed after a
  warning that old replays may differ.

### Speed

- A benchmark is written before any tuning, and its results are kept in `docs/benchmarks`.
- Known candidates: position copies in the shot-asteroid loop, rebuilding asteroid outlines for every test, and
  collections created on every step.
- Target: at least 1,000 seconds of game time per second on one core, including the network. This is an unmeasured
  estimate; the builder reports the baseline and adjusts the target if it turns out wrong. **(call)**

### Build and releases

- Gradle and Java 25 replace Maven. The setup follows ArtificialLife and Omnius: build and test on pull requests, a
  Conventional Commits check, and semantic-release on `master`.
- "GitLab actions" in the request is read as GitHub Actions, because the repository is on GitHub. **(call)**
- Stage 1 first tags the last commit before this work as `v1.1.0` (no tag exists yet), so versions continue from there.
  Without it, semantic-release would start at 1.0.0. Releases attach a zip with start scripts.
- Omnius comes from GitHub Packages with a fixed version. The `localOmnius` property uses a local checkout instead, as
  in ArtificialLife. **(call)**
- `CLAUDE.md` is added to the repository and corrected.

## Stages

Each stage is at least one pull request and leaves a playable game.

1. Gradle, Java 25, GitHub Actions, releases
2. Standalone seeded world, rule fixes, start menu with Play
3. Benchmark and speed
4. Training with saving and continuing, startable from the command line without a window
5. Training window with replay, network, chart and history, and the training menu entries

The work is done by an agent team using worktrees and pull requests. The owner asked for one teammate dedicated to
benchmarking and performance. That teammate owns the benchmark and stage 3, and measures again after stages 4 and 5 so
that later work does not undo the gains. Speed changes must not change the outcome of a seeded game. **(call)**

## How we know it works

- Automated tests cover each rule fix, identical games from identical seeds, identical training on one and several
  threads, and identical results after save and continue.
- A simple scripted player that spins and holds fire is the yardstick. With default settings and
  at most one hour of training on the owner's machine, an evolved player must reach at least 1.5 times its average score
  in 100 games that neither training nor the choice of the best player has used. The 10 test games would flatter it,
  because they choose it. The measured result is reported either way. **(call)** If evolution settles on spinning and firing, fitness gets an accuracy term.
- The owner can play a full game and watch a run improve.

## Left to the builder

Class structure, exact network inputs, NEAT settings, visual details, file formats inside a run folder, and whether
Omnius needs any addition at all.
