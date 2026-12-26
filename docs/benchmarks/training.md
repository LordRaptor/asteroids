# Training settings

Measured on 2026-12-26 with rules version 3, population 150 and 5 games per player. Runs in a table had the same number of game steps, not the same time or generations. Each cell is the average of 3 seeds, with the lowest and highest in brackets. Scores come from games that were used neither for training nor to choose the best player.

## Why training stalled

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

## Check from the start, with three other seeds

| Settings | Points of the best player | Average fitness of all players |
|---|---|---|
| before | 5678 (5108-5965) | 2700 (2473-2978) |
| `weightNudge` 0.3, `replaceWeightProbability` 0.02 | 7057 (6427-7759) | 5006 (4968-5028) |

These two values are now the defaults. The runs had 110 million steps each, which is 32 to 44 generations.

## What did not help

- Steadier species: a smaller threshold step keeps 4 to 19 species instead of 1 to 80, but the scores were no better.
- Letting the 5 best players of a generation play the test games instead of one: about 100 points more over 39 runs, which can be chance.

## What limits the players now

Measured with the best players of the stalled runs: level 1 holds 7900 points, and they rarely finish it. In 19 to 31% of their games they fail to hit the last small asteroids for 20 seconds, which ends the game. The score of one player varies by 2100 to 4200 points from game to game, so the average of 10 test games is off by about 1000.
