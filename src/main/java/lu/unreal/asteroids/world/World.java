package lu.unreal.asteroids.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import lu.unreal.omnius.neat.SeededRandom;

/**
 * One game, with levels or of {@linkplain GameMode#SURVIVAL survival}. It has no clock of its own: every call of
 * {@link #step} advances it by {@link #STEP_SECONDS}. The same seed and controls always give the same game. Not
 * thread-safe, but any number of worlds can run side by side.
 */
public final class World {
    /**
     * The version of the code that plays by the {@link Rules}. Raise it whenever a seeded game can turn out differently
     * than before with the same rules. A new value in {@code balance.json} does not count: whoever wants to
     * repeat a game later must store its rules.
     */
    public static final int RULES_VERSION = 4;
    private static final int STEPS_PER_SECOND = 60;
    /** The game time that passes in one step. */
    public static final double STEP_SECONDS = 1.0 / STEPS_PER_SECOND;

    /** So few that a world stays small however long its game is. */
    static final int MOST_ASTEROID_POINTS = 20;

    // Stream 1 belongs to Level.
    private static final long PICKUP_STREAM = 2;
    private static final long SPLIT_STREAM = 3;
    private static final long ARMOURED_STREAM = 4;
    private static final long SURVIVAL_STREAM = 5;

    private static final double PICKUP_DISTANCE = 25;

    private final Rules rules;
    private final GameMode mode;
    private final long seed;
    private final SeededRandom pickupRandom;
    private final SeededRandom splitRandom;
    private final SeededRandom armouredRandom;
    private final SeededRandom survivalRandom;
    private final List<Asteroid> asteroids;
    private final List<Shot> shots;
    private final List<Pickup> pickups;
    private final List<Asteroid> asteroidsView;
    private final List<Shot> shotsView;
    private final List<Pickup> pickupsView;
    /** Parts of asteroids that broke in this step. Later shots of the same step pass them. */
    private final List<Asteroid> newParts = new ArrayList<>();
    private final double[] hullX = new double[Ship.HULL_X.length];
    private final double[] hullY = new double[Ship.HULL_Y.length];

    private Ship ship;
    private Controls lastControls = Controls.IDLE;
    private boolean gameOver;
    private int extraShips;
    private int level;
    /** The value of {@link #steps} when the level started. */
    private long levelStart;
    /** How many armoured asteroids have entered in this level. */
    private int armouredEntered;
    private int score;
    private long steps;
    private long shotsFired;
    private long shotsHit;
    private long lastHitStep;
    private PickupPoints lastPickupPoints;
    /** The newest is the last. */
    private final Deque<AsteroidPoints> asteroidPoints = new ArrayDeque<>(MOST_ASTEROID_POINTS);

    /** Starts a game with level 1 and the {@linkplain Rules#standard() standard rules}. */
    public World(long seed, int extraShips) {
        this(seed, extraShips, Rules.standard());
    }

    /**
     * Starts a game with level 1.
     *
     * @param seed decides everything that is random
     * @param extraShips how many ships can be lost before the last one
     * @param rules the balance of the game
     */
    public World(long seed, int extraShips, Rules rules) {
        this(seed, extraShips, rules, 1);
    }

    /**
     * Starts a game at a later level, with the asteroids that this level always has with this seed.
     *
     * @param level the first level, from 1
     */
    public World(long seed, int extraShips, Rules rules, int level) {
        this(seed, extraShips, rules, GameMode.LEVELS, level, newShip(rules), Level.create(rules, seed, level),
                List.of(), List.of());
    }

    /** Starts a {@linkplain GameMode#SURVIVAL survival} game, which has only one ship. */
    public static World survival(long seed, Rules rules) {
        World world = new World(seed, 0, rules, GameMode.SURVIVAL, 1, newShip(rules), List.of(), List.of(), List.of());
        for (int i = 0; i < rules.survival.atStart(); i++) {
            world.asteroids.add(Level.onEdge(rules, world.ship, world.survivalRandom));
        }
        return world;
    }

    /** Starts a game at level 1 with chosen objects, for tests. */
    World(long seed, int extraShips, Rules rules, Ship ship, List<Asteroid> asteroids, List<Shot> shots,
          List<Pickup> pickups) {
        this(seed, extraShips, rules, GameMode.LEVELS, 1, ship, asteroids, shots, pickups);
    }

