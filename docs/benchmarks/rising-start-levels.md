# Rising start levels

With `--rising-levels on`, the best player of each generation plays 10 more games from the highest start level, with other seeds in every generation. If it masters at least 5 of them, the level rises by one. It masters a game if it clears the level or survives until the time limit, but not if the game ends after 20 seconds without a hit.

## Does the level rise with skill?

Measured on 2026-12-27 with rules version 3 including the points for pickups: two runs with seeds 301 and 302, `DANGER` inputs, 150 players, 5 games of at most 3 minutes, 11 minutes on one thread each.

| Run | Generations | Highest start level | Reached in generation |
|---|---|---|---|
| 301 | 47 | 6 | 9, 16, 31, 32, 33 |
| 302 | 50 | 6 | 2, 8, 21, 22, 40 |

Up to 5 of the best players of each quarter of a run then played 40 evaluation games from level 1 and 40 from level 6. Average points, and the share of games in which they mastered the level:

| Run | Quarter | From level 1 | From level 6 |
|---|---|---|---|
| 301 | first | 3,573 (20%) | 906 (0%) |
| | second | 5,648 (45%) | 2,221 (1%) |
| | third | 7,079 (71%) | 5,547 (9%) |
| | last | 7,055 (77%) | 7,464 (16%) |
| 302 | first | 3,679 (32%) | 961 (1%) |
| | second | 5,305 (55%) | 4,395 (8%) |
| | third | 6,582 (69%) | 4,616 (5%) |
| | last | 6,434 (62%) | 5,103 (6%) |

So the level rose while the players became better, and it stopped where they master few games. Some luck is left, because there is a new attempt in every generation.

Standing still does not raise it. In 1000 games each from levels 1, 2 and 3, the script that stands still and leads its targets mastered less than 0.5%, and never more than 1 of the 10 games of a generation at level 1. `SpinAndFirePlayer` also mastered less than 0.5%, and a player that does nothing none.

The 10 games take 0.2 seconds of the 13 to 14 seconds of a generation on one thread, which is 1.4%.

### The first rule

At first, the level rose once the best players of two generations in a row had mastered their last training game. With armoured asteroids and the rules before pickups gave points, it rose to 22 in 102 generations although the players did not get better: their test scores, from level 1 and from the highest start level, both averaged about 5,000 in the last 20 generations. The best of 150 players is often one that was lucky in the game that decides. That is why other games decide now.

## Stagnation

Omnius stops species whose best score has not improved for 30 generations. If later levels gave fewer points, a rise could make good species look as if they had stopped improving. This short trial checked that, still with the first rule for rises. It is not a comparison of how well players learn: there was only one seed for each case.

Measured on 2026-12-27: 25 minutes per run on one thread, 150 players, 5 games of at most 3 minutes. The rules were version 3 **before pickups gave points**, so later runs have higher scores. The runs without armoured asteroids used the basic inputs and seed 302, those with them the `DANGER` inputs and seed 301.

### Does fitness fall after a rise?

Average fitness of all players, mean of the 5 generations before and after each rise:

| Run | Rises | Fitness after a rise |
|---|---|---|
| without armoured asteroids | to level 8 in 236 generations | rose or stayed the same up to level 5, then fell by 19%, 5% and 22% |
| with armoured asteroids | to level 22 in 102 generations | rose up to level 9, then between 14% less and 28% more |

### Are more species stopped?

The share of all species, summed over the generations, that had reached the limit of 30:

| Run | Rising | Always from level 1 |
|---|---|---|
| without armoured asteroids | 0.6% (236 generations) | 0.3% (137 generations) |
| with armoured asteroids | 0.4% (102 generations) | 0.5% (108 generations) |

That is one species in about 15 to 25 generations, with and without rising levels. So the limit stays at 30 for all runs. Switching it off did not help either: the test scores of the last 20 generations were 19,811 instead of 19,058, and 5,396 instead of 5,278.

## Not checked

- Whether runs with rising levels have better players than runs without, beyond four seeds. With those, no benefit was seen: see [training settings](training.md). Before that, with the first rule and one seed each, the test score from level 1 was lower in the last 20 generations: 5,278 instead of 7,837 with armoured asteroids and 19,058 instead of 20,146 without, which can be chance.
- Stagnation with the current rule. The level rises more slowly now, so there is less reason for species to be stopped.
