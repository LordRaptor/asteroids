# Rewarding the hit rate

With `--hit-rate-power X`, the hit rate counts in the fitness of training games. Nothing else changes: test scores, the best player so far and `--evaluate` still use points, and start levels rise by the same rule. For all training games of a player together:

    hit rate = hits / (shots + 10 for each game)
    fitness  = average points × hit rate ^ X + average seconds

`0` switches it off, which is the usual value. `1` is what the offline comparison recommends. In 8 trainings with it, [one learned to aim and kept it](#training-with-it).

A hit is a single shot that reached an asteroid. Every shot of a volley counts on its own and disappears when it hits, so no weapon can have more hits than shots. Shots that are still flying at the end of a level or game count as misses. Points for pickups are multiplied like all others.

## Offline comparison

Measured on 2026-12-27 with rules version 3, on players that were trained without the reward. The networks are the best players of single generations of the run `slow-604` (basic inputs, 150 players, 5 games of at most 3 minutes). Each played the same 500 games from level 1. "Turret" is a script that stands still and leads its targets, "stepper" is the same script but steps aside from armoured asteroids. "47, sparing" is generation 47 that may fire only once per second.

| Player | Points | Seconds | Shots | Hit rate | Ship lost | Fitness, X = 0 | X = 0.5 | X = 1 | X = 2 |
|---|---|---|---|---|---|---|---|---|---|
| 42, aims | 6,531 | 52 | 218 | 53.5% | 94% | 6,583 | 4,727 | 3,403 | 1,782 |
| 47, aims | 6,331 | 52 | 224 | 50.7% | 92% | 6,383 | 4,472 | 3,145 | 1,578 |
| 57, aims | 6,197 | 51 | 215 | 51.9% | 91% | 6,248 | 4,417 | 3,133 | 1,595 |
| 45, restless | 5,305 | 117 | 477 | 23.5% | 59% | 5,422 | 2,662 | 1,338 | 399 |
| 185, restless | 7,000 | 130 | 594 | 21.6% | 46% | 7,130 | 3,357 | 1,618 | 448 |
| 191, restless | 5,421 | 100 | 467 | 21.8% | 68% | 5,521 | 2,599 | 1,253 | 347 |
| Turret | 2,935 | 20 | 82 | 62.7% | 100% | 2,955 | 2,215 | 1,663 | 942 |
| Stepper | 15,110 | 117 | 473 | 53.7% | 56% | 15,227 | 11,075 | 8,066 | 4,303 |
| 47, sparing | 886 | 26 | 27 | 83.3% | 100% | 911 | 720 | 571 | 364 |

A generation compares averages of 5 games. How often the first player has the higher fitness then:

| Players | X = 0 | X = 0.5 | X = 1 | X = 2 |
|---|---|---|---|---|
| 47 (aims) against 191 (restless) | 58% | 83% | 97% | 100% |
| 47 (aims) against 45 (restless) | 59% | 84% | 98% | 100% |
| Turret against 191 (restless) | 10% | 38% | 78% | 100% |
| Turret against 185 (restless, more than twice its points) | 0% | 8% | 54% | 100% |
| Stepper against turret | 100% | 100% | 100% | 100% |

## Why in proportion

- With X = 1, players that aim already win nearly always. Squaring adds little to that.
- Squaring makes deaths unimportant. The turret, which always dies after 20 seconds, then beats both restless players it was compared with, even the one with more than twice its points.
- A player that learns to avoid armoured asteroids probably aims worse at first. If it goes from 50% to 40% hits, it needs 25% more points to be as good as before with X = 1, but 56% more with X = 2.

## Other choices

- **Extra misses:** without them, the sparing player has a fitness of 765 instead of 571 with X = 1. 20 instead of 10 cost it more (461), but also all players of the first generations, which fire about 50 shots per game.
- **All games together, not each game on its own:** both gave the same results within 2%, except for players with few shots. There, single lucky games count more: 196 instead of 161 for the best player of generation 0.
- **Seconds are not multiplied:** in three first generations, 28 to 49 of 150 players hit nothing in 5 games. They still differ by the time they survive, as without the reward. With a lower limit for the factor instead (0.25 + 0.75 × hit rate), 47 beats 191 in only 83%.

## Training with it

Measured on 2026-12-28: 8 runs with `--hit-rate-power 1` (seeds 601 to 608, version 1.17.0, commit 4ed2ac1) against the 8 runs with [slowdown](ship-slowdown.md) and the same seeds in [training settings](training.md). Only the reward differs: 800 million steps, `basic` inputs, start levels that don't rise, and **no limit of shots in flight**. The measurements are the same as there. The computer that trained them restarted when the first four runs were at about 30%. They went on from their last saved generation, which by design gives the same results as without the interruption.

**One run of 8 learned to fly, aim and collect pickups together, and kept it.** The others play as without the reward.

Best players of the last 10 generations, 200 games from level 1:

| | Run 606 | The other 7 | All 8 | Without the reward, all 8 |
|---|---|---|---|---|
| Points | 8904 | 5093 | 5569 | 5238 |
| Hit rate | 56% | 23 to 24% | 28% | 23% |
| Aims ahead of a moving target (50% is chance) | 79% | 48 to 51% | 53% | 48% |
| Time a turn key is held | 25% | 92 to 100% | 88% | 87% |
| Armour on collision course avoided | 21% | 82 to 87% | 76% | 84% |
| Ship lost to armour, of all games | 50% | 10 to 26% | 24% | 19% |
| Pickups taken / imaginary ones | 0.99 / 0.36 | 0.44 to 1.16 / 0.45 to 0.75 | 0.79 / 0.56 | 0.85 / 0.54 |

Best so far, by the 10 test games, from any generation: 6171 points and 27% hits with the reward, 5740 and 26% without. In run 606 that is generation 256, with 10168 points and 56% hits.

| Points for each seed, 601 to 608 | |
|---|---|
| with the reward, last 10 generations | 5278, 4585, 5025, 5298, 5402, 8904, 4727, 5338 |
| without, last 10 generations | 5748, 4683, 5161, 6133, 4838, 5102, 5257, 4983 |

- **Whether the reward was the reason is open.** Only 3 of 8 seeds have more points with it. Without it, one run of 8 also aimed for a while, but lost it again. One run that keeps it can be chance.
- **Most players spin.** Seven runs hold a turn key nearly all the time while they fire, so they hit and aim no better than chance.
- **No player both aims and avoids armour.** Run 606 leaves the way of armour much less often than those that spin.

### Run 606

It starts with players that stand still. From about generation 24 on, they lead moving targets. By generation 60 they also fly: in the end at 62 units per second on average, at rest for 17% of the time, with about 7 stops per game. After generation 30, the best player of every generation hits with at least 40%. They lose the ship in 91% of the games, after 60 seconds on average, mostly to armour.

Generations worth watching, 40 games each. They were picked from many, so their usual points are probably lower. They need version 1.17.0 (commit 4ed2ac1), because later versions have other rules and another format:

| Generation | Points | Hit rate | Armour avoided | Pickups taken / imaginary | |
|---|---|---|---|---|---|
| 60 | 11466 | 57% | 13% | 1.4 / 0.5 | already flies and aims |
| 217 | 14856 | 51% | 29% | 2.4 / 0.5 | nearly the most points |
| 220 | 8043 | 56% | 42% | 1.4 / 0.3 | flies faster, loses only 15% of its games to armour |

## Together with the limit of shots in flight

With both, 4 of 8 runs aim at the end, and one had players that also avoid armour: see [there](shot-limit.md#training-with-the-limit-and-the-hit-rate-reward).

## Not checked

- More seeds, to see whether the reward makes runs like 606 more frequent.
