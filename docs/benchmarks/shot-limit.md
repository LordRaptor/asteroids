# Limit of shots in flight

Each weapon has `maxShotsInFlight` in `balance.json`: how many of its shots can fly at once. A miss blocks the next shot until it disappears, a hit frees it at once. The game of 1979 allowed 4. `0` means no limit, which is how the game was before.

Networks turned nearly all the time and shot in all directions, with a hit rate that is chance (23%). Nothing made a miss costly.

## Rules

- **Whole volleys only.** A volley waits until all its shots fit. So its pattern is always complete, and ammunition is used only for shots that were fired. A limit below the size of a volley is refused.
- **Every weapon counts only its own shots.** After a pickup, also of the same weapon, when ammunition runs out, and with a new ship, the first shot is free at once. The old shots fly on.
- **Holding the fire key** fires in the step in which a shot is free and the cooldown is over.
- **The input "weapon ready" is unchanged:** it tells only whether the cooldown is over. While the limit blocks, it says 1 although the ship can't fire. The input sets are released, so a better input needs a new set.

## Values

| Weapon | Limit | Full fire rate while shots fly at most | Other changes |
|---|---|---|---|
| basic | 4 | 1.0 s (300 units) | |
| double | 16 (8 volleys) | 1.2 s (360 units) | |
| gatling | 20 | 1.5 s (450 units) | |
| spread | 10 (2 volleys) | 1.2 s (360 units) | cooldown 0.75 → 0.6 s, damage 10 → 25, shot time 0.75 → 1.5 s |

Spread was changed because taking it was a disadvantage already before the limit: with it, a script that aims got 126 points in 5 seconds instead of 639 with the basic weapon.

## Method

Measured on 2026-12-28 with scripts, 300 games for each number, with other seeds than those used to choose the values. "Before" has no limits and the old spread. The standard error is 1 to 6% of the points, more for values below 300. The scripts:

- **sprays:** `SpinAndFirePlayer`.
- **aims:** stands still, leads its targets and fires only when a shot should hit.
- **aims and steps aside:** the same, and leaves the way of armoured asteroids 2 seconds ahead.

The scripts for armoured asteroids in the other documents also fire while they turn to a target. They are called "fires always" here.

## Each weapon

Points in the first 5 and 30 seconds with one pickup and its real ammunition, by a ship that can't be lost. The basic weapon follows when the ammunition is used up:

| Weapon | Level | Sprays, before | after | Aims, before | after |
|---|---|---|---|---|---|
| basic | 1 | 4 / 713 | 2 / 332 | 639 / 4237 | 565 / 3697 |
| double | 1 | 62 / 1134 | 29 / 735 | 1396 / 5027 | 1281 / 4640 |
| gatling | 1 | 15 / 976 | 9 / 585 | 1133 / 4874 | 1115 / 4610 |
| spread | 1 | 5 / 358 | 96 / 988 | 126 / 2229 | 863 / 4491 |
| basic | 6 | 11 / 1257 | 7 / 781 | 657 / 5086 | 626 / 4901 |
| double | 6 | 149 / 2196 | 96 / 1642 | 1729 / 7358 | 1639 / 7171 |
| gatling | 6 | 51 / 1731 | 42 / 1293 | 1279 / 6492 | 1270 / 6377 |
| spread | 6 | 15 / 776 | 201 / 2191 | 296 / 4004 | 1209 / 7340 |

In 30 seconds, spraying loses 25 to 53% with basic, double and gatling, and aiming 2 to 13%. Every pickup is now better than the basic weapon. Spread is the one with which spraying gained, because it was so weak before; aiming with it still gives 3 to 5 times as much.

Damage per second to one resting asteroid at 100 / 300 / 450 units, with endless ammunition:

