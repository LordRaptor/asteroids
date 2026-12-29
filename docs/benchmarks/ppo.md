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

## What the test games cost

Every player that is kept plays 100 test games. The points of single games differ so much that for good players the average of 10 would usually be off by up to 4,000 points, and that of 100 still by up to 1,200. So a difference of 1,000 or 2,000 points between two players in the chart means nothing, and *best so far* is also the luckiest.

How much luck that is: round 312 is the best so far of the trial with seed 12, which went on to round 450, with 13,602 points in its test games. In 12 other sets of 100 games, it had between 8,821 and 14,250 on average. All 1,200 games gave the same points in the test, in *Test a player* and in the replay, so only the choice of games makes the difference.

With two free threads, the 100 games took 0.1 seconds for the first players and 0.4 to 0.8 for good ones, and a round about 1 second. A run keeps 44 players in its first 150 rounds, so the test games are about 5% of that time. Later players are far apart, and the tests are less than 1% of a training of 5,000 rounds.
