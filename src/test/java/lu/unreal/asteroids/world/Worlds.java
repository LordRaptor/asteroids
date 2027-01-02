package lu.unreal.asteroids.world;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import lu.unreal.omnius.neat.SeededRandom;

/** Helps tests to build and compare worlds, also from other packages. */
public final class Worlds {
    /**
     * The rules for tests. They stay the same when someone changes the balance of the game, so they need not match
     * {@code balance.json}.
     */
    public static final Rules RULES = Rules.fromJson("""
            {
              "weapons": {
                "basic": {
                  "cooldownSeconds": 0.25,
                  "damage": 20,
                  "shotSeconds": 2.0,
                  "shotSpeed": 300,
                  "maxShotsInFlight": 0
                },
                "double": {
                  "cooldownSeconds": 0.15,
                  "damage": 15,
                  "shotSeconds": 2.0,
                  "shotSpeed": 300,
                  "maxShotsInFlight": 0,
                  "ammo": 100
                },
                "gatling": {
                  "cooldownSeconds": 0.075,
                  "damage": 12,
                  "shotSeconds": 2.0,
                  "shotSpeed": 300,
                  "maxShotsInFlight": 0,
                  "ammo": 100
                },
                "spread": {
                  "cooldownSeconds": 0.75,
                  "damage": 10,
                  "shotSeconds": 0.75,
                  "shotSpeed": 300,
                  "maxShotsInFlight": 0,
                  "ammo": 100
                }
              },
              "drops": {
                "weaponChance": 0.04,
                "shieldChance": 0.03,
                "weaponShares": {
                  "double": 40,
                  "gatling": 35,
                  "spread": 25
                }
              },
              "pickups": {
                "weaponPoints": 40,
                "shieldPoints": 30
              },
              "ship": {
                "turnRadiansPerSecond": 4.0,
                "thrust": 400,
                "maxSpeed": 800,
                "slowdownHalfLifeSeconds": 0,
                "startShieldSeconds": 3.0,
                "extraShips": 3
              },
              "asteroids": {
                "huge": { "hitPoints": 150, "points": 50 },
                "large": { "hitPoints": 75, "points": 75 },
                "medium": { "hitPoints": 40, "points": 100 },
                "small": { "hitPoints": 25, "points": 125 },
                "tiny": { "hitPoints": 10, "points": 150 }
              },
              "levels": {
                "largeAsteroids": {
                  "inFirstLevel": 4,
                  "morePerLevel": 1,
                  "max": 12,
                  "startSpeed": 55
                },
                "hugeAsteroids": {
                  "levelsPerAsteroid": 3,
                  "max": 3,
                  "startSpeed": 50
                },
                "speedGrowthPerLevel": 0.1,
                "maxSpeedFactor": 2.0,
                "safeDistance": 200
              },
              "survival": {
                "asteroidsAtStart": 5,
                "secondsBetweenAsteroids": 1.5,
                "speed": 60,
                "safeDistance": 220,
                "pointsPerSecond": 90
              }
            }
            """);

    private Worlds() {
    }

    /** The test rules with some values replaced, each given as {@code "path.to.key = value"}. */
    public static Rules rulesWith(String... changes) {
        JsonObject root = JsonParser.parseString(RULES.toJson()).getAsJsonObject();
        for (String change : changes) {
            String[] keyAndValue = change.split(" = ");
            String[] path = keyAndValue[0].split("\\.");
            JsonObject parent = root;
            for (int i = 0; i < path.length - 1; i++) {
                if (!parent.has(path[i])) {
                    parent.add(path[i], new JsonObject());
                }
                parent = parent.getAsJsonObject(path[i]);
            }
            parent.add(path[path.length - 1], JsonParser.parseString(keyAndValue[1]));
        }
        return Rules.fromJson(root.toString());
    }

