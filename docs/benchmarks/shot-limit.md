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

Someone who aims notices little. Someone who aims roughly from the same place needs half as long again; flying closer helps, because misses near an asteroid still cost the full time but hits are more likely.

If this feels too slow, try 25 damage for the basic weapon first: small asteroids then break with 1 hit instead of 2, and large ones with 3 instead of 4. Aiming then lost nothing (+5%, and +16% with stepping aside), armour still never broke in time, and the rough script needed 10.9 seconds for a small one. It was not chosen because spraying then loses much less: 31% instead of 65% in normal games, evolved players 23 to 28%, and nothing at all at level 6.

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

## Not checked

- Whether evolution learns to aim with the limit. No network was trained with it.
- How it feels to a person, on a keyboard.
- Whether an input for "a shot is free" helps networks.
- The combination with the [hit rate reward](hit-rate-reward.md).
- Levels after 6 with pickups.
