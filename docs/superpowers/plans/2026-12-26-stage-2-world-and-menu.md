# Stage 2: Standalone World and Start Menu Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the window-bound game loop with a seeded world that any player can control, and make it playable from a start menu.

**Architecture:** The rules live in `world`, without clock, threads or Swing. A `Player` turns the state of a world into controls; keyboard, scripted player and network all implement it. The window steps and paints its world on Swing's thread only, so painting can't see a half-finished step.

**Tech Stack:** Java 25, Gradle, JUnit 5, Swing/Java2D, Omnius core 1.2.0 (`SeededRandom`, `Brain`)

**Spec:** `docs/superpowers/specs/2026-12-26-ai-player-design.md`

This plan also fixes the names that stages 3 to 5 use.

## Global Constraints

- Playfield 1280x900 units. One step is 1/60 s of game time. Same seed and controls: same game.
- `world` and `player` import nothing from `java.awt`, `javax.swing` or `ui`, read no clock, start no threads and have no mutable statics.
- `world` and `Senses` use `StrictMath` for sin, cos, atan2, asin and similar, so results are the same on every computer. `Math.sqrt`, `abs`, `min`, `max` and `floor` are exact and allowed.
- All randomness in `world` comes from `SeededRandom.derived(seed, stream, ...)`.
- Conventional Commits; regular merge commits; the branch is deleted after merging.
- The old packages `engine`, `logic` and `objects` stay untouched until Task 6 removes them.

## Packages

| Package `lu.unreal.asteroids...` | Holds |
|---|---|
| (root) | `Asteroids`: main, arguments |
| `world` | rules and state |
| `player` | `Player`, `SpinAndFirePlayer`, `BrainPlayer`, `Senses` |
| `ui` | window, menu, painting, keyboard |
| `training` | stage 4 |
| `ui.training` | stage 5 |

## Review Focus

- Both turn keys pressed, one released: the ship turns towards the one still held (Task 6).
- A key is held while the window loses focus: it must not stay pressed after returning (Task 6).
- An object sits exactly on, or crosses, a corner of the playfield: collisions work on all four sides (Tasks 1, 4).
- A shot destroys the last asteroid in the step in which it would touch the last ship: shots go first, so the ship survives and the next level starts (Task 4).
- The computer stalls for seconds: the game continues where it was instead of jumping ahead (Task 6).

## Order

Task 1, then 2 and 3 in parallel, then 4, then 5 and 6 in parallel. Parallel tasks share no files.

---

### Task 1: Geometry and shared types

**Files:** Create `world/Vector.java`, `world/Field.java`, `world/Polygons.java`, `world/Turn.java`, `world/Controls.java`, `player/Player.java` under `src/main/java/lu/unreal/asteroids/`. Tests: `FieldTest`, `PolygonsTest` in the same packages under `src/test/java`.

**Produces:**

```java
public record Vector(double x, double y) { plus(Vector), minus(Vector), times(double), length(), rotated(double angle) }
public final class Field {           // static helpers
    public static final double WIDTH = 1280, HEIGHT = 900;
    static double wrapX(double x), wrapY(double y);        // result in [0, WIDTH) and [0, HEIGHT)
    public static double deltaX(double from, double to), deltaY(double from, double to); // shortest way, may be negative
}
final class Polygons {               // polygons as double[] xs, double[] ys
    static boolean contains(double[] xs, double[] ys, double x, double y);
    static double firstHit(double[] xs, double[] ys, double x0, double y0, double x1, double y1); // 0..1 along the path, NaN if none; 0 if it starts inside
    static boolean touch(double[] axs, double[] ays, double[] bxs, double[] bys); // edges cross, or one contains the other
}
public enum Turn { LEFT, NONE, RIGHT }
public record Controls(Turn turn, boolean thrust, boolean fire) {
    public static final Controls IDLE;
    public static Controls of(Turn, boolean thrust, boolean fire); // returns one of 12 shared instances
}
public interface Player {
    Controls decide(World world);    // called once before each step; must not change the world
    default void reset() {}          // called before each new game
}
```

`World` does not exist yet; create it as an empty `public final class World {}` for Task 4 to fill.