    private World(long seed, int extraShips, Rules rules, GameMode mode, int level, Ship ship,
                  List<Asteroid> asteroids, List<Shot> shots, List<Pickup> pickups) {
        if (level < 1) {
            throw new IllegalArgumentException("level must be at least 1: " + level);
        }
        if (extraShips < 0) {
            throw new IllegalArgumentException("extraShips must not be negative: " + extraShips);
        }
        this.rules = rules;
        this.mode = mode;
        this.seed = seed;
        this.extraShips = extraShips;
        this.level = level;
        this.ship = ship;
        this.asteroids = new ArrayList<>(asteroids);
        this.shots = new ArrayList<>(shots);
        this.pickups = new ArrayList<>(pickups);
        asteroidsView = Collections.unmodifiableList(this.asteroids);
        shotsView = Collections.unmodifiableList(this.shots);
        pickupsView = Collections.unmodifiableList(this.pickups);
        pickupRandom = SeededRandom.derived(seed, PICKUP_STREAM);
        splitRandom = SeededRandom.derived(seed, SPLIT_STREAM);
        armouredRandom = SeededRandom.derived(seed, ARMOURED_STREAM);
        survivalRandom = SeededRandom.derived(seed, SURVIVAL_STREAM);
    }

    private static Ship newShip(Rules rules) {
        return new Ship(rules, Level.START_X, Level.START_Y);
    }

    /** Advances the game by one step. Does nothing once the game is over. */
    public void step(Controls controls) {
        Objects.requireNonNull(controls, "controls");
        if (gameOver) {
            return;
        }
        steps++;
        lastControls = controls;
        for (Asteroid asteroid : asteroids) {
            asteroid.step();
        }
        stepShots();
        stepPickups();
        boolean wasShielded = ship.shielded();
        ship.step(controls);
        if (!ship.shielded()) {
            collide(!wasShielded);
            if (gameOver) {
                return;
            }
        }
        if (controls.fire()) {
            int before = shots.size();
            ship.fire(shots);
            shotsFired += shots.size() - before;
        }
        if (mode == GameMode.SURVIVAL) {
            survive();
        } else if (asteroids.isEmpty()) {
            startNextLevel();
        } else {
            letArmouredEnter();
        }
    }

    /** Rewards the time and lets asteroids enter, no matter how many there are. */
    private void survive() {
        if (steps % STEPS_PER_SECOND == 0) {
            score += rules.survival.pointsPerSecond();
        }
        if (steps % rules.survival.stepsBetween() == 0) {
            asteroids.add(Level.entering(rules, ship, survivalRandom));
        }
        letArmouredEnter();
    }

    private void letArmouredEnter() {
        Rules.ArmouredRules armoured = rules.armoured;
        if (armoured != null
                && (mode == GameMode.SURVIVAL
                        || level >= armoured.firstLevel() && armouredEntered < armoured.perLevel())
                && steps - levelStart >= armoured.firstStep() + armouredEntered * armoured.stepsBetween()) {
            armouredEntered++;
            asteroids.add(Level.armoured(rules, level, ship, armouredRandom));
        }
    }

    private void stepShots() {
        for (Iterator<Shot> iterator = shots.iterator(); iterator.hasNext(); ) {
            Shot shot = iterator.next();
            shot.step();
            Asteroid target = firstHit(shot);
            if (target != null) {
                hit(target, shot.damage());
            }
            if (target != null || shot.expired()) {
                shot.gone();
                iterator.remove();
            }
        }
        asteroids.addAll(newParts);
        newParts.clear();
    }

    /** Returns the asteroid that the shot reached first during this step, or {@code null}. */
    private Asteroid firstHit(Shot shot) {
        Asteroid first = null;
        double firstTime = Double.POSITIVE_INFINITY;
        for (Asteroid asteroid : asteroids) {
            // The path as seen from the asteroid, which has moved too.
            double pathX = (shot.velocityX() - asteroid.velocityX()) * STEP_SECONDS;
            double pathY = (shot.velocityY() - asteroid.velocityY()) * STEP_SECONDS;
            double startX = Field.deltaX(asteroid.x() - asteroid.velocityX() * STEP_SECONDS, shot.previousX());
            double startY = Field.deltaY(asteroid.y() - asteroid.velocityY() * STEP_SECONDS, shot.previousY());
            double reach = asteroid.outerRadius() + Math.abs(pathX) + Math.abs(pathY);
            if (startX * startX + startY * startY > reach * reach) {
                continue;
            }
            double time = asteroid.entering()
                    ? EntryCollisions.firstHit(asteroid, startX, startY, shot.velocityX() * STEP_SECONDS,
                            shot.velocityY() * STEP_SECONDS)
                    : Polygons.firstHit(asteroid.outlineX(), asteroid.outlineY(),
                            startX, startY, startX + pathX, startY + pathY);
            if (time < firstTime) { // false for NaN
                firstTime = time;
                first = asteroid;
            }
        }
        return first;
    }

