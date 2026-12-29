# Asteroids

The classic game, and a neural network that learns to play it.

## Play

1. Install Java 25.
2. Download `asteroids-<version>.zip` from the [latest release](https://github.com/LordRaptor/asteroids/releases/latest) and unpack it.
3. In the unpacked folder, start `bin\asteroids.bat` on Windows, or `bin/asteroids` on Linux and macOS.

Keep moving: the brown asteroids with thick armour take 30 hits of the basic weapon, and they come in over an edge, flying straight at the place where your ship is. Step aside. The armour gets thinner with every hit.

Aim: only 4 shots of the basic weapon can fly at once. A miss blocks the next shot until it disappears, a hit frees it at once. Other weapons allow more.

Your ship slows down by itself while you don't thrust, and comes to rest after a few seconds.

*Play survival* in the start menu is another game: there are no levels and only one ship, and new asteroids keep coming. Destroy them, or the field fills up. Every second gives points, much more than most hits.

Some asteroids leave a weapon or a shield behind. Fly over it to take it. That also gives points.

The points for a destroyed asteroid appear where it was. To hide them, pause with Escape and choose *Asteroid points*. This lasts until you close the game, and also counts for replays.

To choose the size of the window, add it: `bin/asteroids 1024x768`.

## Build from source

You need Java 25 here too.

```bash
./gradlew run                       # play
./gradlew run --args=1024x768       # play in a window of another size
./gradlew installDist               # build start scripts in build/install/asteroids/bin
```

[CLAUDE.md](CLAUDE.md) explains the build, including the token that Gradle needs for the Omnius library.

## Train players

[Omnius](https://github.com/LordRaptor/omnius) evolves the players: the best of each generation have children, and those play the next one.

Choose *New training* in the start menu. While it runs, the window shows the best player of the newest generation at work, its network and the progress of the run. *Older*, *Newer* and the history show earlier players, all in the same test game; *Latest* goes back to the newest. You can close the window at any time: *Continue training* opens the run again, and only the unfinished generation is repeated.

*−* and *+* (or the keys - and +) change the speed of the replay up to 16 times. *Options* has what you rarely need: limits after which training pauses, how much of the computer it uses, whether the replay shows the points for destroyed asteroids, and a test that compares a player with a simple script.

### Start from a player

A new training can start from a player of another one instead of random networks. Select a generation in the *History* of a training and press *Start new training from generation…*. This closes the open training, which you can continue later. The form for the new training then shows where it starts from, and *Remove* goes back to random networks. All settings can be others than before, and the rules are those of today. [start-from-player.md](docs/benchmarks/start-from-player.md) has the results of 8 such trainings and the best players to watch.

Trainings of some older versions can't be opened any more, but their players can still be used if the version was 1.13 or later: choose *Continue training*, select the training and press *Players…*. It is only read and never changes.

The first generation has one exact copy of the player. The others are copies with the random changes that children always get, so many of them can still do what it can, but usually not as well. The new training keeps the player, so you can delete the other one.

The new training senses what the player senses, unless you choose other inputs. The player at first plays exactly as before with them, and evolution can then connect the new ones. A player that already uses inputs of `danger` or `toughness` can't go without them.

### Without a window

You never need the command line. It is there for scripts and computers without a display.

```
asteroids --train NAME [--seed N] [--population N] [--games N] [--generations N] [--minutes N] [--threads N] [--runs-dir PATH]
                       [--start-connections N] [--add-node P] [--add-connection P] [--weight-nudge X] [--game-minutes N]
                       [--rising-levels on|off] [--inputs basic|danger|toughness] [--hit-rate-power X]
                       [--extra-games-for N] [--same-games on|off] [--survivors N] [--mode levels|survival]
                       [--from RUN [--from-generation N]]
asteroids --evaluate NAME [--runs-dir PATH]
```

`--train` starts a run, or continues it if it exists. Stop it with Ctrl+C; the unfinished generation is repeated when you continue. One processor core stays free unless you set `--threads`.

| Column | Meaning |
|---|---|
| best fitness, average fitness | Points plus seconds survived in the training games. With `--hit-rate-power` the hit rate counts too, and fitness can't be compared with points. Every generation gets new games, unless `--same-games` is on, so these values go up and down with luck. With `--extra-games-for`, the best fitness is the average of all games of the best player, also its extra ones, and the average fitness is still that of the games that everybody plays. |
| test score | The points of the generation's best player in 10 games that are always the same and start at level 1. Compare players by this one. |
| start level, score from there | Only with `--rising-levels on`: the highest level at which training games of the generation started, and the average points of its best player in 10 more games from that level. Every generation gets other games, so this value goes up and down with luck. |

`--evaluate` compares the best player of a run with a simple script that spins and fires, in 100 new games. In the 10 test games it would look better than it is, because they choose it. The games are scored after 3 minutes, so that players of all runs with the same mode can be compared, and also after the length of the run's own games if that is another one. Fitness and test scores always belong to the length of the run's own games, so don't compare them between runs of different lengths.

`--start-connections`, `--add-node`, `--add-connection` and `--weight-nudge` say how the networks of a new run start and grow. `--start-connections` is the number of connections from inputs to outputs that each of the first networks has: random ones, different in each network. `all` connects every input to every output, and `none` is 0. `--add-node` and `--add-connection` are the probabilities, from 0 to 1, that a child gets a new node or a new connection. `--weight-nudge` is how far a child's weights usually move from those of its parents, from 0 to 5; weights are between -5 and 5.

With `--mode survival`, all games of a new run are survival games. An asteroid enters every few seconds and armoured ones now and then, until the ship is lost. There is no pause and no limit without a hit: the field itself ends the game of a player who only dodges. Every second gives points, so scores mostly say how long a player lived, and hits are a bonus. `--rising-levels on` can't be used with it. Scores of the two modes can't be compared. The usual value is `levels`. [survival.md](docs/benchmarks/survival.md) explains the rules.

`--from` starts a new run from [a player](#start-from-a-player) of another one. It takes the name of a run in the same folder, or the path of the folder of any run, also of one from an older version since 1.13. `--from-generation` chooses the player; without it, it is the one with the highest test score. `--start-connections` can't be used with it, because the first networks have the connections of the player.

`--game-minutes` is the longest time of a game in training, tests and replays, from 1 to 60. With levels, the usual 3 minutes end many games of good players, and longer games then give more points. Each generation also takes longer. Games with levels also end after 20 seconds without a hit. Survival games usually have a limit of 15 minutes, which is only there to stop a player that never loses its ship. A run keeps all these settings.

With `--rising-levels on`, a new run also trains at later levels. At first all training games start at level 1. After each generation, its best player plays 10 more games from the highest start level, which count for nothing else. If it masters at least 5 of them, the highest start level rises by one. It masters a game if it clears the first level of the game or survives until the time limit; a game that ends after 20 seconds without a hit does not count. The training games of each player are then spread from level 1 up to the highest start level, so it needs at least 2 `--games`. Fitness usually changes when the level rises, because the games are different. The test score, the best player so far and `--evaluate` still use games from level 1, so they say little about later levels. The usual value is `off`.

`--hit-rate-power` rewards aiming, in training only. The fitness of a new run is then the points, multiplied by the hit rate to this power, plus the seconds survived. `0` is off and the usual value, `1` counts the hit rate in proportion and is a good start, `2` squares it, and `3` is the highest. 10 misses are added for each game, so that a few lucky shots are no high hit rate. Test scores, the best player so far and `--evaluate` stay plain points. In survival games it multiplies the points for time too. The window calls this fitness *Fitness × hits*. [hit-rate-reward.md](docs/benchmarks/hit-rate-reward.md) compares the values.

Every player plays only a few training games, and usually new ones in every generation. So the best score is partly luck, and good players can be lost. Three settings of a new run change that:

- `--extra-games-for N` lets the N players with the highest fitness of each generation play 10 more games, the same for all of them. Then the fitness of all their games together counts, and the best player of the generation is always one of them. `10` is a good value to try, and the generation then has 100 more games. `0` is off and the usual value. [selection.md](docs/benchmarks/selection.md) compares this and the next two options.
- `--same-games on` lets every generation play the training games of the first one, and the same extra games. So a player that goes on unchanged gets the same points in them again, as long as the start level stays. But players then adapt to these few games, which the test score shows, because its games are others. In 8 trainings the best fitness almost never fell, but players were no better in other games. With `--games 20` they adapted much less, but were no better than usual either. The usual value is `off`.
- `--survivors N` says how many of the best players of each species go on unchanged, from 0 to 10. The usual value is 1. They take the places of children, and a species usually has only about 15 of 150 players, so a large number leaves few children and slows learning. Species with fewer than 6 players keep none. At the start of a training almost every player can be a species of its own, so nobody survives there.

`--inputs` says what the networks of a new run sense. A run keeps its inputs, because its networks would not understand others:

| Inputs | What the networks sense |
|---|---|
| `basic` (usual) | 28 values: the nearest asteroids all around, the ship itself and the nearest pickup |
| `danger` | The same, and where the next collision comes from and how soon if the ship keeps its speed |
| `toughness` | The same as `basic`, and how much armour the nearest asteroids have left, all around and the nearest of all: 0 without armour, 1 with all of it, and never below 0.2 while there is some |

Versions with a limit for shots in flight can't continue runs from before it. The input *weapon ready* tells only whether the cooldown is over, not whether the limit allows a shot.

A run keeps the balance values from `balance.json` that it was started with, also when the file changes. So points of runs with different values, for example with and without armoured asteroids, can't be compared. A run whose balance values another version of the game can't read, because some are missing or new, can only be continued with the version that started it. The same is true if a version stores runs in another format. A new run can still [start from their players](#start-from-a-player), if the version was 1.13 or later and not newer than yours.

| Command line | In the window |
|---|---|
| `WIDTHxHEIGHT` | Change the size of the window |
| `--runs-dir` | *New training* or *Continue training*, *Other folder…*; until the game is closed |
| `--train` with a new name | *New training* |
| `--train` with an existing name | *Continue training* |
| `--seed`, `--population`, `--games` | Fields of *New training* |
| `--start-connections`, `--add-node`, `--add-connection`, `--weight-nudge`, `--game-minutes`, `--rising-levels`, `--hit-rate-power`, `--extra-games-for`, `--same-games`, `--survivors` | *New training*, *Advanced* |
| `--mode` | *New training*, *Game* |
| `--inputs` | *New training*, *Advanced*, *What the networks sense* |
| `--from`, `--from-generation` | *History*, *Start new training from generation…*; for runs that are not open: *Continue training*, *Players…* |
| `--generations`, `--minutes` | *Options*, *Pause by itself* |
| `--threads` | *Options*, *Use of the computer*; also while training runs, up to the number of processor cores |
| `--evaluate` | *Options*, *Test a player*; also for any generation |
| Printed: scores of each generation | Chart and history; fitness of the best, species and seconds in *Options*, *This run* |
| Printed: start level and score from there | History; *Options*, *This run*. The level of the next games is in the status line |
| Printed: folder and settings of the run | *Options*, *This run* |
| Printed: warnings | Above the status line |

Runs are saved after every generation in `.asteroids/runs` in your home directory, or where `--runs-dir` says (also for the window: `asteroids --runs-dir PATH`). The best player of every generation is kept.

## Prototype: learning with PPO

This is an experiment and not part of the released program. Instead of evolving networks, it trains a single one with PPO, which learns from every decision and not only from whole games:

```bash
./gradlew ppo --args="--train first --threads 4"   # start or continue a training
./gradlew ppo --args="--watch first"               # watch it, also while it trains
```

It sees the same as evolved players with the inputs `basic`, has the same controls, and is rewarded with the points of the game. It decides 15 times a second. Trainings are in the folder `ppo-runs`, unless `--runs-dir` says something else. They are saved every 200 rounds; Ctrl+C loses the rounds after that.

In the window, *Earlier* and *Later* or the arrow keys go through the snapshots of the training, which all play the same games. Up and down change the speed, Home and End go to the first and the last snapshot, and N starts the next game. Usually the player does what it finds best; *Draw actions as in training* also shows what it tries out.

`log.csv` in the folder of the training has a line for every round. The points per minute of play are the best sign of progress there. Without any arguments, the command lists all options.