- [ ] **Step 1: Write the failing tests**
  - `shortestWayCrossesTheEdge`: `deltaX(1270, 10) == 20`, `deltaX(10, 1270) == -20`, `deltaY(890, 5) == 15`.
  - `wrapsBothWays`: `wrapX(-5) == 1275`, `wrapX(1280) == 0`, `wrapY(905) == 5`.
  - `fastPathHitsSmallSquare`: a square from -5 to 5, path (-50,0) to (50,0) gives 0.45; path (-50,9) to (50,9) gives NaN; start (0,0) gives 0.
  - `touchFindsCrossingWithoutAnyVertexInside`: two long thin rectangles forming a plus touch; moved 100 apart they don't; a small square inside a large one touches in both argument orders.
- [ ] **Step 2:** `./gradlew test --tests '*FieldTest' --tests '*PolygonsTest'` fails to compile.
- [ ] **Step 3:** Implement. `contains` uses the even-odd rule of the old `CollisionUtils`.
- [ ] **Step 4:** Same command passes.
- [ ] **Step 5:** Commit `feat: add geometry for a wrapping playfield`.

### Task 2: Ship, weapons, shots, pickups

> Later change: the values below moved to `src/main/resources/balance.json`, read by `world.Rules`, and `Ship`, `Asteroid`, `Level.create` and `World` take the rules. A pickup shield now lasts until the first impact. The spec and the code are up to date; the numbers and signatures in Tasks 2 to 4 show the first version.

**Files:** Create `world/Ship.java`, `world/Weapon.java`, `world/WeaponType.java`, `world/Shot.java`, `world/Pickup.java`, `world/PickupType.java`. Tests: `ShipTest`, `WeaponTest`.

**Produces** (public read access; changing methods are package-private):

```java
public final class Ship {
    static final double[] HULL_X = {0, -6, 0, 6}, HULL_Y = {10, -10, -6, -10};
    Ship(double x, double y);                  // at rest, angle 0, shield up, basic weapon
    void step(Controls controls);              // turn, thrust, move, shield, weapon cooldown
    void fire(List<Shot> into);
    public double x(), y(), velocityX(), velocityY(), angle(); // angle in [0, 2 pi); forward is (-sin, cos)
    public boolean shielded(); public double shieldSecondsLeft(); public Weapon weapon();
    void raiseShield();                        // always restarts at 3 s
    void take(WeaponType type);
}
public enum WeaponType { BASIC, DOUBLE, GATLING, SPREAD } // label(), cooldown(), damage(), shotSeconds()
public final class Weapon { public WeaponType type(); public int ammo(); /* -1: unlimited */ public boolean ready(); }
public final class Shot { public double x(), y(), velocityX(), velocityY(); double previousX(), previousY(); int damage(); boolean expired(); void step(); }
public final class Pickup { public double x(), y(), angle(); public PickupType type(); void step(); }
public enum PickupType { DOUBLE, GATLING, SPREAD, SHIELD }
```

**Values:** turn 4.0 rad/s; thrust 400 units/s²; speed limited to 800 by scaling the velocity down; shield 3.0 s. Shots start at the gun mount (0, 11) with speed 300 plus the ship's velocity.

| Weapon | Label | Cooldown s | Damage | Lifetime s | Ammo | Pattern |
|---|---|---|---|---|---|---|
| BASIC | Basic Blaster | 0.25 | 20 | 2.0 | unlimited | 1 straight |
| DOUBLE | Double Blaster | 0.15 | 15 | 2.0 | 100 | offsets x +3 and -3, angles -0.05 and +0.05 |
| GATLING | Gatling Blaster | 0.075 | 12 | 2.0 | 100 | 1 straight |
| SPREAD | Spread Blaster | 0.75 | 10 | 0.75 | 100 | 5 shots, offsets x -2 to 2, spread evenly over pi/6 |

**Cooldown:** each step, `remaining = max(remaining - 1/60, -1/60)`. A shot is allowed when `remaining <= 1e-9` and then adds the cooldown. This carries the remainder over, so the average rate is exact. Each shot uses one ammo. Trying to fire with no ammo switches to BASIC, which can fire in the next step.

- [ ] **Step 1: Write the failing tests**
  - `fireRateIsExactOnAverage`: holding fire for 600 steps (10 s) gives 40 BASIC volleys, plus or minus 1; GATLING empties 100 ammo in 7.5 s, plus or minus 0.1 s.
  - `gatlingBeatsBasicInDamagePerSecond`: 12 / 0.075 > 20 / 0.25, read from `WeaponType`.
  - `speedIsLimited`: 600 steps of thrust end at a speed of 800, within 1e-6.
  - `forwardIsDownAtAngleZero`: one step of thrust gives velocityY > 0 and velocityX == 0.
  - `rightTurnIncreasesAngle`; `leftTurnFromZeroStaysInRange`: the angle after one step left is 2 pi - 4/60.
  - `shieldLastsThreeSeconds`: up after 179 steps, down after 181. `raisingAgainRestartsIt`: raised at step 120, still up at step 290.
  - `emptyWeaponFallsBackToBasic`: 21 volleys attempted with SPREAD end with type BASIC.
