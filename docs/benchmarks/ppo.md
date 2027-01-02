# Learning with PPO

With `--method ppo`, one network learns from its own games, instead of many that evolve. This page has the reasons for the usual settings and what came out of the first trainings.

**How much this proves: little.** Nearly all settings were compared with a single seed in short trainings of 150 rounds, and there is only one long training. Seeds with the same settings differed by up to a quarter. So a setting that looks better here may only have been lucky.

All trainings had the inputs `basic`, games with levels of at most 3 minutes, and rules version 4. They ran on 2026-12-28 and 2026-12-29 with two threads.

## The usual settings

| Setting | Usual value | Why |
|---|---|---|
| Games side by side, decisions of each in a round | 128, 128 | Not compared. A round has 16,384 decisions, 18 minutes of play |
| Steps of the game per decision | 4 | 15 decisions a second are fast enough to aim. 6 was about as good |
| Discount | 0.995 | A shot needs up to 2 seconds to reach its target. After that time a point still counts 86%, and with 0.99 it would be 74% |
| Advantage decay | 0.95 | 0.98 learned more slowly |
| Minibatches | 16 | 4 learned much more slowly. 64 was worse with both seeds, and slower to compute |
| Passes over each round | 4 | 2 learned much more slowly |
| Hidden layers | 64, 64 | Not compared |
| Learning rate, reward for trying things out | 0.0003, 0.01 | Not compared. They stay the same, unless *planned rounds* lets them fall |
| Rounds between saves | 50, or 200 for survival | See [below](#how-often-to-save) |

## Short trials

Each trained for 150 rounds, 2.5 million decisions. The number is the average points per minute of play in the last 20 rounds, while the network also tries things out.

| What was different | Seed 11 | Seed 12 |
|---|---|---|
| The usual settings | 8,910 | 9,371 |
| 64 minibatches | 7,294 | 5,651 |
| 6 steps per decision, 86 decisions per round, discount 0.9925 | 9,279 | |
| 2 passes over each round | 4,774 | |
| 4 minibatches | 5,653 | |
| 4 minibatches, discount 0.99 | 4,989 | |
| 4 minibatches, advantage decay 0.98 | 4,939 | |

The players of the usual settings then had 9,765 and 10,389 points on average in 200 games, always doing what they find best. What an untrained network gets in these games depends on the seed: 63 with seed 11, 11 with seed 12, and 339 with seed 1, that of the long training. When it draws its decisions, it is 65 to 79 with all three. The best evolved player so far, `keepon-604`, has 12,789.

They aim ahead and collect pickups on purpose. They also lose their ship in about 90% of the games, and change between left and right about 4 times a second.

## How often to save

Running games can't be saved. So at every save all games are cut off and start anew, also if the training goes on, because otherwise the result would depend on when it was closed. Frequent saves lose less when the window closes, but the network then sees less of long games. The last 20 of 150 rounds again, in points per minute:

| Seed | A save every 50 rounds | Only after round 150 |
|---|---|---|
| 11 | 8,983 | 8,910 |
| 12 | 9,060 | 9,371 |
| 13 | 7,413 | 8,302 |
| Average | 8,485 | 8,861 |

The average is 4% lower with frequent saves. That is less than the difference between seeds, so three seeds can't tell whether there is a real disadvantage. The usual value is 50: closing then loses at most about a minute of training on two free threads, instead of about four with the 200 of the prototype. In 50 rounds each place plays 7 minutes, more than two of the longest games. Survival games can take 15 minutes, so 200 is the usual value there, which was not compared.

## A long training

One training of 5,000 rounds, 82 million decisions or 63 days of play, with seed 1 and a save every 200 rounds. The learning rate and the reward for trying things out fell evenly to a tenth. Its players, always doing what they find best, in 200 games each:

| Round | Points (standard error) | Seconds | Ship lost | Hit rate |
|---|---|---|---|---|
| 1,000 | 12,085 (788) | 56.9 | 97.0% | 66.8% |
| 2,000 | 10,790 (776) | 49.9 | 98.0% | 68.3% |
| 3,000 | 11,199 (768) | 49.2 | 98.5% | 68.6% |
| 4,000 | 14,479 (920) | 61.9 | 97.5% | 70.0% |
| 5,000 | 13,755 (864) | 59.2 | 98.5% | 70.8% |
| 5,000, drawing its decisions | 12,479 (793) | 55.3 | 98.0% | 68.3% |

And in 1,000 games, beside the best evolved players:

| Player | Points (standard error) | Seconds | Ship lost | Hit rate |
|---|---|---|---|---|
| PPO, round 4,000 | 13,558 (397) | 58.8 | 96.3% | 70.1% |
| PPO, round 5,000 | 13,781 (402) | 58.7 | 96.8% | 70.5% |
| `keepon-604`, generation 208 | 12,823 (314) | 83.3 | 82.0% | 61.4% |
| `keepon-608`, generation 320 | 11,688 (178) | 134.2 | 41.3% | 49.0% |

So PPO got about as many points as evolution, in another way: it shoots better and lives shorter. That fits its reward, which is only points. Most of the progress came in the first 500 rounds. After that the players of single rounds went up and down by thousands of points.

## Penalties

The long training aims well, but loses its ship in 97% of the games after about a minute, avoids 42% of the armoured asteroids on course for it, where `keepon-608` avoids 85%, and changes directly between left and right 2 times a second, where `keepon-604` does 0.2 times. Two penalties are meant against that, and a third one against flying close to asteroids. They are off by default. What they change is at the end of this section.

**Losing the ship.** With the discount of 0.995, a decision looks about 13 seconds ahead. A player that makes 235 points a second, like the long training, therefore loses about 3,000 points of future rewards with its ship already, or somewhat less, because it would not live forever. A penalty of 1,000 adds a third to that, 3,000 doubles it, and 10,000 makes it four times as much. But a beginner makes only 7 to 30 points a second in the first 50 rounds, so its ship is worth 100 to 400 points to it, and even a penalty of 1,000 is several times as much. The penalty then teaches it first of all to flee. In training nothing ends a game in which it only flees, before the time limit, while test games end after 20 seconds without a hit.

**Changing direction.** The penalty counts if the ship turned left in one decision and right in the next, or the other way round. A decision without turning in between avoids it, so look for restless steering of that kind too. The network doesn't sense where it turned last, so it can only learn to be steadier in general. At 2 changes a second, 30 points each are a quarter of what the long training earns, but for a beginner they are more than it earns.

**Being close to an asteroid.** Players trained with PPO typically have about 90 units of free space to the nearest asteroid, and less than 100 for over half of the time; the favourite player of NEAT has 163. This penalty is given in points per second, so it means the same with any number of steps per decision. It counts fully when the ship touches an asteroid and falls evenly to 0 at a distance, usually 100 units: with 300 points and 100 units, a free space of 50 costs 150 points a second, or 10 in a usual decision. Only the nearest asteroid counts, and armoured ones count like all others.

- The free space is measured between circles around the ship and around the farthest corner of the asteroid. Most outlines don't fill their circle, so it can be 0 shortly before a collision.
- It is measured as a person sees it: across the edges of the playfield, but not for an asteroid that is still entering, which counts only where it really is, and only once some of it is visible.
- With a shield, that of a new ship or of a pickup, closeness costs nothing, because ramming is fine then.
- It is measured once, at the end of each decision, and multiplied by the time that the decision lasted. In the usual 1/15 of a second hardly anything moves far, and a decision in which the game ends costs only the time that was played.

A ship that lives longer also pays for longer. If closeness costs more than the player earns near asteroids, losing the ship ends the costs, so a large penalty could even make that attractive. The trials below, up to 1,000 points from round 500 on, showed no sign of it. That is one more reason to let it begin only when the player can play.

**Large penalties from the start can stop learning.** In short trials of 300 rounds with one seed, a player with 3,000 for the ship mostly fled and shot little, and one with 100 for changing direction hardly learned to shoot. 1,000 and 30 only delayed learning. The same 3,000 did no visible harm to a player that had trained for 300 rounds without it. So penalties usually begin after round 500. In the long training, most of the progress came before that. A training without penalties is the same until then, so their effect can be compared with the same player.

**How rewards are scaled.** Omnius divides rewards by the deviation of the discounted points so far, and then cuts them off at 10 deviations. This deviation was 1,174 points at the end of the long training, and 1,030 after 300 rounds with seed 11, so for such players a penalty above roughly 10,000 would be cut off without anybody noticing. That is why it can't be larger. With penalties from the start, the limit is much lower, because the player earns less: in the trial with 3,000 for the ship it was 2,800 points after round 50 and 3,620 after round 300, so even those 3,000 were partly cut off at first. As a penalty also makes the deviation larger, points count less in the numbers that the networks learn from. The policy doesn't mind, because its advantages are scaled again in each minibatch, but there a rare large penalty makes all other differences look smaller.

**What the penalties change.** Trainings of 2,000 rounds, each setting with seeds 21 and 22. The penalty for changing direction counted from the start, the others after round 500. That for closeness began at 100 units. The table shows the player after round 2,000, not the best so far, in the same 1,000 new games at level 1. The standard error of the points is 330 to 440. The gap is the median of the free space to the nearest asteroid, and "near" the share of time in which it is below 100 units, both in 300 of these games.

| Penalty | Seed | Points | Seconds | Ship lost | Hits | Armour avoided | Pickups | Direct changes per second | Gap | Near |
|---|---|---|---|---|---|---|---|---|---|---|
| none | 21 | 13,967 | 66 | 94% | 67% | 41% | 3.2 | 1.2 | 93 | 54% |
| none | 22 | 12,923 | 59 | 96% | 65% | 40% | 3.2 | 3.0 | 90 | 56% |
| 30 for changing direction | 21 | 15,648 | 74 | 89% | 56% | 37% | 6.3 | 0.2 | 102 | 49% |
| 30 for changing direction | 22 | 12,197 | 56 | 97% | 67% | 41% | 2.9 | 0.2 | 84 | 58% |
| 3,000 for the ship | 21 | 12,563 | 62 | 95% | 65% | 41% | 2.8 | 1.7 | 93 | 54% |
| 3,000 for the ship | 22 | 13,998 | 74 | 90% | 64% | 35% | 3.1 | 2.5 | 112 | 42% |
| 10,000 for the ship | 21 | 13,852 | 81 | 86% | 61% | 34% | 2.9 | 1.8 | 127 | 34% |
| 10,000 for the ship | 22 | 12,542 | 80 | 85% | 59% | 32% | 2.6 | 1.0 | 133 | 31% |
| 100 for closeness | 21 | 12,960 | 61 | 96% | 66% | 42% | 2.9 | 2.4 | 95 | 53% |
| 100 for closeness | 22 | 13,095 | 63 | 96% | 65% | 36% | 3.1 | 1.7 | 100 | 50% |
| 300 for closeness | 21 | 13,583 | 67 | 95% | 66% | 34% | 3.1 | 2.6 | 111 | 43% |
| 300 for closeness | 22 | 14,041 | 67 | 95% | 66% | 39% | 3.4 | 1.3 | 106 | 46% |
| 1,000 for closeness | 21 | 13,656 | 74 | 90% | 64% | 33% | 3.0 | 2.0 | 130 | 34% |
| 1,000 for closeness | 22 | 14,940 | 80 | 89% | 65% | 30% | 3.4 | 3.8 | 132 | 32% |

- 30 for changing direction makes steering steady with both seeds. Whether it changes the points can't be said: one player is better than the one without a penalty, the other is not.
- 10,000 for the ship makes players live about 18 seconds longer on average, with about the same points. They don't avoid a larger share of the armoured asteroids. `keepon-608` still lives much longer, 134 seconds.
- 3,000 for the ship has no clear effect: the two seeds disagree.
- 1,000 for closeness makes players keep about 40 units more distance and live about 14 seconds longer on average, without costing points. 300 does a part of that, and 100 hardly anything. Steering stays restless.
- 10,000 for the ship makes players keep as much distance as 1,000 for closeness, although it says nothing about distance. `keepon-604` keeps more than either: a gap of 163 and 22% near.

Two seeds are few, and the seeds differ from each other by up to 3,500 points, so only large differences that both seeds show mean something.

**Two penalties together.** Two trainings of 5,000 rounds had 30 for changing direction and 10,000 for the ship, both after round 500. The player after round 5,000, in the same games:

| Seed | Points | Seconds | Ship lost | Hits | Armour avoided | Pickups | Direct changes per second | Gap | Near |
|---|---|---|---|---|---|---|---|---|---|
| 21 | 13,743 | 88 | 81% | 60% | 40% | 2.8 | 0.1 | 133 | 32% |
| 22 | 14,544 | 90 | 81% | 60% | 42% | 3.1 | 0.2 | 125 | 35% |

Both effects stay: these players steer as steadily as `keepon-604` and live a little longer than it (83 seconds), with somewhat more points (12,823). How much of that comes from the longer training is not known: the long training without penalties, also 5,000 rounds but with another seed, lived 59 seconds.

Two more trainings of 5,000 rounds had 30 for changing direction and 1,000 for closeness instead, with the usual distance of 100:

| Seed | Points | Seconds | Ship lost | Hits | Armour avoided | Pickups | Direct changes per second | Gap | Near |
|---|---|---|---|---|---|---|---|---|---|
| 21 | 16,196 | 85 | 86% | 65% | 35% | 3.9 | 0.2 | 123 | 36% |
| 22 | 15,343 | 81 | 85% | 65% | 35% | 3.8 | 0.2 | 125 | 35% |

On average, these are the most points of all settings here, 1,600 more than with the penalty for the ship, and the steering is just as steady. They keep about the same distance as the players with the penalty for the ship, but lose it a little more often. Again the longer training may be part of it. All three penalties together were not tried.

## What the test games cost

Every player that is kept plays 100 test games. The points of single games differ so much that for good players the average of 10 would usually be off by up to 4,000 points, and that of 100 still by up to 1,200. So a difference of 1,000 or 2,000 points between two players in the chart means nothing, and *best so far* is also the luckiest.

How much luck that is: round 312 is the best so far of the trial with seed 12, which went on to round 450, with 13,602 points in its test games. In 12 other sets of 100 games, it had between 8,821 and 14,250 on average. All 1,200 games gave the same points in the test, in *Test a player* and in the replay, so only the choice of games makes the difference.

With two free threads, the 100 games took 0.1 seconds for the first players and 0.4 to 0.8 for good ones, and a round about 1 second. A run keeps 44 players in its first 150 rounds, so the test games are about 5% of that time. Later players are far apart, and the tests are less than 1% of a training of 5,000 rounds.