| Weapon | Asteroid | Sprays, before | after | Aims, before | after |
|---|---|---|---|---|---|
| basic | large | 18 / 9 / 7 | 14 / 7 / 5 | 80 / 80 / 80 | 80 / 80 / 63 |
| double | large | 45 / 21 / 19 | 40 / 16 / 14 | 200 / 200 / 200 | 200 / 200 / 184 |
| gatling | large | 36 / 16 / 15 | 32 / 18 / 15 | 160 / 160 / 160 | 160 / 160 / 160 |
| spread | large | 14 / 0 / 0 | 19 / 10 / 14 | 67 / 0 / 0 | 208 / 106 / 90 |
| basic | small | 4 / 2 / 1 | 3 / 0 / 0 | 80 / 80 / 80 | 80 / 80 / 56 |
| double | small | 10 / 5 / 4 | 11 / 2 / 3 | 200 / 41 / 0 | 200 / 30 / 0 |
| gatling | small | 8 / 4 / 3 | 9 / 4 / 3 | 160 / 160 / 160 | 160 / 160 / 160 |
| spread | small | 3 / 0 / 0 | 8 / 2 / 3 | 40 / 0 / 0 | 125 / 33 / 33 |

So double is the strongest near by but passes small asteroids that are far away on both sides, gatling is precise at any distance, and spread hits several near ones.

## Normal games

One ship, at most 3 minutes, all pickups:

| Player | Before | After | Change |
|---|---|---|---|
| sprays | 261 | 92 | -65% |
| evolved without the limit, `hits-601` to `604` | 6691, 4908, 5465, 5235 | 3780, 2672, 3221, 3014 | -41 to -46% |
| stands, fires always | 2947 | 2511 | -15% |
| steps aside, fires always | 15567 | 11925 | -23% |
| aims | 2993 | 2601 | -13% |
| aims and steps aside | 15664 | 14766 | -6% (±3%) |
| the same, and collects pickups | 21244 | 22702 | +7% (±3%) |

What is left of the loss for aiming comes from far targets.

## Armoured asteroids

One flies at a resting ship that aims at it all the time, with a full weapon. How often it breaks in time at level 1 / level 6:

| Weapon | Before | After |
|---|---|---|
| basic | 0% / 0% | 0% / 0% |
| double | 100% / 64% | 90% / 54% |
| gatling | 79% / 29% | 77% / 13% |
| spread | 0% / 0% | 93% / 37% |

With the basic weapon, 45% of the armour is left at level 1 instead of 33%. In normal games, 89% of the scripts that stand still lose their ship to armour, and 1 to 4% of those that step aside.

## Is it tedious?

Seconds until a single asteroid is gone with all its parts, level 1, basic weapon, median and 90th percentile. "Rough" is a stand-in for a person: its aim is off by about 6 degrees and it fires whenever it is roughly right.

| Asteroid | Aims, before | after | Rough, before | after |
|---|---|---|---|---|
| tiny | 2.1 / 6.4 | 2.2 / 6.9 | 3.9 / 10.8 | 5.6 / 14.0 |
| small | 4.7 / 9.8 | 5.3 / 10.6 | 8.0 / 17.2 | 12.1 / 26.7 |
| large | 18.9 / 29.1 | 22.9 / 36.6 | 28.6 / 45.4 | 42.0 / 67.2 |

Someone who aims notices little. Someone who aims roughly from the same place needs half as long again. Flying closer should help, but was not measured.

If this feels too slow, try 25 damage for the basic weapon first: small asteroids then break with 1 hit instead of 2, and large ones with 3 instead of 4. Aiming then lost nothing (+5%, and +16% with stepping aside), armour still never broke in time, and the rough script needed 10.9 seconds for a small one. It was not chosen because spraying then loses much less: 32% instead of 65% in normal games, evolved players 23 to 28%, and nothing at all at level 6.

## Other limits for the basic weapon

300 games that were used to choose, one ship, no weapon pickups, change against no limit:

| Limit | Sprays | Aims | Aims and steps aside |
|---|---|---|---|
| 3 | -83% | -27% | |
| **4** | -68% | -16% | -15% |
| 5 | -51% | -7% | -8% |
| 6 | -24% | -2% | -5% |