- [ ] **Step 2:** `./gradlew test --tests '*ShipTest' --tests '*WeaponTest'` fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Same command passes.
- [ ] **Step 5:** Commit `feat: add ship and weapons that run on game time`.

### Task 3: Asteroids and levels

**Files:** Create `world/AsteroidSize.java`, `world/Asteroid.java`, `world/Level.java`. Tests: `AsteroidTest`, `LevelTest`.

**Produces:**

```java
public enum AsteroidSize { HUGE, LARGE, MEDIUM, SMALL, TINY } // radius(), hp(), points(), smaller() (null for TINY)
public final class Asteroid {
    Asteroid(AsteroidSize size, double x, double y, double velocityX, double velocityY, double spin, SeededRandom random);
    void step();
    public double x(), y(), velocityX(), velocityY(), angle(), outerRadius(); // outerRadius: farthest corner
    public AsteroidSize size(); public int corners();
    public double cornerX(int i), cornerY(int i);  // relative to the centre, rotated
    double[] outlineX(), outlineY();                // the same as arrays, for Polygons
    boolean damage(int amount);                     // true if destroyed
    void split(SeededRandom random, List<Asteroid> into);
}
final class Level {
    static int largeAsteroids(int level), hugeAsteroids(int level); static double speedFactor(int level);
    static List<Asteroid> create(long seed, int level); // uses SeededRandom.derived(seed, 1, level) only
}
```

**Values** (HUGE to TINY): radius 75, 50, 25, 12.5, 5; hp 150, 75, 40, 25, 10; points 50, 75, 100, 125, 150. Shape: 6 to 16 corners, evenly spaced, each at radius times 1 to 1.5. Splitting: angle a in 0..pi, two of the next size at +10 and -10 along a, each with the parent's velocity plus 0..65 outwards along a. Spin -1..1 rad/s.

**Levels:** large `min(12, 3 + level)`, huge `min(3, level / 3)`, speed factor `min(2, 1 + 0.1 * (level - 1))`. Each velocity component is uniform in ±55 (large) or ±50 (huge) times the factor. Positions are drawn again until the centre is at least 200 plus `outerRadius` away from (640, 450), measured with `Field.delta`.

- [ ] **Step 1: Write the failing tests**
  - `levelsGetHarder`: levels 1, 3, 9, 20 have 4, 6, 12, 12 large, 0, 1, 3, 3 huge and factors 1.0, 1.2, 1.8, 2.0.
  - `sameSeedAndLevelGiveTheSameAsteroids`, `otherLevelOrSeedDiffers`: compare positions, velocities and corners exactly.
  - `nothingStartsNearTheShip`: 200 seeds at level 9, no corner within 200 of the centre.
  - `asteroidsMoveInAllDirections`: over 200 seeds at level 1, each of the four sign combinations has 20 to 30 percent.
  - `splitsIntoTwoSmallerOnes`: HUGE gives two LARGE, TINY gives none.
- [ ] **Step 2:** `./gradlew test --tests '*AsteroidTest' --tests '*LevelTest'` fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Same command passes.
- [ ] **Step 5:** Commit `feat: add seeded levels that get harder`.

### Task 4: World

**Files:** Modify `world/World.java`. Tests: `WorldTest`, `WorldDeterminismTest`; helper `src/test/java/lu/unreal/asteroids/world/Worlds.java` to build worlds with chosen objects.

**Produces:**

```java
public final class World {
    public static final int RULES_VERSION = 1;      // raise whenever a seeded game can turn out differently
    public static final double STEP_SECONDS = 1.0 / 60;
    public static final int NORMAL_EXTRA_SHIPS = 3; // 4 ships in total, as before
    public World(long seed, int extraShips);        // level 1 exists right away
    public void step(Controls controls);            // does nothing once the game is over
    public boolean gameOver();
    public long seed(); public long steps(); public double seconds(); public int level(), score(), extraShips();
    public long shotsFired(), shotsHit(), lastHitStep(); // lastHitStep: 0 before the first hit
    public Ship ship();                             // never null; the wreck's last state after game over
    public Controls lastControls();                 // for drawing the engine flame
    public List<Asteroid> asteroids(); public List<Shot> shots(); public List<Pickup> pickups(); // unmodifiable views
}
```

