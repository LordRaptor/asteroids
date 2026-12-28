# Armoured asteroids

Most of the good players in the training experiments stood still in the centre and shot at everything around them. Armoured asteroids make that fail: they enter during a level, fly at where the ship is at that moment and take 600 damage. The basic weapon does 80 per second, so it needs 7.5 seconds of hits. In that time the asteroid flies 750 units, and its way to the centre is 450 to 780.

This was measured before the [limit of shots in flight](shot-limit.md), which has newer numbers.

## Standing still

Measured on 2026-12-27 with rules version 3: 300 games of at most 3 minutes with one ship, with seeds that were not used to choose the values. The evolved players were trained without armoured asteroids. Average points, with the standard error:

| Player | Without | With | Lost its ship, with | of those to armour |
|---|---|---|---|---|
| script that stands still and leads its targets | 17,966 ± 483 | 2,894 ± 44 | 100% | 94% |
| `SpinAndFirePlayer` | 1,436 ± 101 | 269 ± 10 | 100% | 73% |
| evolved, 301 (one hour) | 19,724 ± 445 | 5,130 ± 259 | 99% | 86% |
| evolved, 302 (one hour) | 19,126 ± 497 | 3,824 ± 202 | 99% | 86% |
| evolved, the 7 good ones of seeds 201 to 208 | 19,437 to 20,350 | 2,771 to 4,358 | 99 to 100% | 91 to 96% |
| the first script, but steps aside 3 seconds ahead | 17,966 ± 483 | 15,343 ± 478 | 55% | 2% |
| the same, 2 seconds ahead | 17,966 ± 483 | 15,422 ± 474 | 56% | 3% |
| the same, 1.5 seconds ahead | 17,966 ± 483 | 12,918 ± 488 | 68% | 33% |

The script that steps aside turns away from the line of an armoured asteroid, thrusts and stops again. It ignores all other asteroids, like the one that stands still, which loses its ship in 58% of the games without armoured asteroids. So an armoured one can be avoided with 2 seconds of warning. With less it becomes difficult.

## Choosing the values

100 games each with other seeds, and 50 points for an armoured asteroid. All variants with armoured asteroids from level 1 stop the script that stands still at about 2,000 to 3,000 points. They differ in how a player fares who steps aside 2 seconds ahead:

| Size | Values | Stands still | Steps aside 2 s ahead | of those games, lost to armour |
|---|---|---|---|---|
| | none | 17,926 | 17,926 | |
| **large** | **2 per level, after 15 and 45 seconds** | 2,993 | 16,718 | 1% |
| large | 1 per level, after 15 seconds | 3,040 | 16,795 | 0% |
| large | 3 per level, after 10, 30 and 50 seconds | 2,076 | 14,896 | 6% |
| large | the same with speed 130 instead of 100 | 1,927 | 11,367 | 15% |
| large | the same with speed 70 | 2,312 | 13,287 | 11% |
| large | the same with 900 hit points instead of 600 | 2,076 | 13,773 | 12% |
| large | the same with 400 hit points | 2,080 | 14,588 | 3% |
| large | 2 per level, after 10 and 30 seconds, from level 2 | 9,430 | 15,537 | 4% |
| huge | 2 per level, after 15 and 45 seconds | 3,004 | 11,856 | 18% |
| huge | 3 per level, after 10, 30 and 50 seconds | 2,085 | 8,043 | 23% |

- Large instead of huge, because a huge one is much harder to avoid and does not stop the turret any better. It also leaves fewer parts, which give points.
- From level 1, because otherwise standing still is enough for the first level.
- 75 points, as for a normal large asteroid, so that it is not worth waiting for one.

## Coming in from outside

Until rules version 3, an armoured asteroid appeared with its centre on an edge, half of it on the opposite side. Since version 4 it starts just outside and glides in over one edge, still straight at where the ship is when it enters. It comes over the nearer edges, because a longer way would give the ship more time to break it. Only for a ship close to a corner there is no such way, and it comes from a farther edge.

Measured on 2026-12-28 with the balance of that day, the same seeds before and after, one ship and at most 3 minutes. 300 games each, 200 for the other places. The last script is the one that stands still, but dodges everything:

