# Rewarding the hit rate

With `--hit-rate-power X`, the hit rate counts in the fitness of training games. Nothing else changes: test scores, the best player so far and `--evaluate` still use points, and start levels rise by the same rule. For all training games of a player together:

    hit rate = hits / (shots + 10 for each game)
    fitness  = average points × hit rate ^ X + average seconds

`0` switches it off, which is the usual value. `1` is what this comparison recommends.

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

## Not checked

- Whether networks learn to aim with it, and keep it. That needs several long runs with and without the reward.
- Whether they learn to avoid armoured asteroids less often than without it.