## Speed

3 pairs of runs of the same seeded games on one busy thread: about 2,750 ns per step with and without the change. No difference beyond the noise.

## Training with it

Measured on 2026-12-28: 8 runs with the limits (seeds 601 to 608, version 1.18.0, commit 90fe7a4, no reward for the hit rate) against the 8 runs with [slowdown](ship-slowdown.md) and the same seeds in [training settings](training.md). All have 800 million steps, `basic` inputs and start levels that don't rise. Besides the limits, only the values of the spread weapon differ. The measurements are the same as there.

Points can't be compared with those of the older runs, because the rules are different. So their players were played again **under the new rules**. The limit alone raises their hit rate from 23 to 28%, although they learned nothing new.

**With the limit, 3 of 8 runs learned to aim and kept it until the end. Without it, none of the 8 did.** That can still be chance (20% in Fisher's test).

Best players of the last 10 generations, 200 games from level 1:

| | Run 602 | Run 606 | Run 608 | The other 5 | All 8 | Without the limit, played again |
|---|---|---|---|---|---|---|
| Points | 6215 | 5544 | 8462 | 2537 to 3871 | 4466 | 2891 |
| Hit rate | 58% | 58% | 58% | 27 to 31% | 40% | 28% |
| Aims ahead of a moving target (50% is chance) | 80% | 77% | 74% | 43 to 50% | 59% | 49% |
| Time a turn key is held | 26% | 27% | 90% | 87 to 100% | 78% | 87% |
| Slower than 20 units per second | 36% | 43% | 10% | 3 to 17% | 16% | 8% |
| Armour on collision course avoided | 21% | 32% | 27% | 79 to 87% | 62% | 84% |
| Pickups taken / imaginary ones | 0.91 / 0.30 | 0.54 / 0.21 | 1.37 / 0.56 | 0.25 to 1.27 / 0.22 to 0.34 | 0.73 / 0.31 | 0.50 / 0.24 |

Best so far, by the 10 test games, from any generation: 4790 points and 41% hits with the limit, 2565 and 32% without.

| Points for each seed, 601 to 608 | |
|---|---|
| with the limit, last 10 generations | 2894, 6215, 3286, 3871, 2924, 5544, 2537, 8462 |
| without, played again, last 10 generations | 2952, 2745, 3513, 3829, 3015, 2135, 2090, 2852 |

- **Run 608 is the most interesting.** It aims, collects pickups and keeps flying, at 71 units per second on average. It holds a turn key 90% of the time and still aims: it does not spin, but switches between left and right about 36 to 40 times a second. So the nose swings by only about 4 degrees around one direction, with longer turns in between. Seen in 40 games each of generations 310, 358, 493 and 510. The spinners of run 601 hold the same key without a break. Runs 602 and 606 stand more.
- **The other 5 still spin.** They hit as often as the older players do under the new rules.
- **Aiming and avoiding armour don't come together yet.** Those that aim leave the way of armour much less often than those that spin. Single generations of run 608 come nearest.

Generations worth watching, 40 games each. They were picked from many, so their usual points are probably lower. They need version 1.18.0 (commit 90fe7a4), because later versions have another format:

| Run | Generation | Points | Hit rate | Armour avoided | Pickups taken / imaginary | |
|---|---|---|---|---|---|---|
| 608 | 310 | 16221 | 57% | 42% | 3.2 / 1.3 | the most points |
| 608 | 358 | 9017 | 60% | 57% | 1.5 / 0.7 | loses only 13% of its games to armour |
| 608 | 493 | 10978 | 58% | 48% | 2.2 / 0.8 | flies the fastest, 110 units per second |
| 602 | 260 | 9804 | 52% | 28% | 2.6 / 0.3 | flies little, collects |

## Training with the limit and the hit rate reward

Measured on 2026-12-28: 8 more runs like those with the limit above, but also with [`--hit-rate-power 1`](hit-rate-reward.md) (seeds 601 to 608, version 1.19.0, commit c5b1c24). Levels are the same in both versions: 14 generations of seed 601 gave the same files, byte for byte.

**4 of 8 runs aim at the end, with the limit alone 3 of 8. And one run had players for a while that aim and also avoid armour**, the first ones that were found in these experiments with `basic` inputs.

Here a run aims at the end if the best players of its last 10 generations hit with at least 40% and aim ahead in at least 60%. Chance is 50% for aiming ahead, and 28% is the hit rate of players that spin under the limit. Averages of the last 10 generations, 200 games from level 1:

| | Runs 602, 604, 606, 608 | Runs 601, 603, 605, 607 | All 8 | With the limit alone, all 8 |
|---|---|---|---|---|
| Points | 5861, 5028, 10087, 6256 | 3442, 2668, 2723, 5357 | 5177 | 4466 |
| Hit rate | 62%, 61%, 62%, 58% | 28%, 29%, 28%, 57% | 48% | 40% |
| Aims ahead of a moving target | 80%, 81%, 82%, 64% | 52%, 49%, 50%, 44% | 63% | 59% |
| Time a turn key is held | 25%, 94%, 26%, 85% | 100%, 100%, 98%, 53% | 73% | 78% |
| Armour on collision course avoided | 24%, 25%, 24%, 27% | 84%, 83%, 81%, 21% | 46% | 62% |
| Games ended by armour | 72%, 70%, 53%, 48% | 26%, 28%, 31%, 52% | 47% | 35% |

Best so far, by the 10 test games, from any generation: 6696 points and 48% hits, with the limit alone 4790 and 41%.

- **Whether the reward helps is still open.** 4 against 3 runs says nothing.
- **The limit probably helps.** With it, 7 of 16 runs aim at the end, with and without the reward together. Without it, 1 of 16 does. That is chance in 4% of the cases (Fisher's test). The runs were put together like this only after the results were known, so it is a strong hint and not a proof.
- **Run 607** aimed from about generation 240 to 480 and was losing it at the end.
- **There are two ways to hold a direction.** Runs 602 and 606 tap a key now and then, as a person would. Runs 604, 607 and 608 switch between left and right 19 to 43 times a second, like run 608 above. Runs 601, 603 and 605 hold one key all the time.

### Players that aim and avoid armour

In run 602, the best player of 12 of the 31 generations from 218 to 248 did both, taking turns with aimers that don't avoid armour. They were found in 40 games each. These are the results of six of them in 200 other games:

| Generation | Points | Seconds | Hit rate | Aims ahead | Armour avoided | Games ended by armour |
|---|---|---|---|---|---|---|
| 218 | 8751 | 98 | 51% | 80% | 75% | 21% |
| 223, best so far of the run | 9358 | 99 | 54% | 82% | 71% | 31% |
| 228 | 11083 | 111 | 55% | 82% | 75% | 21% |
| 242 | 10083 | 105 | 52% | 81% | 75% | 15% |
| 244 | 9314 | 100 | 53% | 83% | 77% | 22% |
| 247 | 8892 | 94 | 50% | 84% | 81% | 14% |

They live twice as long as the aimers at the end of the run, and their hit rate is only a little lower. Still, the run lost them. Why was not looked at. With 5 training games for each player, luck may well decide between them and the others.

Worth watching with version 1.19.0 (commit c5b1c24): generations 228 and 247 of run 602, and generation 200 of run 606. The latter flies at 89 units per second, has 12202 points in the 200 games and takes 2.0 pickups, against 0.7 imaginary ones, but avoids only 33% of the armour.

## Not checked

- More seeds, to see whether the limit makes aiming more frequent.
- How it feels to a person, on a keyboard.
- Whether an input for "a shot is free" helps networks.
- Why run 602 with the hit rate reward lost its players that aim and avoid armour. [More games for the best players](selection.md) did not bring such players back. [Trainings that start from one of them](start-from-player.md) lose it too.
- Levels after 6 with pickups.
