# Stage 5: Training Window Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Watch players evolve: the best of each generation plays live beside its network and a chart, with a history of all generations, from the start menu.

**Architecture:** `TrainingScreen` holds a `TrainingService` and four parts that only know `GenerationRecord`s. Which player is shown is decided by `ReplayChoice`, a plain class without Swing. Replays run on Swing's thread, training on its own threads.

**Tech Stack:** Java 25, Swing/Java2D, Omnius viewer 1.2.0 (`GenomeView`), JUnit 5

**Spec:** `docs/superpowers/specs/2026-12-26-ai-player-design.md`

Names come from the stage 2 and stage 4 plans.

## Global Constraints

- Training never waits for the display. Losing focus does not pause training or the replay.
- The live view repeats the player's first training game exactly: `Seeds.training(runSeed, generation, 0)`. Watching from the history uses `Seeds.test(0)`.
- All Swing work and all visible worlds are on Swing's thread; listener calls arrive through `invokeLater`.
- Reading, writing, creating, opening and closing runs never happens on Swing's thread.
- No generation is left out of the history or the chart.

## Review Focus

- A run with no finished generation yet: every part shows an empty state instead of failing (Tasks 1 to 4).
- Thousands of generations: chart and table stay quick (Tasks 2, 3).
- The window is closed during a generation or a save: it closes within 2 seconds and the run can continue (Task 4).
- A run that is damaged or open elsewhere: a message, then back to the list (Task 4).
- Generations finish faster than replays: the newest is shown next, older ones are skipped without a queue (Task 1).

## Order

Tasks 1, 2 and 3 in parallel, then 4, then 5. Parallel tasks share no files.

---

### Task 1: Replay

**Files:** Create `ui/training/ReplayChoice.java`, `ui/training/ReplayPanel.java`. Tests: `ReplayChoiceTest`, `ReplayPanelTest`.

**Produces:**

```java
public record Replay(GenerationRecord record, long seed, boolean fromHistory) {}
public final class ReplayChoice {                // no Swing
    ReplayChoice(long runSeed);
    void generationFinished(GenerationRecord record);
    Optional<Replay> current();
    boolean replayEnded();                       // true if there is something to play next
    void older(); void newer(); void latest(); void watch(GenerationRecord record);
    boolean followingLatest();
}
public final class ReplayPanel extends JPanel { public ReplayPanel(ReplayChoice choice, GenomeView networkView); public void choiceChanged(); public void close(); }
```

- Following the latest: the running replay finishes first, then the newest generation plays. If there is no newer one, the same replay starts again.
- `older`, `newer` and `watch` switch at once and stop following; that player repeats until another choice. `latest` follows again. `newer` on the newest generation does nothing.
- The panel uses `TrainingGame`, `BrainPlayer`, `StepClock` and `WorldPainter`. It calls `networkView.showBrain` once per repaint and sets the labels from `Senses`. A caption shows generation, score and whether it is a training or a test field. One second passes between replays.

- [ ] **Step 1: Write the failing tests**
  - `newestPlaysNextWithoutQueue`: generations 1 to 5 finish during a replay of 0; then 5 plays.
  - `steppingBackStaysThere`: after `older()`, new generations do not change `current()`; `latest()` does.
  - `liveUsesTrainingFieldAndHistoryUsesTestField`: check both seeds.
  - `emptyRunHasNothingToShow`; `panelPaintsWithoutAnyGeneration` (headless image).
- [ ] **Step 2:** `./gradlew test --tests '*Replay*'` fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Same command passes.
- [ ] **Step 5:** Commit `feat: replay the best player of a generation`.

### Task 2: Chart

**Files:** Create `ui/training/ProgressChart.java`, `ui/training/ChartScale.java`. Test: `ProgressChartTest`.

**Produces:** `ProgressChart extends JComponent` with `setHistory(List<GenerationRecord>)`, `add(GenerationRecord)`, `setSelected(int generation)`, `onSelect(IntConsumer)`.

- Two lines, test score and average fitness, with a legend, axis labels and round tick values; the champion is marked. Before choosing colours, the implementer loads the `dataviz` skill. Dark background like the game.
- With more generations than pixels, each column draws its minimum and maximum. Hovering shows generation and values; clicking selects the nearest generation.

