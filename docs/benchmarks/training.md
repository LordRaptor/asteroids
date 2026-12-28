# Training settings

## Do later start levels or a ship that slows down help?

The same comparison was made with a [reward for the hit rate](hit-rate-reward.md#training-with-it), with a [limit of shots in flight](shot-limit.md#training-with-it), in [survival mode](survival.md#training-with-it) and with [other ways to choose the best players](selection.md).

Measured on 2026-12-27 with `basic` inputs. Three groups of runs, 800 million steps each, 150 players, 5 games of at most 3 minutes, with armoured asteroids and points for pickups:

- **level 1:** seeds 601 to 608, all games start at level 1, no slowdown (version 1.14.0, commit c462202).
- **rising:** seeds 601 to 604, the same with `--rising-levels on`. Stopped after 4 seeds to save time: the partial runs with seeds 605 and 606 (22% and 14% of the steps) were not looked at.
- **slowdown:** seeds 601 to 608, the same as "level 1" but with the [slowdown](ship-slowdown.md) of 1.5 seconds (version 1.16.0, commit 693219a). Nothing else that affects training had changed.

Every group was measured with the rules it was trained with, in the same 200 games from level 1 that nothing else uses. Two choices of players are shown, because they can be very different ones:

- **Best so far:** the player with the highest score in the 10 test games, from any generation. This is the one that the game shows as the best.
- **Last 10 generations:** the best players of these generations, 20 of the 200 games each. Only this shows what a run can do in the end.

| Group | Best so far, points for each seed | Average | Last 10 generations, points for each seed | Average |
|---|---|---|---|---|
| level 1 | 5584, 6043, 6090, 5698, 7104, 5218, 7117, 5460 | 6039 | 6000, 6174, 5731, 5340, 5693, 4324, 6339, 5758 | 5670 |
| rising | 5773, 6286, 6431, 5260 | 5938 | 5995, 5974, 5847, 5687 | 5876 |
| slowdown | 5739, 6436, 4737, 7029, 6081, 5334, 5315, 5250 | 5740 | 5748, 4683, 5161, 6133, 4838, 5102, 5257, 4983 | 5238 |
| script that stands still | | 2972 | | |
| script that steps aside from armour | | 16353, with slowdown 16073 | | |

- **Rising start levels: no benefit seen.** With the same four seeds, "level 1" has 5854 and 5811 points. From level 4, the best so far have 3441 points with rising levels and 3820 without. The start level reached 3 or 4 and stayed there.
- **Slowdown: no benefit in points.** In the last 10 generations, 6 of 8 seeds have fewer points than without, on average 8%. That can be chance (29% in a sign test).

### What the players do

Averages of the last 10 generations:

| Group | Ship lost | to armour, of all games | Armour on collision course avoided | Hit rate | Aims ahead of a moving target (50% is chance) | Slower than 20 units per second |
|---|---|---|---|---|---|---|
| level 1 | 59% | 15% | 85% | 23% | 50% | 4% |
| rising | 55% | 17% | 85% | 23% | 50% | 4% |
| slowdown | 63% | 19% | 84% | 23% | 48% | 7% |

- **All 20 runs learn to keep moving**, and with it to leave the way of most armour.
- **Some runs learn to collect pickups**, now that these give points. In the last 10 generations, these take at least 1.5 times as many as imaginary pickups on the opposite side of the ship: level 1 with seeds 602, 603 and 607, rising with 603, and slowdown with 603 and 604. The strongest is level 1 with 602: 2.2 per game against 0.5. Others learn it and lose it again. Level 1 with 605 has a best so far that takes 2.7 (generation 156), but only 0.8 against 0.6 in the end.
- **They mostly spin.** In the last 10 generations, a turn key is held for 97% of the time in "level 1", 93% in "rising" and 87% with slowdown.
- **No run aims in the end.**
- With slowdown, seeds 606 and 608 are slow for 12 and 18% of the time, but don't hit better then.

### Aiming appears, and is lost again

The best player of every generation played 40 games. A "standing aimer" here hits with at least 40% and is within 100 units of where it was 5 seconds before in at least 30% of the time:

| Run | Generations with a standing aimer as the best | First to last |
|---|---|---|
| level 1, 602 | 13 of 211 (6%) | 3 to 16 |
| level 1, 603 and 606 | 1 each | 18, and 0 |
| level 1, the other five | 0 | |
| slowdown, 604 | 43 of 192 (22%) | 16 to 81 |
| slowdown, 608 | 1 of 180 | 3 |
| slowdown, the other six | 0 | |

The runs with rising levels are not independent here: until the level rises, they are the same as those with the same seed in "level 1". So seed 602 has the same 13 generations (of 262) and seed 603 the same one; 601 and 604 have none.

In the run with slowdown and seed 604, generation 47 hits with 50%, 74% of its shots lead the target, and it is the best so far. But it avoids only 27% of the armour on collision course, which ends 75% of its games. From generation 44 to 81, such players and restless ones take turns as the best, with similar points. Then the aimers are gone; in the end the run hits with 22% and collects pickups.

**In none of the measured generations does the best player both hit with 35% or more and avoid at least half of the armour.** The highest is 44%. One run with slowdown kept aimers for longer, but one run is too little to say that the slowdown was the reason. Aiming also appeared without it.

### Generations worth watching

Runs are only readable by a version with their format, so those of "level 1" need version 1.14.0 (commit c462202) and those with slowdown version 1.16.0 (commit 693219a).

| Run | Generation | What it does |
|---|---|---|
| slowdown, 604 | 42, 47, 57 | stand and aim |
| slowdown, 604 | 45 | restless, between the aimers |
| slowdown, 604 | 191 | the end: restless, collects pickups |
| level 1, 602 | 13 | stands and aims, hits with 64% |
| level 1, 602 | 166 | collects pickups |
| level 1, 605 | 156 | collects pickups |
| level 1, 607 | 174 | collects pickups |

### Not checked

- Whether aimers stay in the population while others are the best. The files only keep the best player of each generation.
- Whether chance or the points for pickups made the aimers disappear.
- Runs longer than 800 million steps, and rising levels together with the slowdown.

## Do players learn to move when armoured asteroids come?

Without the [slowdown of the ship](ship-slowdown.md), like everything below.

Measured on 2026-12-27. **New runs keep the `basic` inputs**, although players with the `danger` inputs get more points: these inputs work out the next collision for the network, and the goal is to watch networks discover such things themselves. `--inputs danger` and the choice in the window are there for everyone who wants to compare.

**Method:** 8 seeds (501 to 508) that were not used before, 800 million steps for each run, population 150, 5 games of at most 3 minutes per player. The best player by the 10 test games then played 200 games that nothing else uses. The rules are those of commit 0fd3251: version 3 with armoured asteroids, but **before pickups gave points**. So the points can't be compared with those of later runs.

| Inputs | Points for each seed, games of 3 minutes | Average | Average, 10 minutes | Lost its ship in 3 minutes | to armour, of all games | Hit rate |
|---|---|---|---|---|---|---|
| `basic` | 5833, 4180, 4681, 4980, 8460, 4803, 5053, 5615 | 5450 | 6734 | 63% | 22% | 28% |
| `danger` | 7770, 6937, 8171, 7703, 8038, 8449, 7257, 7741 | 7758 | 11395 | 31% | 6% | 25% |
| script that stands still and leads its targets | | 2983 | 2983 | 100% | 94% | 63% |
| the same, but steps aside 2 seconds ahead of armour | | 15766 | 20224 | 54% | 3% | 56% |

A difference like that between the two sets would be chance in about 1% of cases at 3 minutes, and in less than 0.1% at 10 minutes (Mann-Whitney test, two-sided).

The players trained without armoured asteroids that got about 20,000 points then get 2,690 to 4,383 in the same games now.

### Movement

In the same games of 3 minutes, as the range over the seeds:

| Player | Time within 100 units of where it was 5 seconds before | Time with thrust | Units per second |
|---|---|---|---|
| `basic`, without seed 505 | 8 to 12% | 14 to 61% | 74 to 101 |
| `basic`, seed 505 | 18% | 1% | 44 |
| `danger` | 3 to 17% | 1 to 5% | 47 to 289 |
| script that stands still | 100% | 0% | 0 |
| script that steps aside | 83% | 2% | 9 |

So none of the 16 players stands still any more. They don't step aside for an asteroid as the script does either: they are nearly always on the move.

### What is learned when

At 21 points of each run, the best players of 3 generations in a row played 40 other games each. These games had the later rules with points for pickups, so only the behaviour is shown. Averages over 7 seeds with `basic` inputs, without the exception 505 below, and over all 8 with `danger` inputs:

| Inputs, part of the steps | Within 100 units of 5 s before | Hit rate | Aims ahead of a moving target | Armour on collision course avoided | Pickups taken | Imaginary pickups taken |
|---|---|---|---|---|---|---|
| `basic`, first generation | 27% | 26% | 45% | 51% | 0.1 | 0.1 |
| 5% | 10% | 24% | 50% | 82% | 0.5 | 0.5 |
| 50% | 10% | 23% | 50% | 85% | 0.6 | 0.6 |
| 100% | 9% | 23% | 49% | 85% | 0.6 | 0.6 |
| `danger`, first generation | 20% | 24% | 52% | 61% | 0.6 | 0.6 |
| 5% | 14% | 23% | 50% | 76% | 1.2 | 1.2 |
| 50% | 12% | 24% | 49% | 81% | 1.7 | 1.6 |
| 100% | 11% | 23% | 48% | 83% | 1.8 | 1.8 |

- "Aims ahead" counts shots for which it matters whether they go to where the target is or to where it will be. 50% is chance; `SpinAndFirePlayer`, which doesn't aim, has 48%, and the scripts that lead have 89 and 90%.
- For every pickup, an imaginary one is put on the opposite side of the ship, equally far away. Players take as many of those, so they collect pickups by accident.
- "Avoided" also counts collision courses that a ship leaves by accident because it always moves. The script that stands still avoids none and the one that steps aside 94%.

So moving is learned within the first 5% of the training. In 15 of the 16 runs, none of these points shows aiming or collecting pickups, and little changes after the first 5%. Generations between the points were not looked at; later runs showed that aiming can appear there for a short time.

**Seed 505 with `basic` inputs is the exception**. At 3 minutes it has the highest result of all 16, by 11 points; at 10 minutes, all `danger` players have more. Its players aim: the final one hits with 59%, and 83% of the shots led the moving target after only 5% of the steps. But they never learned to avoid armour, which ends 64% of the final player's games. No run learned both.

A likely reason is that a ship that always moves escapes most armour, but finds it hard to aim. A network would have to give up one to learn the other. That was not tested.

### What limits the danger inputs

The danger inputs show nothing for an asteroid that overlaps the ship's circle but moves away, and a ship can still be lost to such a one. That is how 12% of the 685 losses of the final `danger` players in games of 10 minutes happened, or 3 to 24% depending on the seed. A shield that ended in the last second before played a part in at most 2%. So this isn't what limits them most.

### Without armoured asteroids: longer games

Stopped early, because the rules changed. **These results are partial and were not confirmed.** Same method, seeds 401 to 405, rules of c992e42 without armoured asteroids. Points in the 200 games:

| Training games, inputs | After 3 minutes | Average | After 10 minutes | Average |
|---|---|---|---|---|
| 3 minutes, `basic` | 17541, 19797, 21725, 19814, 19994 | 19774 | 27331, 28751, 32091, 29209, 28788 | 29234 |
| 10 minutes, `basic` | 14250, 15480, 18718, 18085, 13610 | 16028 | 21652, 21867, 25697, 25082, 19677 | 22795 |
| 10 minutes, `danger` | 7968, 20176, 6773 | 11639 | 13950, 39867, 9242 | 21019 |
| 3 minutes, `danger` | 7338, 23390, 18566 | 16431 | 10260, 49255, 26333 | 28616 |

- With `basic` inputs, all runs with games of 10 minutes were worse than the run with the same seed and games of 3 minutes, also when scored after 10 minutes. With five pairs, that would be chance in 6% of cases. So the default stays at 3 minutes.
- With `danger` inputs the results differ much more. Three of the six runs did not learn to aim and hit with 16 to 21%, while one reached 49,255 points. All ten runs with `basic` inputs got more than 12,000 points and hit with 31 to 49%, nine of them while standing still.
- Seed 404 with `danger` inputs is missing because both runs were stopped to save time, not because of their results. With games of 10 minutes it was at 61% of the steps, and its best player so far had 7,231 points after 3 minutes and 10,962 after 10. With games of 3 minutes it was at 54%, with 10,774 and 16,012.

### Not checked

- The same comparison with points for pickups. Later runs with those, and with start levels that rise, only had the `basic` inputs.
- Whether runs longer than 800 million steps get away from always moving.
- Whether longer games make it harder to choose the best player. Points vary much more in them: by about 18,000 from game to game for one good player without armour, instead of 7,000.

## Starting connections decide whether players learn to aim

These runs had no armoured asteroids.

Measured in the night to 2026-12-27 with rules version 3, population 150 and 5 games per player. New runs now start with 6 random connections instead of all 87, and use larger probabilities of a new node (0.1 instead of 0.03) and a new connection (0.2 instead of 0.05) and a larger `weightNudge` (0.6 instead of 0.3).

**Method:** all runs in a table had the same seeds and the same number of game steps. The points are the average of the best player, chosen by the 10 test games, in the 100 evaluation games. "Good" means at least 12,000 points. That line was drawn after the first results, because most runs end in one of two groups: players that hit with about 13% of their shots and get about 6,000 points, or players that hit with about 44% and get about 20,000. Of all 204 runs, 77 ended below 7,000 points, 89 above 17,000 and 38 in between. So look at the number of good runs too; an average mixes the two groups.

### Confirmation

Eight seeds (201 to 208) that were not used to choose anything, 400 million steps each:

| Settings | Points for each seed | Average | Good |
|---|---|---|---|
| before: all 87 connections | 14142, 6578, 6233, 10565, 6128, 6152, 6184, 6463 | 7805 | 1 of 8 |
| **6 random, `weightNudge` 0.6 (new default)** | 20717, 19914, 19301, 19795, 19249, 5911, 21134, 19806 | 18228 | 7 of 8 |
| 6 random, `weightNudge` 0.3 | 18428, 14361, 5702, 16078, 21034, 4966, 19861, 19535 | 14995 | 6 of 8 |
| none, `weightNudge` 0.6 | 4933, 20842, 7661, 20690, 13634, 20098, 19646, 19078 | 15822 | 6 of 8 |

7 of 8 against 1 of 8 would be chance in about 1% of cases (Fisher's exact test, two-sided). The three variants with few connections can't be told apart; the new default is the best of them here and has the varied start the owner asked for.

The same runs in more detail, as averages:

| Settings | After 25%, 50%, 75%, 100% of the steps | Generations | Hidden nodes, connections of the best | Seconds on one thread |
|---|---|---|---|---|
| before | 6252, 6802, 6887, 7805 | 85 | 2.4, 91 | 674 |
| new default | 12819, 16583, 18074, 18228 | 87 | 5.2, 23 | 535 |
| 6 random, 0.3 | 7987, 11028, 13291, 14995 | 90 | 6.6, 26 | 569 |
| none, 0.6 | 7553, 11098, 14796, 15822 | 102 | 6.5, 22 | 560 |

The number of species still swings widely, with a median of 10 in all four variants. The highest numbers were 95 before and 62 with no starting connections. With 6 random ones, all 150 players of generation 0 can be a species of their own; after that there were at most 87. With few connections, 17 to 19% of the generations had a single species, before 6%.

### One hour with the game itself

`--minutes 60 --threads 2`, both settings at the same time, with the code of commit c9bd0bd and the values given as options. `SpinAndFirePlayer` gets 1,516 points and hits with 19%.

| Settings, seed | Generations | After 5 minutes | After 30 minutes | After 60 minutes | Times the script | Hit rate | Hidden nodes, connections |
|---|---|---|---|---|---|---|---|
| new, 301 | 737 | 19,542 | 19,414 | 20,281 | 13.4 | 44% | 42, 172 |
| new, 302 | 741 | 19,860 | 22,156 | 22,156 | 14.6 | 46% | 36, 136 |
| before, 301 | 598 | 6,425 | 6,742 | 6,207 | 4.1 | 14% | 9, 106 |
| before, 302 | 580 | 5,712 | 5,510 | 6,394 | 4.2 | 14% | 6, 107 |

- All four runs beat the goal of 1.5 times the script.
- The new settings reach most of their score within 5 minutes and then hardly improve. Their networks go on growing without playing much better, to about 60 hidden nodes.
- The old settings stay where they were after 5 minutes. Their networks also grew, to 13 to 16 hidden nodes, and that didn't help.

So it isn't the lack of hidden nodes that held the players back. Good players had only 4 or 5 hidden nodes and about 20 connections when they first got good. A likely reason is that a mutation nudges all weights at once, which disturbs a network of 87 connections more than one of 10. That was not tested on its own.

### Screening and tuning

250 million steps each. Seeds 101 to 103, everything starting with all 87 connections:

| Settings | Points for each seed | Average | Good |
|---|---|---|---|
| before | 6365, 7317, 6535 | 6739 | 0 of 3 |
| new node 0.1, new connection 0.2 | 5836, 7624, 5229 | 6229 | 0 of 3 |
| the same with threshold steps of 0.05 for steadier species | 6110, 10018, 6441 | 7523 | 0 of 3 |
| `weightNudge` 0.15 | 6272, 6918, 5825 | 6338 | 0 of 3 |
| best 10% become parents instead of 20% | 4970, 6901, 6238 | 6036 | 0 of 3 |
| 60% of the children have one parent instead of 25% | 5969, 5662, 5719 | 5783 | 0 of 3 |
| a single species | 6457, 8965, 5974 | 7132 | 0 of 3 |

The same seeds, new node 0.1 and new connection 0.2 unless stated:

| Starting connections | Points for each seed | Average | Good |
|---|---|---|---|
| none | 19952, 18977, 5857 | 14928 | 2 of 3 |
| none, new connection 0.5 | 20393, 20653, 6217 | 15754 | 2 of 3 |
| 3 random | 5372, 6336, 13446 | 8384 | 1 of 3 |
| 6 random | 18942, 19863, 18610 | 19138 | 3 of 3 |
| 12 random | 5639, 21030, 18777 | 15148 | 2 of 3 |

Early on, starting with none is slowest, and starting with all 87 is fastest up to generation 10. There is no clear order among 3, 6 and 12. Average fitness of the generation, averaged over the three seeds:

| Starting connections | Generation 5 | 10 | 20 | 40 |
|---|---|---|---|---|
| none | 1051 | 1430 | 2583 | 6021 |
| 3 random | 1784 | 3195 | 4636 | 6002 |
| 6 random | 1755 | 2335 | 4571 | 12525 |
| 12 random | 1684 | 3343 | 4780 | 8598 |
| all 87 | 2337 | 3660 | 4816 | 5432 |

Seeds 104 to 111, each with one change from 6 random connections, new node 0.1, new connection 0.2, `weightNudge` 0.3:

| Change | Points for each seed | Average | Good |
|---|---|---|---|
| nothing | 6307, 21136, 15532, 5551, 5760, 7081, 19980, 19747 | 12636 | 4 of 8 |
| no starting connections | 20600, 15899, 20345, 5566, 7684, 18324, 14511, 19064 | 15249 | 6 of 8 |
| 12 random connections | 5830, 6708, 21271, 13617, 6288, 6024, 6770, 9625 | 9516 | 2 of 8 |
| new connection 0.5 | 5495, 6279, 19541, 20065, 6606, 21256, 20709, 19953 | 14988 | 5 of 8 |
| new node 0.2 | 5813, 6275, 5697, 5615, 10403, 18642, 12297, 18171 | 10364 | 3 of 8 |
| `weightNudge` 0.6 | 19295, 20914, 18370, 20003, 16792, 20175, 6209, 18288 | 17505 | 7 of 8 |
| `weightNudge` 0.15 | 14498, 6069, 18514, 5350, 21435, 20276, 6433, 19176 | 13968 | 5 of 8 |
| `replaceWeightProbability` 0.1 instead of 0.02 | 19110, 7784, 21271, 16903, 7119, 20571, 5496, 20645 | 14862 | 5 of 8 |
| 60% of the children have one parent | 18967, 13666, 19834, 6504, 5791, 18844, 20498, 21941 | 15755 | 6 of 8 |
| best 40% become parents | 6065, 6202, 20517, 20820, 19799, 6329, 9476, 20955 | 13770 | 4 of 8 |
| species stop breeding after 15 generations without progress instead of 30 | 7207, 21136, 14463, 5551, 5760, 7081, 20130, 19747 | 12634 | 4 of 8 |
| threshold steps of 0.05 | 20822, 6113, 19088, 5646, 5169, 21559, 5509, 20738 | 13080 | 4 of 8 |

Seeds 112 to 119, combinations with a larger nudge:

| Settings | Points for each seed | Average | Good |
|---|---|---|---|
| 6 random, `weightNudge` 0.6 | 6139, 19601, 20194, 18729, 20718, 21356, 6463, 6006 | 14900 | 5 of 8 |
| the same with `weightNudge` 1.0 | 5980, 20832, 18225, 5180, 5987, 20530, 19795, 6221 | 12843 | 4 of 8 |
| with new connection 0.5 | 5436, 20004, 16110, 15826, 20176, 5496, 9608, 15694 | 13543 | 5 of 8 |
| with 60% of the children from one parent | 18487, 20741, 4895, 6623, 20995, 10024, 7484, 5965 | 11901 | 3 of 8 |
| none instead of 6 random | 8945, 6693, 21166, 19462, 20738, 12730, 20271, 20727 | 16341 | 6 of 8 |

None of these changes beats the others by more than chance, so apart from the four new values everything keeps its setting. Eight seeds would only show a large difference.

### Not checked

- Why the new settings level off at about 20,000 points. The limit of 3 minutes for a training game was one idea. Later runs with 10 minutes were worse, see above.
- For networks with few connections, whether the larger probabilities of a new node (0.1) and a new connection (0.2) are better than the old 0.03 and 0.05. They were never compared.
- Other games for the scores. All runs, also those of the confirmation, were scored in the same 100 evaluation games. So the confirmation is independent in its training seeds, but not in the games that give the points.
- Other numbers of players or games per player, networks with memory, other functions of hidden nodes, and the elite size.
- The four new values one by one against all 87 connections. Only more nodes and connections, and a smaller nudge, were tried there.

## Earlier: all inputs connected from the start

Measured on 2026-12-26 with rules version 3, population 150 and 5 games per player. Runs in a table had the same number of game steps, not the same time or generations. Each cell is the average of 3 seeds, with the lowest and highest in brackets. Scores come from games that were used neither for training nor to choose the best player.

### Why training stalled

With Omnius's default mutations, the best players stopped improving after about 35 generations. These runs all continue the same three stalled populations:

| Change | Points of the best player | Average fitness of all players |
|---|---|---|
| none | 5809 (5627-6078) | 2208 (1846-2429) |
| `weightNudge` 0.3 instead of 1.5 | 6006 (5673-6437) | 4192 (4027-4285) |
| species threshold moves by 0.05 instead of 0.3 | 6026 (5819-6358) | 2724 (2608-2884) |
| more new nodes (0.15) and connections (0.25) | 5549 (4482-6261) | 2125 (1486-2527) |

A second round, longer and all with `weightNudge` 0.3:

| Further change | Points of the best player | Average fitness of all players |
|---|---|---|
| none | 6067 (5673-6437) | 4463 (4281-4606) |
| species threshold moves by 0.05 | 5813 (5354-6218) | 4201 (3707-4871) |
| `replaceWeightProbability` 0.02 instead of 0.1 | 5782 (5216-6202) | 5286 (5248-5327) |

The best players of these short continuations don't differ by more than the spread. The averages do.

### Check from the start, with three other seeds

| Settings | Points of the best player | Average fitness of all players |
|---|---|---|
| before | 5678 (5108-5965) | 2700 (2473-2978) |
| `weightNudge` 0.3, `replaceWeightProbability` 0.02 | 7057 (6427-7759) | 5006 (4968-5028) |

These two values became the defaults; `weightNudge` is 0.6 since the measurements above. The runs had 110 million steps each, which is 32 to 44 generations.

### What did not help

- Steadier species: a smaller threshold step keeps 4 to 19 species instead of 1 to 80, but the scores were no better.
- Letting the 5 best players of a generation play the test games instead of one: about 100 points more over 39 runs, which can be chance.

### What limited the players then

Measured with the best players of the stalled runs: level 1 holds 7900 points, and they rarely finish it. In 19 to 31% of their games they fail to hit the last small asteroids for 20 seconds, which ends the game. The score of one player varies by 2100 to 4200 points from game to game, so the average of 10 test games is off by about 1000.