    /** The test rules with armoured asteroids, and with some values replaced like in {@link #rulesWith}. */
    public static Rules armouredRules(String... changes) {
        return rulesWith(Stream.concat(Stream.of("asteroids.armoured.hitPoints = 600",
                "asteroids.armoured.points = 77", "levels.armouredAsteroids.firstLevel = 1",
                "levels.armouredAsteroids.perLevel = 2", "levels.armouredAsteroids.startSpeed = 100",
                "levels.armouredAsteroids.firstAfterSeconds = 1", "levels.armouredAsteroids.secondsBetween = 2",
                "levels.armouredAsteroids.safeDistance = 350"), Stream.of(changes)).toArray(String[]::new));
    }

    /** A resting armoured asteroid that has already taken some damage. */
    public static Asteroid armoured(double x, double y, int damage) {
        Asteroid asteroid = Asteroid.armoured(armouredRules(), x, y, 0, 0, 0, new SeededRandom(1));
        asteroid.damage(damage);
        return asteroid;
    }

    /** A resting normal asteroid that has already taken some damage. */
    public static Asteroid damaged(AsteroidSize size, double x, double y, int damage) {
        Asteroid asteroid = resting(size, x, y);
        asteroid.damage(damage);
        return asteroid;
    }

    /** A world in which the asteroids are the only objects besides the ship. */
    public static World with(int extraShips, Ship ship, Asteroid... asteroids) {
        return new World(1, extraShips, RULES, ship, List.of(asteroids), List.of(), List.of());
    }

    public static World withShot(Shot shot, Asteroid... asteroids) {
        return new World(1, 0, RULES, new Ship(RULES, 640, 450), List.of(asteroids), List.of(shot), List.of());
    }

    public static World withPickup(Ship ship, Pickup pickup, Asteroid... asteroids) {
        return new World(1, 0, RULES, ship, List.of(asteroids), List.of(), List.of(pickup));
    }

    /** A game that starts with the asteroids of a later level, although it counts as level 1. */
    public static World crowded(long seed, int level, int extraShips, Rules rules) {
        return new World(seed, extraShips, rules, new Ship(rules, Level.START_X, Level.START_Y),
                Level.create(rules, seed, level), List.of(), List.of());
    }

    /** A resting ship took a pickup at its place, which gave some points, and then rested for some steps. */
    public static World afterPickup(PickupType type, double x, double y, int points, int steps) {
        Rules rules = rulesWith("pickups.weaponPoints = " + points, "pickups.shieldPoints = " + points);
        World world = new World(1, 0, rules, new Ship(rules, x, y), List.of(resting(AsteroidSize.TINY, 1000, 800)),
                List.of(), List.of(pickup(type, x, y)));
        step(world, Controls.IDLE, 1 + steps);
        return world;
    }

    /** Tiny asteroids at these places (x, y, x, y and so on) were destroyed at the same time, some steps ago. */
    public static World afterDestroying(int points, int steps, double... places) {
        Rules rules = rulesWith("asteroids.tiny.points = " + points, "drops.weaponChance = 0",
                "drops.shieldChance = 0");
        List<Asteroid> asteroids = new ArrayList<>(List.of(resting(AsteroidSize.TINY, 1000, 800)));
        List<Shot> shots = new ArrayList<>();
        for (int i = 0; i < places.length; i += 2) {
            asteroids.add(new Asteroid(rules, AsteroidSize.TINY, places[i], places[i + 1], 0, 0, 0,
                    new SeededRandom(1)));
            shots.add(shot(places[i], places[i + 1], 0, 0));
        }
        World world = new World(1, 0, rules, new Ship(rules, 100, 800), asteroids, shots, List.of());
        step(world, Controls.IDLE, 1 + steps);
        return world;
    }

    /** Raises the shield of a new ship again. */
    public static void raiseShield(World world) {
        world.ship().raiseShield();
    }

    public static Ship unshieldedShip(double x, double y) {
        Ship ship = new Ship(RULES, x, y);
        while (ship.shielded()) {
            ship.step(Controls.IDLE);
        }
        return ship;
    }