    private void hit(Asteroid asteroid, int damage) {
        shotsHit++;
        lastHitStep = steps;
        if (asteroid.damage(damage)) {
            reward(asteroid);
            asteroids.remove(asteroid);
            dropPickup(asteroid.leavesX(), asteroid.leavesY());
            asteroid.split(splitRandom, newParts);
        }
    }

    /** Gives the points for a destroyed asteroid. */
    private void reward(Asteroid asteroid) {
        score += asteroid.points();
        if (asteroidPoints.size() == MOST_ASTEROID_POINTS) {
            asteroidPoints.removeFirst();
        }
        asteroidPoints.addLast(new AsteroidPoints(asteroid.leavesX(), asteroid.leavesY(), asteroid.points(), steps));
    }

    private void dropPickup(double x, double y) {
        double roll = pickupRandom.nextDouble();
        if (roll < rules.weaponChance) {
            double kind = pickupRandom.nextDouble();
            PickupType type = kind < rules.doubleBelow ? PickupType.DOUBLE
                    : kind < rules.gatlingBelow ? PickupType.GATLING : PickupType.SPREAD;
            addPickup(type, x, y, 15, 1);
        } else if (roll < rules.weaponChance + rules.shieldChance) {
            addPickup(PickupType.SHIELD, x, y, 30, 1.5);
        }
    }

    private void addPickup(PickupType type, double x, double y, double maxSpeed, double maxSpin) {
        double velocityX = Asteroid.between(pickupRandom, -maxSpeed, maxSpeed);
        double velocityY = Asteroid.between(pickupRandom, -maxSpeed, maxSpeed);
        double spin = Asteroid.between(pickupRandom, -maxSpin, maxSpin);
        pickups.add(new Pickup(type, x, y, velocityX, velocityY, spin));
    }

    private void stepPickups() {
        for (Iterator<Pickup> iterator = pickups.iterator(); iterator.hasNext(); ) {
            Pickup pickup = iterator.next();
            pickup.step();
            double x = Field.deltaX(ship.x(), pickup.x());
            double y = Field.deltaY(ship.y(), pickup.y());
            if (x * x + y * y < PICKUP_DISTANCE * PICKUP_DISTANCE) {
                pickup.type().giveTo(ship);
                int points = rules.points(pickup.type());
                score += points;
                lastPickupPoints = new PickupPoints(pickup.type(), pickup.x(), pickup.y(), points, steps);
                iterator.remove();
            }
        }
    }

    /**
     * Tests the ship's outline against all asteroids. If the ship holds a shield, all that touch it are destroyed
     * without leaving anything, and the shield is used up. Otherwise the ship is lost.
     *
     * @param wholeStep whether to test the way that the ship and the asteroids took in this step too, not only where
     *        they are now
     */
    private void collide(boolean wholeStep) {
        double sin = ship.sin();
        double cos = ship.cos();
        boolean shield = ship.holdsShield();
        for (Iterator<Asteroid> iterator = asteroids.iterator(); iterator.hasNext(); ) {
            Asteroid asteroid = iterator.next();
            if (!shipTouches(asteroid, sin, cos, wholeStep)) {
                continue;
            }
            if (!shield) {
                loseShip();
                return;
            }
            reward(asteroid);
            iterator.remove();
            ship.loseShield();
        }
    }