| Player | Points before | after | Lost before | after | of those to armour before | after |
|---|---|---|---|---|---|---|
| stands still in the centre and leads its targets | 2,493 ± 55 | 2,527 ± 43 | 100% | 100% | 96% | 97% |
| the same at a random place | 2,563 ± 53 | 2,602 ± 59 | 100% | 100% | 98% | 96% |
| the same in the corner, at 20, 20 | 2,457 ± 47 | 3,283 ± 56 | 100% | 100% | 98% | 97% |
| `SpinAndFirePlayer` | 86 ± 6 | 90 ± 6 | 100% | 100% | 68% | 67% |
| steps aside of armour 2 seconds ahead | 17,827 ± 333 | 17,643 ± 354 | 24% | 26% | 3% | 0% |
| dodges everything | 18,273 ± 210 | 18,477 ± 201 | 7% | 7% | 5% | 0% |

In a corner a ship that stays lives 26 seconds instead of 19, because the way of the asteroid is longer. It is still always lost.

## Do networks avoid them when they can sense the armour?

Measured on 2026-12-28 with version 1.20.0 (commit 25d73a6), in which armoured asteroids still appeared inside the field: 8 runs with `--inputs toughness` (seeds 601 to 608, 800 million steps, everything else as usual). They are compared with the 8 runs with `basic` inputs and the [limit of shots in flight](shot-limit.md#training-with-it), from which only the inputs differ: 14 generations with `basic` inputs gave the same files in 1.18.0, 1.19.0 and 1.20.0, byte for byte.

**No.** The best player of not a single one of the 1,933 generations aims and also avoids armour, and neither those that aim nor those that spin avoid it more often than with `basic` inputs.

Best players of the last 10 generations, 200 games from level 1:

| | Run 607, the only one that aims | The other 7 | All 8 | `basic`, all 8 |
|---|---|---|---|---|
| Points | 6676 | 2443 to 3909 | 3524 | 4466 |
| Hit rate (28% is the one of spinners) | 59% | 27 to 29% | 32% | 40% |
| Aims ahead of a moving target (50% is chance) | 67% | 44 to 50% | 50% | 59% |
| Time a turn key is held | 27% | 31 to 100% | 73% | 78% |
| Armour on collision course avoided | 22% | 80 to 90% | 77% | 62% |
| Games ended by armour | 47% | 20 to 28% | 26% | 35% |

Best so far, by the 10 test games, from any generation: 4534 points and 33% hits, with `basic` 4790 and 41%.

The best players of all generations, 40 games each, those that aim and those that spin apart:

| | Aim: armour avoided | Games ended by armour | Spin, after generation 30: armour avoided | Games ended by armour |
|---|---|---|---|---|
| `toughness` | 22% | 53% | 84% | 26% |
| `basic` | 24% | 61% | 84% | 26% |

- Nearly all generations that aim with `toughness` are from run 607. So the first row says little about aimers in general.
- 1 run of 8 aims at the end, with `basic` 3 of 8. That can easily be chance.
- Run 602 spins, but some of its players hit a bit better than chance. The one of generation 132, its best so far, hits with 33%, aims ahead in 59% and avoids 85% of the armour in the 200 games. The run lost that again.
- Worth watching with version 1.20.0: generations 178 and 362 of run 607. They fly, aim and collect pickups, and avoid 40 and 43% of the armour in 40 games.

## Not checked

- Whether evolution learns to step aside, when this was written. Later and longer runs learned to keep moving, but nearly never to aim at the same time: see [training settings](training.md) and [players that do both](shot-limit.md#players-that-aim-and-avoid-armour). In one short trial (seed 301, 8 minutes on 2 threads, 120 generations, basic inputs) it had not: the best player got 3,458 points in the evaluation and there was no clear progress after generation 17. Without armoured asteroids, the same seed had 19,542 after 5 minutes. Those networks could not sense the armour, and the basic inputs don't say either which asteroid is on course for the ship.
- How people do. The scripts react at exactly the stated time, and only to armour.
- Late levels on their own. At level 11 and later, armoured asteroids are twice as fast.
