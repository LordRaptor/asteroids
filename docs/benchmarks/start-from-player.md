# Starting from a good player

Does a training keep and improve a player that already aims and avoids armour? In [earlier trainings](shot-limit.md#players-that-aim-and-avoid-armour) such players appeared once and were lost again.

**It keeps the aiming, but not the avoiding.** All 8 runs still aim at the end. All 8 lost most of the avoiding within about 80 generations, and only one found it again. So starting from a good player is a way to look for more good players, not a better way to train.

Measured on 2026-12-28 with version 1.23.0 (commit 09fc340): 8 runs with `--from` generation 228 of `both-602`, `--hit-rate-power 1` and `--extra-games-for 10`, seeds 601 to 608, 800 million steps each. They are compared with the 8 runs with [extra games](selection.md) that start from random networks. Those had rules version 3, in which armoured asteroids appeared on the edge instead of coming in from outside.

Under the new rules the original player still does both: in 1000 games it has 11045 points (standard error 212), hits with 54%, aims ahead in 82% and avoids 73% of the armour on collision course.

## Results

200 games from level 1, averages of the 8 runs. The original played the same games:

| | Original | Best so far | Last 10 generations | Last 10, from random networks |
|---|---|---|---|---|
| Points | 10969 | 10579 | 7267 | 6513 |
| Hit rate | 55% | 59% | 60% | 52% |
| Armour on collision course avoided | 75% | 45% | 34% | 41% |
| Runs that aim | | 8 of 8 | 8 of 8 | 6 of 8 |

- The best so far has more points than the original in 2 of 8 runs: 604 with 12789 and 606 with 11046.
- The runs from random networks avoid more only because two of them spin, and spinners avoid most armour. Those that aim avoid 27%.

## When the avoiding is lost

"Both" means that the best player of a generation hits with 40%, aims ahead in 60% and avoids 60% of the armour in 40 games. Averages of the 8 runs:

| Generations | Both | Armour avoided | Points | Fitness in its training games | Fitness that 40 other games would give |
|---|---|---|---|---|---|
| 0 to 9 | 89% | 71% | 9882 | 6674 | 5255 |
| 20 to 29 | 42% | 53% | 7917 | 5611 | 4368 |
| 50 to 59 | 23% | 42% | 8087 | 6205 | 4600 |
| 70 to 79 | 4% | 30% | 6564 | 5797 | 3853 |
| 100 to 109 | 0% | 29% | 7219 | 5671 | 4272 |

- Run 608 found it again near the end, see below. In the other runs hardly any later player does both.
- **The fitness doesn't ask for this loss.** In other games, the players that replace the first ones have a lower fitness. In their own training games they don't, because these were lucky ones. So selection seems not to notice, even with 10 extra games. Whether the children of players that avoid armour also break more easily was not checked.

## Worth watching

The best ones of all trainings so far, chosen by how human they look: they aim, tap a turn key now and then, and either avoid armour or collect pickups on purpose. All were played under the rules of version 1.23.0, first in the usual 200 games and then in 1000 others. The list was made with both results known, so usual points may be a little lower:

| Run | Generation | Points in the 200 games | in 1000 others | Ship lost | Hit rate | Aims ahead | Armour avoided | Pickups taken / imaginary | Changes between left and right each second |
|---|---|---|---|---|---|---|---|---|---|
| `keepon-608` | 320 | 12070 | 11802 | 40% | 49% | 80% | 85% | 1.1 / 0.9 | 1.8 |
| `both-602` | 228 | 10969 | 11045 | 63% | 54% | 82% | 73% | 1.0 / 0.7 | 4.3 |
| `keepon-604` | 208 | 12789 | 13208 | 78% | 61% | 81% | 37% | 2.1 / 0.8 | 0.2 |
| `both-606` | 200 | 12198 | 12607 | 85% | 62% | 83% | 37% | 2.1 / 0.9 | 0.2 |
| `extra-607` | 161 | 11554 | 11795 | 87% | 62% | 84% | 35% | 2.0 / 0.8 | 0.1 |

Points in 1000 games have a standard error of 170 to 331, so the order of the last three is not certain. All other columns but the first one with points are from the 1000 games, the changes from 20.

Imaginary pickups are on the opposite side of the ship and show what chance collects. No player does everything: those that avoid armour collect little more than chance would, and those that collect leave the way of armour much less often.

- **`keepon-608`, 320** lives longest and loses its ship in only 40% of the games. It turns mostly to the right. It is the last generation of its run, so whether the run would have kept it is unknown.
- `both-602` and `both-606` are runs [without extra games](shot-limit.md#training-with-the-limit-and-the-hit-rate-reward). Generation 228 of `both-602` is the origin of all `keepon` runs. `extra-607` is one [with them](selection.md).

## Not checked

- Other players to start from, or smaller changes of the weights.
- More training games for each player, with new ones in every generation.