    private boolean shipTouches(Asteroid asteroid, double sin, double cos, boolean wholeStep) {
        double x = Field.deltaX(asteroid.x(), ship.x());
        double y = Field.deltaY(asteroid.y(), ship.y());
        // The ship's path as seen from the asteroid. It comes from the velocities, not from an earlier position,
        // so it cannot lead from a lost ship to the new one.
        double pathX = wholeStep ? (ship.velocityX() - asteroid.velocityX()) * STEP_SECONDS : 0;
        double pathY = wholeStep ? (ship.velocityY() - asteroid.velocityY()) * STEP_SECONDS : 0;
        double reach = asteroid.outerRadius() + Ship.HULL_RADIUS;
        if (squaredDistanceToPath(x, y, pathX, pathY) > reach * reach) {
            return false;
        }
        for (int i = 0; i < hullX.length; i++) {
            hullX[i] = x + Ship.HULL_X[i] * cos - Ship.HULL_Y[i] * sin;
            hullY[i] = y + Ship.HULL_X[i] * sin + Ship.HULL_Y[i] * cos;
        }
        if (asteroid.entering()) {
            return EntryCollisions.touch(asteroid, hullX, hullY)
                    || wholeStep && EntryCollisions.touchOnPath(asteroid, hullX, hullY,
                            ship.velocityX() * STEP_SECONDS, ship.velocityY() * STEP_SECONDS);
        }
        return Polygons.touch(hullX, hullY, asteroid.outlineX(), asteroid.outlineY())
                || wholeStep && Polygons.touchOnPath(hullX, hullY, asteroid.outlineX(), asteroid.outlineY(),
                        pathX, pathY);
    }

    /** Returns how close a straight path that ends at (x, y) comes to (0, 0), squared. */
    private static double squaredDistanceToPath(double x, double y, double pathX, double pathY) {
        double squaredLength = pathX * pathX + pathY * pathY;
        double back = squaredLength == 0 ? 0
                : Math.max(0, Math.min(1, (x * pathX + y * pathY) / squaredLength));
        double closestX = x - back * pathX;
        double closestY = y - back * pathY;
        return closestX * closestX + closestY * closestY;
    }

    private void loseShip() {
        if (extraShips == 0) {
            gameOver = true;
        } else {
            extraShips--;
            ship = newShip(rules);
        }
    }

    private void startNextLevel() {
        level++;
        levelStart = steps;
        armouredEntered = 0;
        shots.clear();
        pickups.clear();
        asteroids.addAll(Level.create(rules, seed, level));
        boolean heldShield = ship.holdsShield();
        ship = newShip(rules);
        if (heldShield) {
            ship.takeShield();
        }
    }

    public boolean gameOver() {
        return gameOver;
    }

    public long seed() {
        return seed;
    }

    /** The steps played so far. */
    public long steps() {
        return steps;
    }

    /** The game time played so far. */
    public double seconds() {
        return steps * STEP_SECONDS;
    }

    public GameMode mode() {
        return mode;
    }

    /** The current level. Normal games start with 1. A survival game has no levels and always says 1. */
    public int level() {
        return level;
    }

    public int score() {
        return score;
    }

    /** The ships in reserve, not counting the current one. */
    public int extraShips() {
        return extraShips;
    }

    /** The number of single shots fired. */
    public long shotsFired() {
        return shotsFired;
    }

    /** The number of shots that hit an asteroid. */
    public long shotsHit() {
        return shotsHit;
    }

    /** The value of {@link #steps()} after the step with the last hit, or 0 before the first hit. */
    public long lastHitStep() {
        return lastHitStep;
    }

    /** The points for the pickup that was taken last, or {@code null} before the first one. */
    public PickupPoints lastPickupPoints() {
        return lastPickupPoints;
    }

    /**
     * The points for the asteroids that were destroyed last, the newest at the end. These are only a few, for showing
     * them: use {@link #score()} to count. The collection is unmodifiable and follows the game.
     */
    public Collection<AsteroidPoints> recentAsteroidPoints() {
        return Collections.unmodifiableCollection(asteroidPoints);
    }

    /** The current ship, never {@code null}. After game over it is the lost ship as it was at the end. */
    public Ship ship() {
        return ship;
    }

    /** The controls of the last step. */
    public Controls lastControls() {
        return lastControls;
    }

    /** The asteroids, as an unmodifiable view that follows the game. */
    public List<Asteroid> asteroids() {
        return asteroidsView;
    }

    /** The shots in flight, as an unmodifiable view that follows the game. */
    public List<Shot> shots() {
        return shotsView;
    }

    /** The pickups, as an unmodifiable view that follows the game. */
    public List<Pickup> pickups() {
        return pickupsView;
    }
}
