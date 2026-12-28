# Survival mode

A game without levels, for training and for people. It should reward what makes a good player: dodging, and aiming well enough to keep the field clear.

## Rules

- 4 small asteroids at the start, then one more every 2.5 seconds, however many there are. They come in over an edge, at least 250 units from the ship, in a random direction. Until rules version 3 they appeared on the edge at once; see [below](#coming-in-from-outside).
- Armoured asteroids enter at the times of a level, after 15 seconds and then every 30, but without end. Pickups work as in levels, but stay until they are taken, because no new level clears them.
- One ship. There is no end of a level and no pause.
- Every second gives 300 points. Hits and pickups give the usual points on top.
- Training games end after 15 minutes at the latest. They don't end after 20 seconds without a hit.

The points for time are part of the game, so training, test scores, the best player and `--evaluate` need no second score.

## Method

Measured on 2026-12-28 with rules version 3 and the limits of shots in flight. All scripts fire the weapon they have; none collects pickups unless stated. The scripts that dodge look 2.2 seconds ahead and fly where nothing hits them, all equally well. When nothing is near, they do nothing, spin and fire, or aim at the target that is reached soonest. They act on what they saw 0.1 or 0.2 seconds ago, and allow for the turns they have ordered since. The aiming error is the standard deviation of an angle that changes twice a second.

An earlier version of the scripts did not allow for those turns. It overshot by about 23 degrees whatever its aiming error was, and shooting then seemed useless for all but perfect players. The comparisons below were made again after that, except where stated.

## Result

60 games each (100 for the first three and the networks), with seeds that were not used to choose the values, and a limit of 15 minutes. "Points" are thousands. "Time" is its share of the points.

| Script, delay 0.1 s | Seconds | 10% / 50% / 90% of games | Points | Time | Hit rate | Reached 15 minutes |
|---|---|---|---|---|---|---|
| spins and fires, never moves | 19 ± 0.3 | 15 / 21 / 22 | 5.7 | 100% | 13% | 0% |
| stands still and aims without error or delay | 21 ± 0.1 | 19 / 21 / 22 | 7.6 | 81% | 58% | 0% |
| only dodges | 220 ± 5 | 154 / 215 / 298 | 66 | 100% | | 0% |
| dodges and sprays | 309 ± 30 | 110 / 235 / 853 | 141 | 66% | 60% | 5% |
| dodges and aims, error 30 degrees | 367 ± 31 | 115 / 325 / 820 | 173 | 64% | 63% | 8% |
| error 16 degrees | 354 ± 36 | 88 / 272 / 900 | 173 | 62% | 61% | 13% |
| error 8 degrees | 395 ± 40 | 77 / 263 / 900 | 200 | 59% | 62% | 22% |
| error 4 degrees | 552 ± 43 | 118 / 534 / 900 | 291 | 57% | 63% | 37% |
| error 0 | 708 ± 40 | 196 / 900 / 900 | 383 | 56% | 64% | 70% |
| best network of the run hits-601, trained with levels | 84 ± 4 | 46 / 76 / 146 | 31 | 82% | 35% | 0% |
| best network of the run level1-601, trained with levels | 76 ± 3 | 50 / 78 / 109 | 26 | 86% | 33% | 0% |

| Script, delay 0.2 s | Seconds | Points |
|---|---|---|
| only dodges | 157 ± 5 | 47 |
| dodges and sprays | 188 ± 17 | 77 |
| dodges and aims, error 30 degrees | 196 ± 16 | 82 |
| error 16 degrees | 231 ± 24 | 103 |
| error 8 degrees | 235 ± 24 | 107 |
| error 4 degrees | 306 ± 31 | 149 |
| error 0 | 345 ± 33 | 172 |

- The whole way from only dodging to precise aim is clear. Neighbouring rows differ by about their error, so single steps are not proven.
- Hit rates are nearly the same, because a crowded field is hard to miss. A better aim shows in the time, and in how empty the field stays.
- Collecting pickups pays: with 0.1 s delay and an error of 4 degrees, 782 ± 40 seconds instead of 496 ± 53 (40 games).
- With a limit of an hour, 10 games each: the script without error lost in 5 of them, the one that collects in 9, and the one that only dodges in all, after 274 seconds at most.

### Coming in from outside

Since rules version 4, asteroids start just outside the playfield and glide in over one edge. Of the two parts of the random speed, the larger one leads inwards, and very slow ones are drawn again, so that all of them come in soon. That makes them 7% faster on average (45 instead of 42 units per second). The first ones of a game are still on the edge from the start.

The order of the scripts is the same. Measured on 2026-12-28 with the same seeds before and after, 120 games each of at most 10 minutes, delay 0.1 s, average seconds:

| Script | Before | After |
|---|---|---|
| only dodges | 226 ± 6 | 221 ± 6 |
| dodges and sprays | 298 ± 14 | 277 ± 15 |
| dodges and aims, error 16 degrees | 346 ± 19 | 358 ± 17 |
| error 4 degrees | 461 ± 18 | 458 ± 19 |
| error 0 | 490 ± 17 | 485 ± 16 |

## Choosing the rules

**Size of the asteroids.** 40 games of at most 10 minutes, delay 0.1 s, average seconds:

| Entering | Only dodges | Sprays | Error 16 degrees | Error 4 degrees | Error 0 |
|---|---|---|---|---|---|
| large, every 10 s | 246 | 203 | 215 | 361 | 370 |
| large, every 7 s | 194 | 166 | 189 | 236 | 290 |
| medium, every 5 s | 245 | 238 | 297 | 421 | 480 |
| small, every 2 s | 202 | 255 | 324 | 460 | 469 |
| **small, every 2.5 s** (50 games) | 226 | 338 | 362 | 470 | 506 |
| small, every 4th large, every 2.5 s | 186 | 173 | 165 | 266 | 313 |
| small, every 4th medium, every 2.5 s | 204 | 227 | 285 | 382 | 437 |

A large asteroid breaks into 14 parts before nothing is left, so whoever shoots badly makes the field worse. With large ones, and with 0.2 s delay also with medium ones, a poor aim lives shorter than no shooting at all, so evolution would first have to get worse. Small ones break only once. Every 4th medium keeps the slope but makes it weaker, for one more rule. It was left out, because broken armoured asteroids already bring medium ones.

**Tiny asteroids** (one per second) were only tried with the earlier scripts. Shooting paid there too, but they are hard to see for a person.

**Steady rate.** It is enough: the field of a player who only dodges fills up until it ends the game. A rate that rises by half every minute, starting with one per 4 seconds, was tried with the earlier scripts and no delay. It shortened the games of the precise script to 363 seconds and left dodging at 230, against 579 and 196 with one per 2 seconds. So it narrows the gap that matters.

**Rate.** One per 2 seconds has a similar slope to one per 2.5. The slower one leaves a person more time in the first minute.

**Counting mass.** Letting asteroids enter only while there is less than some amount of them was not measured. It would keep the field from filling up, and that is what ends the game of a player who only dodges.

**Points for time.** 300 per second make time the larger part of the points for every script. With 500, the script with an error of 16 degrees had about 2.2 times the points of only dodging, with 300 it has 2.6 times.

**No limit without a hit.** Levels need the 20 seconds because the last small asteroids are hard to hit and nothing else happens. Here new ones keep coming, and a ship that rests is lost after 21 seconds anyway.

**Limit of 15 minutes.** It is only a safety net, because long games belong to good players.

**Rising start levels** are refused in survival games, on the command line and in the window. The reward for the hit rate can be used. It then multiplies the points for time too, so a player that never hits gets nearly nothing for dodging.

## Luck

How long a game lasts depends much on luck: the standard deviation is 25% of the average for dodging and 43 to 78% for the scripts that shoot. If one player is 20% better than another in points, this is how often it has the higher average (drawn from the measured games of each script that dodges and shoots, both delays):

| Games per player | Better one wins |
|---|---|
| 5 | 62 to 72% |
| 10 | 66 to 81% |
| 20 | 72 to 89% |

So 5 games don't tell two such players apart. Evolution does not need to be right each time, but more games are worth trying in long runs.

## Speed

One thread. A ship that can't be lost spins and fires for 15 minutes:

| Minute | Asteroids | Step | Senses, basic | Senses, danger |
|---|---|---|---|---|
| 1 | 33 | 0.9 µs | 2.3 µs | 2.8 µs |
| 3 | 78 | 2.6 µs | 5.2 µs | 6.7 µs |
| 5 | 110 | 4.3 µs | 7.5 µs | 9.4 µs |
| 15 | 106 | 7.1 µs | 8.3 µs | 10.5 µs |

Without firing there are 394 asteroids after 15 minutes, and a step takes 2.8 µs and the senses 27 to 34 µs. Real games never get there: the most in any game with these rules was 155. So there is no limit on the number of asteroids. Games with levels are as fast as before (0.45 µs per step, 0.76 in level 9; both within 3% of the version before). A training with levels gave the same files, byte for byte.

## Trial trainings

Four trainings of 8 minutes on one thread, with the usual settings (150 players, 5 games each) and `--mode survival`. The best network of each run played 100 new games:

| Run | Generations | Seconds | Points | Hit rate | Turning | Thrust | Moving | Near misses per minute |
|---|---|---|---|---|---|---|---|---|
| basic inputs, seed 701 | 70 | 70 ± 3 | 23 | 30% | 75% | 41% | 88% | 9.9 |
| basic inputs, seed 702 | 86 | 74 ± 3 | 25 | 32% | 97% | 54% | 96% | 12.9 |
| danger inputs, seed 701 | 35 | 189 ± 12 | 75 | 54% | 30% | 3% | 35% | 10.1 |
| danger inputs, seed 702 | 42 | 180 ± 10 | 72 | 54% | 37% | 8% | 79% | 11.4 |
| script that only dodges, 0.1 s delay | | 220 ± 5 | 66 | | 10% | 8% | 60% | 3.8 |

"Turning", "thrust" and "moving" are shares of the time; moving means faster than 20 units per second. A near miss: within a second, the ship would have been hit or nearly hit on its course, and then no longer.

- With the basic inputs, networks still turn most of the time and spray. They are no better than those trained with levels.
- With the danger inputs, they live two and a half times as long and turn for only a third of the time. The newest network of seed 701 turned for 7%, that of seed 702 for 67%.
- This does not prove that they aim. Their fields are crowded, and a script that sprays while it dodges hits 60% there. They live shorter than the script that only dodges.
- They were not compared with networks trained as long with the danger inputs and levels, so the difference may come from the inputs alone.

**Time.** A generation took 2 seconds at the start. After 8 minutes it was 7 to 9 seconds with the basic inputs and 20 to 31 with the danger inputs, because better players play longer. None of the 800 games measured with trained networks reached 15 minutes, so a longer limit would cost nothing yet. If every game reached it, a generation would take many minutes on one thread; then the number of games and the limit are worth another look.

## Training with it

Measured on 2026-12-28: 8 runs with `--mode survival` (version 1.19.0, commit c5b1c24), 800 million steps each and everything else as usual: 4 with the `basic` inputs and 4 with the `danger` inputs, both with seeds 701 to 704. The players were measured as in [training settings](training.md), in the same 200 survival games that nothing else uses.

**No run learned to aim.** With the `danger` inputs, they learned to dodge and live two and a half times as long.

Best players of the last 10 generations:

| | Basic 701 | 702 | 703 | 704 | Danger 701 | 702 | 703 | 704 |
|---|---|---|---|---|---|---|---|---|
| Seconds | 80 | 87 | 88 | 77 | 221 | 177 | 215 | 262 |
| Aims ahead of a moving target (50% is chance) | 47% | 50% | 49% | 49% | 47% | 46% | 47% | 40% |
| Hit rate | 36% | 38% | 37% | 35% | 52% | 53% | 51% | 56% |
| Time a turn key is held | 97% | 100% | 96% | 98% | 8% | 52% | 7% | 69% |
| Slower than 20 units per second | 5% | 5% | 4% | 5% | 55% | 14% | 55% | 3% |
| Armour on collision course avoided | 72% | 75% | 78% | 74% | 87% | 89% | 88% | 87% |
| Games ended by armour | 45% | 41% | 40% | 49% | 34% | 19% | 33% | 22% |
| Pickups taken / imaginary ones | 1.0 / 0.3 | 1.4 / 0.3 | 0.3 / 0.3 | 0.7 / 0.2 | 2.8 / 1.6 | 3.7 / 2.8 | 2.3 / 1.4 | 14.7 / 13.3 |
| Generations in all | 270 | 293 | 279 | 289 | 119 | 152 | 161 | 138 |

Best so far, by the 10 test games, from any generation: 93, 77, 75 and 78 seconds with the basic inputs, 233, 271, 251 and 310 with the danger inputs. They aim ahead in 42 to 50%.

For comparison, the scripts above with 0.1 s delay: only dodging 220 seconds, dodging and spraying 309, dodging and aiming with an error of 8 degrees 395.

- **The hit rate proves nothing here**, because a crowded field is hard to miss.
- **Basic inputs: they spin.** Nearly all of the late players hold the same turn key nearly without a break. They live about as long as the networks above that were trained with levels. Only in run 702 does the time still rise slowly in the second half.
- **Danger inputs: they dodge.** Runs 701 and 703 rest for more than half of the time and hardly turn: they move out of the way and shoot in whatever direction they face. Runs 702 and 704 fly a lot. On average they live as long as the script that only dodges.
- **Danger 704 is the best run.** It flies at 140 units per second on average. Its shots are nearer to where the target is than to where it will be in 60% of the cases, so it seems to point at targets without allowing for their movement. That was not looked at closer.
- **Pickups:** with the danger inputs, most are taken by flying around much, because imaginary ones are met nearly as often.

### Compared with levels

The two inputs can't be compared with each other here to judge the mode: `danger` works out the next collision for the network. The runs with levels in which [3 of 8 learned to aim](shot-limit.md#training-with-it) had the `basic` inputs. So **only the 4 basic runs of survival can be compared with them, and none of these learned to aim**. With so few runs, that difference can easily be chance (49% in Fisher's test). There are no runs with levels, the limit of shots and the danger inputs.

### Generations worth watching

40 games each. They were picked from many, so they usually live shorter. They need version 1.19.0 (commit c5b1c24) or a later one with the same format.

| Run | Generation | Seconds | |
|---|---|---|---|
| danger 704 | 94 | 407 | flies fast nearly all the time, turns both ways |
| danger 702 | 104 | 308 | the same, but slower |
| danger 703 | 159 | 257 | rests, and moves only to dodge |
| basic 701 | 212 | 106 | spins, but collects pickups on purpose |

## Not checked

- Whether networks learn to aim in runs longer than 800 million steps.
- How people do. The scripts only stand in for them.
- Training with levels and the danger inputs for comparison.
- More games per player, `--hit-rate-power` and other settings of evolution in this mode.
- Whether pickups that are never cleared become a problem in very long games. At the end of the measured games, 11 to 22 lay around on average.
