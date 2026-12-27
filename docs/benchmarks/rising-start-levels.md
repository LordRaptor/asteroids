# Rising start levels

With `--rising-levels on`, the highest start level rises by one once the best players of two generations in a row have mastered it. Omnius stops species whose best score has not improved for 30 generations. If later levels gave fewer points, a rise could make good species look as if they had stopped improving. This short trial checked that. It is not a comparison of how well players learn: there was only one seed for each case.

Measured on 2026-12-27: 25 minutes per run on one thread, 150 players, 5 games of at most 3 minutes. The rules were version 3 **before pickups gave points**, so later runs have higher scores. The runs without armoured asteroids used the basic inputs and seed 302, those with them the `DANGER` inputs and seed 301.

## Does fitness fall after a rise?

Average fitness of all players, mean of the 5 generations before and after each rise:

| Run | Rises | Fitness after a rise |
|---|---|---|
| without armoured asteroids | to level 8 in 236 generations | rose or stayed the same up to level 5, then fell by 19%, 5% and 22% |
| with armoured asteroids | to level 22 in 102 generations | rose up to level 9, then between 14% less and 28% more |

## Are more species stopped?

The share of all species, summed over the generations, that had reached the limit of 30:

| Run | Rising | Always from level 1 |
|---|---|---|
| without armoured asteroids | 0.6% (236 generations) | 0.3% (137 generations) |
| with armoured asteroids | 0.4% (102 generations) | 0.5% (108 generations) |

That is one species in about 15 to 25 generations, with and without rising levels. So the limit stays at 30 for all runs. Switching it off did not help either: the test scores of the last 20 generations were 19,811 instead of 19,058, and 5,396 instead of 5,278.

## What else showed up

- With armoured asteroids, the start level rose to 22 although the players did not get better. Their test scores, from level 1 and from the highest start level, both averaged about 5,000 in the last 20 generations. One game decides whether the best of 150 players has mastered a level, and the best player is often one that was lucky in that game.
- In that run, the test score from level 1 was lower than without rising levels: 5,278 instead of 7,837 in the last 20 generations. Without armoured asteroids it was 19,058 instead of 20,146. With one seed each, both can be chance.

## Not checked

- Whether players of runs with rising levels become better at later levels, or in general. That needs several seeds and longer runs, with the current rules.