- [ ] **Step 1: Write the failing tests:** `clickFindsTheNearestGeneration`; `ticksAreRound` (0 to 8,430 gives steps of 1, 2 or 5 times a power of ten); `emptyAndSingleGenerationArePainted`; `tenThousandGenerationsPaintQuickly` (below 100 ms after a warm-up).
- [ ] **Step 2:** `./gradlew test --tests '*ProgressChartTest'` fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Same command passes. Save a sample picture and look at it.
- [ ] **Step 5:** Commit `feat: show training progress as a chart`.

### Task 3: History

**Files:** Create `ui/training/HistoryPanel.java`, `ui/training/HistoryTableModel.java`. Test: `HistoryTableModelTest`.

**Produces:** `HistoryPanel extends JPanel` with `setHistory(List<GenerationRecord>)`, `add(GenerationRecord)`, `select(int generation)`, `onSelect(IntConsumer)`, `onWatch(Consumer<GenerationRecord>)`.

- Columns: Generation, Test score, Average fitness, Network ("9 nodes, 31 links": hidden nodes and enabled connections). Sorted by generation, newest first; clicking a header of the first two columns sorts. The champion is marked. "Watch" or a double click watches the selected row.
- New generations keep the selection and the scroll position.

- [ ] **Step 1: Write the failing tests:** `newestFirstByDefault`, `sortsByTestScore`, `marksTheChampion`, `selectionSurvivesNewGenerations`, `describesTheNetwork`.
- [ ] **Step 2:** `./gradlew test --tests '*HistoryTableModelTest'` fails.
- [ ] **Step 3:** Implement with `JTable`.
- [ ] **Step 4:** Same command passes.
- [ ] **Step 5:** Commit `feat: list the best player of every generation`.

### Task 4: Training screen and menu

**Files:** Create `ui/training/TrainingScreen.java`, `ui/training/NewTrainingPanel.java`, `ui/training/RunListPanel.java`. Modify `ui/MenuPanel.java`, `ui/GameWindow.java`, `README.md`, `CLAUDE.md`. Test: `NewTrainingPanelTest`, `TrainingScreenTest`.

- **Menu:** Play, New training, Continue training, Quit.
- **New training:** name (default "Training" with the date), seed (random, can be changed), population 150, games per player 5. Invalid input is shown next to the field. Creating the run opens its screen and starts training.
- **Continue training:** name, generation and date, newest first; a note if there are none. Opening shows the run paused; Start continues it. Changed rules show the warning first.
- **Screen:** replay on the left; network above chart or history on the right, switched with tabs. Below: "Training: gen 57, 312 of 750 games", Start or Pause, Older, Newer, Latest, Menu. While pausing, the button says "Pausing after this generation". A failed save shows a red line until saving works again.
- Selecting a point in the chart selects the row in the history, and the other way round.
- Menu and closing the window close the service in the background, showing "Saving...". Menu waits until the run is closed, so that it can be opened again. Closing the window gives up waiting after 2 seconds and exits; the run stays valid because saves are replaced in one move.
- `--runs-dir PATH` also works when starting the window, default `RunFolder.defaultRoot()`.

- [ ] **Step 1: Write the failing tests:** `rejectsBadInput` (empty name, population 1, letters as seed), `chartAndHistorySelectTogether`, `saveFailureIsShownAndCleared`, `emptyRunIsShown`, `closingDuringAGenerationReturnsQuickly`. Use a fake service where no real training is needed.
- [ ] **Step 2:** `./gradlew test --tests 'lu.unreal.asteroids.ui.training.*'` fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** `./gradlew build` passes.
- [ ] **Step 5:** Commit `feat: watch players evolve in the training window`.

### Task 5: Check it as the owner would

- [ ] **Step 1:** With a separate runs folder (`--runs-dir`), train for a few minutes with the window open. Step back, sort, watch generation 0 and the champion, click in the chart, pause, close during a generation, continue. Save screenshots.
- [ ] **Step 2:** Start the zip from `./gradlew distZip` in a new folder and play one normal game.
- [ ] **Step 3:** Fix what is wrong, each with a test where one is possible. Report the rest honestly.
- [ ] **Step 4:** Hand over to the performance teammate for stage 3, Task 5.
