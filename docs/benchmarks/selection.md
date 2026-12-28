# Choosing the best players more carefully

Do extra games, the same games in every generation or more survivors make training steadier, and do players keep what they learned? The reason to ask was [run 602](shot-limit.md#players-that-aim-and-avoid-armour), which had players that aim and avoid armour, and lost them.

Measured on 2026-12-28 with version 1.22.0 (commit 2424e93): three groups of 8 runs, seeds 601 to 608, 800 million steps each, `basic` inputs, the limit of shots in flight and `--hit-rate-power 1`. Each group changes one option. They are compared with the 8 runs [without any of them](shot-limit.md#training-with-the-limit-and-the-hit-rate-reward) (version 1.19.0, commit c5b1c24): 14 generations of seed 601 with all options off gave the same files in both versions, byte for byte.

**None of the three brought back players that aim and avoid armour.** In 7,974 generations, no best player hits with 40%, aims ahead in 60% and avoids 60% of the armour in its 40 games. The usual runs had 12 such generations of 3,098, all in run 602.

- **`--extra-games-for 10` is the only one that looks useful.** Training is a little steadier, and 6 of 8 runs aim at the end instead of 4. That can still be chance.
- **`--same-games on` is not worth it.** The best fitness almost never falls any more, but players adapt to their 5 games. In other games, the best so far have a third fewer points, and those that aim avoid even less armour. [20 games instead of 5](#are-20-same-games-enough) fix most of that, but are no better than the usual ones.
- **`--survivors 3` changes nothing that can be seen.**

## Results

A run aims at the end if the best players of its last 10 generations hit with at least 40% and aim ahead in at least 60%. Chance is 50% for aiming ahead, and 28% is the hit rate of players that spin. 200 games from level 1, averages of all 8 runs:

| | Usual | Extra games for 10 | 3 survivors | Same games |
|---|---|---|---|---|
| Runs that aim at the end | 4 | 6 | 3 | 6 |
| Points, last 10 generations | 5178 | 6513 | 4886 | 4733 |
| Points, best so far | 6697 | 7206 | 5491 | 4362 |
| Hit rate, last 10 | 48% | 52% | 41% | 55% |
| Aims ahead, last 10 | 63% | 71% | 61% | 71% |
| Games ended by armour, last 10 | 47% | 46% | 36% | 57% |
| Armour on collision course avoided, last 10 | 46% | 41% | 63% | 24% |
| the same, only runs that aim at the end | 25% | 27% | 26% | 14% |
| Generations per run | 387 | 344 | 273 | 379 |

Players that spin avoid most armour and live longer, so a group with more of them has fewer generations and avoids more. That is why 3 survivors look good there.

Points of the last 10 generations for each seed, 601 to 608:

| | |
|---|---|
| usual | 3442, 5861, 2668, 5028, 2723, 10087, 5357, 6256 |
| extra games for 10 | 3350, 9127, 3395, 4008, 9534, 6346, 7954, 8390 |
| 3 survivors | 4077, 9706, 3701, 5524, 3411, 2967, 3655, 6048 |
| same games | 4499, 5816, 5182, 7976, 1713, 5486, 1894, 5298 |

Compared seed by seed, 5, 5 and 3 of 8 runs have more points than the usual ones. The differences are between 7100 fewer and 6800 more, so 8 runs can't show a small effect.

## Is it steadier?

How much the points of the best player change from one generation to the next, in the same 40 games, as a share of the average of the run. Players that spin change less, so runs that found aiming are counted apart:

| | Usual | Extra games for 10 | 3 survivors |
|---|---|---|---|
| Runs that found aiming | 22% (5 runs) | 18% (6) | 18% (3) |
| The others | 18% (3) | 16% (2) | 18% (5) |

- No group rises more steadily: from one tenth of a run to the next, points rise in 46 to 49 of 72 cases in all four.
- Runs that aim keep it with every setting: the best player aims in 97 to 100% of the generations after the first that did. Exceptions are 607 and 608 of the usual runs with 66%, 602 with extra games with 73%, and 603 with the same games with 96%.
- More survivors don't change the number of species. In every group it falls from 150 to between 44 and 70 in generation 5, and is 11 to 16 on average in the second half of a run.

## How lucky the best player of a generation is

Its fitness in the training games, compared with what its points, hit rate and seconds in 40 other games would give:

| Usual | Extra games for 10 | 3 survivors | Same games |
|---|---|---|---|
| 1.8 times | 1.4 times | 1.8 times | 2.8 times |

- Extra games do what they are for: they take away about half of the luck.
- With the same games, selection keeps whoever suits these 5 games. These runs can't say how much of that is a player that learned something about them, and how much is luck that is kept, because the same games never correct it. The best fitness fell in only 26 of 3027 generations, against 1532 of 3090 in the usual runs. The best player stays the same for up to 88 generations, and a run has only 18 to 39 different ones. So its curves look calm. But each time the best player changes, its points in other games jump by 15 to 24%, as much as usual.

## Are 20 same games enough?

With 5 games that never change, players adapt to these games. With enough of them, playing well there should mean playing well anywhere. So 8 more runs had `--same-games on --games 20` (seeds 601 to 608, 800 million steps, version 1.23.0, commit 09fc340, measured on 2026-12-28). The rules differ a little from the other groups: since rules version 4, armoured asteroids come in from outside.

**20 games fix most of the problem, but don't make better players than the usual new games.** At equal steps:

| | Usual, 5 new games | 5 same games | 20 same games |
|---|---|---|---|
| Fitness in training games, compared with other games | 1.8 times | 2.8 times | 1.6 times |
| Generations in which the best fitness fell | 1532 of 3090 | 26 of 3027 | 6 of 782 |
| Points, last 10 generations | 5178 | 4733 | 5472 |
| Points, best so far | 6697 | 4362 | 5279 |
| Runs that aim at the end | 4 | 6 | 5 |
| Armour avoided, only runs that aim at the end | 25% | 14% | 23% |
| Generations per run | 387 | 379 | 99 |

- **The players are as good in games in general as usual ones**, with a quarter of the generations. Seed by seed, the last 10 generations have more points than the usual runs in 4 of 8 and more than with 5 same games in 6 of 8. Neither is a clear difference.
- **The runs were still rising.** Averages of the last three tenths of the runs, in 40 other games: 4914, 5271 and 5534 points. Longer runs may get further.
- No best player aims and also avoids armour.
- Whether it helps that the games are the same is open: 20 new games in every generation would also leave less to luck, and were not tried.

## Worth watching

They need version 1.22.0 (commit 2424e93) or another one with the same format. 200 games each, picked from many. All four tap a turn key now and then, as a person would, and turn about a quarter of the time:

| Group | Run | Generation | Points | Hit rate | Pickups taken / imaginary | Armour avoided |
|---|---|---|---|---|---|---|
| extra games | 607 | 161 | 10926 | 62% | 1.8 / 0.8 | 38% |
| extra games | 608 | 178 | 9971 | 58% | 1.9 / 0.5 | 39% |
| extra games | 608 | 243 | 9247 | 60% | 1.3 / 0.6 | 28% |
| 3 survivors | 602 | 212 | 9990 | 62% | 1.4 / 0.7 | 23% |

Imaginary pickups are on the opposite side of the ship and show what chance collects. With the same games, runs 602 and 604 collect on purpose at the end, 1.3 and 2.0 against 0.1 and 0.2, but they stand still for half and 41% of the time, and 604 switches between left and right 36 times a second.

## Not checked

- Extra games for more than 10 players, or more than 10 extra games.
- Two of the options together.
- Whether more seeds confirm that extra games help to aim.
- Why aiming and avoiding armour don't stay together. Less luck alone is not enough. [They are lost again even when a training starts from such a player](start-from-player.md).