**Order of a step:** asteroids move; shots move and hit; pickups move and are taken (distance below 25); the ship moves and is tested against all asteroids; the ship fires; if no asteroids are left and the game is not over, the next level starts.

- A shot's path in the step is tested relative to the asteroid's movement. It hits the asteroid it reaches first and is used up. The parts of an asteroid that breaks can be hit from the next step on.
- Destroying an asteroid adds its points, rolls a pickup at its place, then splits it.
- The ship is tested where it is after its move, and along its path in the step relative to the asteroid's movement. The path is left out if the shield was still up when the step began.
- Losing a ship: if extra ships are left, one fewer and a new `Ship` at (640, 450); otherwise the game is over. A new level also places a new ship and removes shots and pickups.
- Pickup roll from stream `derived(seed, 2)`: below 0.04 a weapon (40% DOUBLE, 35% GATLING, 25% SPREAD; velocity ±15, spin ±1), below 0.07 a shield (velocity ±30, spin ±1.5). Splitting uses `derived(seed, 3)`.
- All tests of position use `Field.delta`, so everything works across edges.

- [ ] **Step 1: Write the failing tests**
  - `sameSeedAndControlsGiveTheSameGame`: two worlds with pseudo-random controls for 10,000 steps have equal scores, positions and levels at every 100th step; also when run on two threads at once.
  - `levelLayoutDoesNotDependOnThePlayer`: level 2 of seed 7 is equal after two different ways of clearing level 1.
  - `gameOverIsFinal`: after game over with shots in flight and one asteroid about to be hit, 600 more steps change neither score, level nor steps.
  - `lastAsteroidDestroyedBeforeItTouchesTheLastShip`: `gameOver()` is false and `level() == 2`. Both cannot be lost in one step, because shots go first and a crash does not destroy the asteroid.
  - `shotHitsAcrossTheEdge`, `shipCollidesAcrossTheCorner`, `pickupIsTakenAcrossTheEdge`.
  - `fastShotDoesNotSkipTinyAsteroid`: a shot at 1,100 units/s towards a TINY one hits it for 20 different starting offsets.
  - `shipTouchedBetweenItsCornersIsLost`: a TINY asteroid overlapping only a hull edge.
  - `FastShipTest`: at 800 units/s the ship cannot skip a TINY asteroid, at rest, coming towards it, or across the edge.
  - `shieldBlocksCollisions`, `shieldPickupRestartsShield`, `fourShipsInTotal`.
- [ ] **Step 2:** `./gradlew test --tests '*WorldTest' --tests '*WorldDeterminismTest'` fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Same command passes.
- [ ] **Step 5:** Commit `feat: add a seeded world without window and clock`.

### Task 5: Senses, scripted player and network player

**Files:** Create `player/Senses.java`, `player/SpinAndFirePlayer.java`, `player/BrainPlayer.java`. Tests: `SensesTest`, `SpinAndFirePlayerTest`, `BrainPlayerTest`.

**Produces:**

```java
public final class Senses {
    public static final int INPUTS = 28, OUTPUTS = 3;
    public static final List<String> INPUT_LABELS, OUTPUT_LABELS; // outputs: "turn", "thrust", "fire"
    public void read(World world, double[] inputs);               // fills all 28, creates no objects (StrictMath.sin and cos do inside the JDK)
}
public final class SpinAndFirePlayer implements Player {}         // always Controls.of(RIGHT, false, true)
public final class BrainPlayer implements Player { public BrainPlayer(Genome genome); public Brain brain(); }
```

**Inputs.** Forward is the ship's nose; right is the side a right turn moves the nose to. `near(d) = 200 / (200 + d)`, where d is the distance to the asteroid's centre minus `outerRadius()`, at least 0. `clamp` limits to -1..1.

| Index | Input |
|---|---|
| 0-15 | For 8 sectors of 45°, the first centred on the nose, then clockwise as seen by turning right: `near(d)` of the nearest asteroid, and its closing speed `clamp(v / 300)`, positive when approaching. An asteroid counts in every sector it covers. Empty sector: 0, 0 |
| 16-20 | Nearest asteroid overall: sine and cosine of its bearing (right is positive), `near(d)`, speed relative to the ship across the line of sight `clamp(v / 300)` (positive: its bearing moves clockwise), `size.radius() / 75` |
| 21-22 | Own speed forwards and to the right, `clamp(v / 400)` |
| 23 | 1 while a pickup shield is held, otherwise the share left of the time of a new ship's shield |
| 24 | 1 if the weapon is ready, otherwise 0 |
| 25-27 | Nearest pickup: sine and cosine of its bearing, `near(distance)`; all 0 if there is none |

