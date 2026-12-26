# How fast games run

The goal: at least 1,000 seconds of game time per second on one core, including the network.

The goal is met about twelve times over. It was already met about ten times before any tuning, so it says little. A better one for later stages: at least 10,000 on this computer.

## One thread

Steps per second, median of 4 runs with the lowest and highest in brackets. 60 steps are one second of game time.

| Benchmark | Before tuning | Now | Change, by pairs of runs | Game seconds per second now | Bytes per step, before and now |
|---|---|---|---|---|---|
| `brain`: whole games with a network | 599,000 [589,000 to 627,000] | 717,000 [698,000 to 724,000] | +19% [+13% to +22%] | 11,900 | 280, 201 |
| `spinAndFire`: whole games without a network | 927,000 [913,000 to 945,000] | 933,000 [891,000 to 969,000] | 0% [-2% to +4%] | 15,600 | 210, 215 |
| `crowded`: level 9, always shielded, no network | 1,076,000 [1,062,000 to 1,144,000] | 1,020,000 [1,014,000 to 1,032,000] | -5% [-11% to -3%] | 17,000 | 166, 230 |
| `sensesOnly`: reads of the senses in level 9 | 460,000 [445,000 to 480,000] | 668,000 [648,000 to 696,000] | +45% [+44% to +46%] | | 64, 0 |

**These numbers were measured under load.** Other programs kept the processor 82% to 100% busy. Old and new code took turns, so the changes can be trusted more than the absolute numbers, which should be higher on an idle computer. The bytes per step do not depend on the load.

`crowded` lost speed because the ship's sine and cosine are now computed at every turn, and there nobody asks for them. No real player is always shielded.

## Several threads

Not measured yet: with other programs on all cores, the result would say nothing. `ParallelBenchmark` is ready and plays with 1, 2, 4 and 7 threads. It should run when the computer is idle, at the latest after stage 4. The processor has only 4 real cores, so 7 threads cannot be 7 times as fast.

## What was tried

Every change was compared with the code before it in 6 pairs of runs, in steps per second of CPU time, so that interruptions by other programs count less. All of them leave the golden games unchanged, bit by bit.

| Change | `brain` | Decision |
|---|---|---|
| Find the sectors an asteroid covers without `atan2` and `asin` | +12% [+5% to +23%] | Kept |
| Remember the sine and cosine of the ship's angle | +5% [+3% to +13%] | Kept, also removes all allocation from the senses |
| Remove finished shots in one pass, without an iterator | -3% to 0% on top of both | Dropped, though it saves about 29 bytes per step |
| The same, and compute where an asteroid's step began only once per step | 0% on top of both | Dropped |
| Skip shots that are too far away horizontally first | +2% [-4% to +3%], `crowded` -11% [-12% to -1%] | Dropped, measured in 4 pairs of wall-clock runs with rules version 1 |

Two ideas of the plan were already part of the code: outlines are computed at most once per step, and distances are compared before outlines.

A profile of `brain` with both changes, taken under load with rules version 1, no longer shows a single large cost:

- moving shots and finding what they hit: 38%
- senses: 25%
- the network: 21%, roughly 0.4 µs per tick
- ship against asteroids, including the way a fast ship took: 5%

## Where

Measured on 2026-12-26:

- Intel Core i7-7700, 3.6 GHz, 4 cores with 8 threads
- Windows 10, Oracle JDK 25.0.2 with its default settings, JMH 1.37
- Before tuning: commit 7ab3907. Now: commit 795fe24. Rules version 3, with the balance values of `Worlds.RULES`

## Repeat it

```
./gradlew jmh -PjmhInclude=GameBenchmark
./gradlew jmh -PjmhInclude=ParallelBenchmark
```

Each takes about a minute. The table above comes from the same benchmark, but with one JVM per run and the runs of the old and the new jar (`./gradlew jmhJar`) taking turns:

```
java -jar <jar> GameBenchmark -f 1 -wi 3 -i 3 -w 1s -r 1s -prof gc
```