    /** A ship at rest, with its shield up. */
    public static Ship ship(double x, double y) {
        return new Ship(RULES, x, y);
    }

    /** Gives a ship the shield of a pickup. */
    public static void giveShield(Ship ship) {
        ship.takeShield();
    }

    /** Lets a ship fly alone, without a world. */
    public static void fly(Ship ship, Controls controls, int steps) {
        for (int i = 0; i < steps; i++) {
            ship.step(controls);
        }
    }

    /** An asteroid that moves without spinning. The same size always gives the same outline. */
    public static Asteroid moving(AsteroidSize size, double x, double y, double velocityX, double velocityY) {
        return new Asteroid(RULES, size, x, y, velocityX, velocityY, 0, new SeededRandom(1));
    }

    /**
     * An asteroid that comes in over the left edge without spinning, a number of steps after it started just outside.
     */
    public static Asteroid entering(AsteroidSize size, double y, double speed, int steps) {
        Asteroid asteroid = moving(size, 0, 0, speed, 1e-9);
        if (!asteroid.startOutside(0, y, true, speed)) {
            throw new IllegalArgumentException("it would not come in");
        }
        for (int i = 0; i < steps; i++) {
            asteroid.step();
        }
        return asteroid;
    }

    /** A pickup that neither moves nor spins. */
    public static Pickup pickup(PickupType type, double x, double y) {
        return new Pickup(type, x, y, 0, 0, 0);
    }

    /** An asteroid that neither moves nor spins. */
    public static Asteroid resting(AsteroidSize size, double x, double y) {
        return moving(size, x, y, 0, 0);
    }

    public static Shot shot(double x, double y, double velocityX, double velocityY) {
        return new Shot(x, y, velocityX, velocityY, 20, 2);
    }

    public static void step(World world, Controls controls, int times) {
        for (int i = 0; i < times; i++) {
            world.step(controls);
        }
    }

    /** Everything about a world that can differ, exactly. */
    public static String describe(World world) {
        Ship ship = world.ship();
        StringBuilder text = new StringBuilder()
                .append(world.steps()).append(' ').append(world.level()).append(' ').append(world.score())
                .append(' ').append(world.extraShips()).append(' ').append(world.gameOver())
                .append(' ').append(world.shotsFired()).append(' ').append(world.shotsHit())
                .append(' ').append(world.lastHitStep())
                .append('\n').append(ship.x()).append(' ').append(ship.y())
                .append(' ').append(ship.velocityX()).append(' ').append(ship.velocityY())
                .append(' ').append(ship.angle()).append(' ').append(ship.shieldSecondsLeft())
                .append(' ').append(ship.holdsShield())
                .append(' ').append(ship.weapon().type()).append(' ').append(ship.weapon().ammo()).append('\n');
        for (Shot shot : world.shots()) {
            text.append(shot.x()).append(' ').append(shot.y())
                    .append(' ').append(shot.velocityX()).append(' ').append(shot.velocityY()).append('\n');
        }
        for (Pickup pickup : world.pickups()) {
            text.append(pickup.type()).append(' ').append(pickup.x()).append(' ').append(pickup.y())
                    .append(' ').append(pickup.angle()).append('\n');
        }
        return text.append(describe(world.asteroids())).toString();
    }

    /** Everything about the asteroids that can differ, exactly. */
    public static String describe(List<Asteroid> asteroids) {
        StringBuilder text = new StringBuilder();
        for (Asteroid asteroid : asteroids) {
            text.append(asteroid.armoured() ? "armoured " : "").append(asteroid.size())
                    .append(' ').append(asteroid.x()).append(' ').append(asteroid.y())
                    .append(' ').append(asteroid.velocityX()).append(' ').append(asteroid.velocityY())
                    .append(' ').append(asteroid.angle());
            for (int i = 0; i < asteroid.corners(); i++) {
                text.append(' ').append(asteroid.cornerX(i)).append(',').append(asteroid.cornerY(i));
            }
            text.append('\n');
        }
        return text.toString();
    }
}
