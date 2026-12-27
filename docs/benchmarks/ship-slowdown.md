# Slowdown of the ship

Without thrust, the ship loses half of its speed in every `ship.slowdownHalfLifeSeconds` of `balance.json`, and comes to rest below 1 unit per second. With 0 it drifts forever, as it did before. While it thrusts, nothing slows it down, so thrust and top speed are the same as without.

## The game of 1979

From a disassembly of the arcade version (`ShipDecelerate`):

- It slows down only while the thrust button is not pressed.
- Every other frame, so 31.25 times per second, the speed loses 1/128 of itself. That halves it in **2.83 seconds**.
- The ship stops when less than about 1/63 of the top speed is left.
- It needs about 2 seconds of thrust to reach the top speed, the same as here.

## How far a ship drifts

Units until rest / seconds until it is nearly still (below 10 units per second) / seconds until rest. The playfield is 1280x900.

| Speed when the thrust ends | 2.83 s (1979) | **1.5 s (chosen)** | 1 s | 0.5 s |
|---|---|---|---|---|
| 100 | 403 / 9.4 / 18.8 | **213 / 5.0 / 10.0** | 142 / 3.3 / 6.7 | 71 / 1.7 / 3.3 |
| 200 | 811 / 12.2 / 21.6 | **429 / 6.5 / 11.5** | 285 / 4.3 / 7.7 | 142 / 2.2 / 3.8 |
| 400 | 1626 / 15.1 / 24.5 | **860 / 8.0 / 13.0** | 572 / 5.3 / 8.7 | 285 / 2.7 / 4.3 |
| 800 (top speed) | 3256 / 17.9 / 27.3 | **1722 / 9.5 / 14.5** | 1146 / 6.3 / 9.7 | 570 / 3.2 / 4.8 |

With the value of 1979, a ship at 200 units per second still drifts through most of the field, so it would hardly be easier to control. With 1 second it drifts less than a quarter of the width. That was the first choice, but it felt a bit too strong to the owner when playing, so it is 1.5 seconds now: a third of the width. At 0.5 seconds, evolved players lost much more in a first comparison with 100 other games: 9 to 42% of their points, while with 1 second they were between 2% better and 24% worse.

## Effect on players

Measured on 2026-12-27: 200 games with new seeds, one ship, at most 3 minutes, the same games for every value. This was before the change from 1 to 1.5 seconds, which was not measured on its own; it lies between the columns for 1 and 2.83 seconds. The scripts are those of [armoured asteroids](armoured-asteroids.md); the last also flies to pickups. The evolved players were trained for 800 million steps **without** slowdown, with `basic` inputs, and are the best by their test games. Average points with the standard error:

| Player | Without | 1 s | 2.83 s | Lost its ship, without | 1 s | to armour, without | 1 s |
|---|---|---|---|---|---|---|---|
| script that stands still | 2,958 ± 69 | 2,958 ± 69 | 2,958 ± 69 | 100% | 100% | 93% | 93% |
| steps aside 2 seconds ahead | 15,939 ± 572 | 16,359 ± 576 | 14,921 ± 572 | 54% | 51% | 2% | 3% |
| steps aside and collects pickups | 24,077 ± 636 | 22,860 ± 630 | 22,522 ± 651 | 23% | 24% | 1% | 1% |
| evolved, level1-601 | 5,868 ± 270 | 4,784 ± 258 | 5,587 ± 279 | 59% | 73% | 19% | 23% |
| evolved, level1-602 | 6,613 ± 254 | 5,906 ± 267 | 6,507 ± 250 | 49% | 58% | 7% | 14% |
| evolved, rising-601 | 6,580 ± 224 | 5,967 ± 225 | 5,833 ± 233 | 40% | 56% | 8% | 14% |
| evolved, rising-602 | 6,121 ± 219 | 5,539 ± 233 | 5,853 ± 223 | 45% | 55% | 10% | 21% |

- The scripts were not changed for the slowdown. Both that move can still get out of the way of armour, also when it flies at 200 units per second from level 1 (200 more games): 11,503 points without and 12,196 with 1 second for the one that steps aside, 18,744 and 18,855 for the collector.
- The evolved players lose 9 to 18% of their points and meet armour more often, because they drifted out of its way. They hit with 24% instead of 23%: slower flight alone does not make them aim.

## Training with it

Eight runs with 1.5 seconds did not end with better players than eight without. One learned to stop and aim, but not to avoid armoured asteroids, and lost it again: see [training settings](training.md).

## Not checked

- The value of 1.5 seconds with the scripts and players above.