**Outputs** (TANH): turn below -0.3 is left, above 0.3 right; thrust and fire are on above 0. `BrainPlayer.reset()` resets the brain. Its constructor rejects genomes with other input or output counts.

- [ ] **Step 1: Write the failing tests**
  - `turningShipAndFieldTogetherChangesNothing`: turning the ship by whole steps and everything else by the same angle about it leaves the 28 inputs equal within 1e-9.
  - `seesAcrossTheEdge`: ship at x 1270 heading right, asteroid at x 30: sector 0 sees it.
  - `asteroidOnTheRightHasPositiveSine`; `approachingAsteroidHasPositiveClosingSpeed`.
  - `allInputsAreWithinOne`: 50 random games of 3,600 steps, every value finite and in -1..1.
  - `brainPlayerRepeatsAGameExactly`: the same genome and seed twice, after `reset()`, give the same score and steps.
- [ ] **Step 2:** `./gradlew test --tests 'lu.unreal.asteroids.player.*'` fails.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Same command passes.
- [ ] **Step 5:** Commit `feat: let scripted players and networks control the ship`.

### Task 6: Window, menu and playing

**Files:** Create `ui/GameWindow.java`, `ui/MenuPanel.java`, `ui/PlayPanel.java`, `ui/WorldPainter.java`, `ui/KeyboardPlayer.java`, `ui/StepClock.java`. Rewrite `Asteroids.java`. Delete packages `engine`, `logic`, `objects`. Correct the architecture part of `CLAUDE.md`. Tests: `KeyboardPlayerTest`, `StepClockTest`, `WorldPainterTest`.

**Produces:**

```java
public final class GameWindow extends JFrame { public GameWindow(int width, int height); public void showScreen(JComponent screen); public void showMenu(); }
public final class WorldPainter { public void paint(Graphics2D g, World world, int width, int height); } // scales, keeps the shape, black bars; also draws score, level, ships, weapon
public final class KeyboardPlayer implements Player { void pressed(int keyCode); void released(int keyCode); void releaseAll(); }
public final class StepClock { public int dueSteps(long nowNanos); public void restart(); } // at most 5 per call, the rest is dropped
```

- Everything runs on Swing's thread. A Swing `Timer` with a 10 ms delay asks `StepClock` how many steps are due, runs `world.step(player.decide(world))` that often and repaints. No other thread touches a visible world.
- Looks follow the old `render` methods: colours by asteroid size, yellow flame and shots, shield circle, pickup icons, 100 stars. Objects crossing an edge are drawn on both sides. The stars use a fixed seed.
- Keys: Up/W thrust, Left/A, Right/D, Space fire, Escape pause. The turn key pressed last wins; releasing it returns to the other one if still held.
- Pause (Escape or lost focus) offers "Continue" and "Menu". Focus coming back does not continue by itself. Game over shows the score with "Play again" and "Menu". Each game gets a random seed.
- The menu shows "Play" and "Quit". Stage 5 adds the training entries.
- `Asteroids [WIDTHxHEIGHT]` keeps setting the window size, default 1280x900.

- [ ] **Step 1: Write the failing tests**
  - `KeyboardPlayerTest`: `releasingOneTurnKeyReturnsToTheOther`; `releaseAllForgetsHeldKeys`; WASD and arrow keys give the same controls.
  - `StepClockTest`: 1 s in 100 calls of 10 ms gives 60 steps, plus or minus 1; a 10 s gap gives 5 steps and none are caught up later.
  - `WorldPainterTest` (headless, on a `BufferedImage`): 1280x900 and 1920x900 images are painted without error; the bars of the second are black; an asteroid at x 5 leaves its colour on both sides.
- [ ] **Step 2:** `./gradlew test --tests 'lu.unreal.asteroids.ui.*'` fails.
- [ ] **Step 3:** Implement, then delete the old packages.
- [ ] **Step 4:** `./gradlew build` passes. `git grep -nE 'java.awt|javax.swing|currentTimeMillis|nanoTime' src/main/java/lu/unreal/asteroids/world src/main/java/lu/unreal/asteroids/player` finds nothing.
- [ ] **Step 5:** Start with `./gradlew run`. Play until game over; try pause, minimise and restore, resize, play again, menu, quit. Report what was seen.
- [ ] **Step 6:** Commit `feat: add a start menu and play on the seeded world`.
