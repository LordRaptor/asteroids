# Asteroids

The classic game, and a neural network that learns to play it. You need Java 25.

```bash
./gradlew run                       # play
./gradlew run --args=1024x768       # play in a window of another size
./gradlew installDist               # build start scripts in build/install/asteroids/bin
```

[CLAUDE.md](CLAUDE.md) explains the build, including the token that Gradle needs for the Omnius library.

## Train players

[Omnius](https://github.com/LordRaptor/omnius) evolves the players: the best of each generation have children, and those play the next one.

Choose *New training* in the start menu. While it runs, the window shows the best player of the newest generation at work, its network and the progress of the run. *Older*, *Newer* and the history show earlier players, all in the same test game; *Latest* goes back to the newest. You can close the window at any time: *Continue training* opens the run again, and only the unfinished generation is repeated.

### Without a window

```
asteroids --train NAME [--seed N] [--population N] [--games N] [--generations N] [--minutes N] [--threads N] [--runs-dir PATH]
asteroids --evaluate NAME [--runs-dir PATH]
```

`--train` starts a run, or continues it if it exists. Stop it with Ctrl+C; the unfinished generation is repeated when you continue. One processor core stays free unless you set `--threads`.

| Column | Meaning |
|---|---|
| best fitness, average fitness | Points plus seconds survived in the training games. Every generation gets new games, so these values go up and down with luck. |
| test score | The points of the generation's best player in 10 games that are always the same. Compare players by this one. |

`--evaluate` compares the best player of a run with a simple script that spins and fires, in 100 new games. In the 10 test games it would look better than it is, because they choose it.

A run keeps the balance values from `balance.json` that it was started with, also when the file changes.

Runs are saved after every generation in `.asteroids/runs` in your home directory, or where `--runs-dir` says (also for the window: `asteroids --runs-dir PATH`). The best player of every generation is kept.
