package lu.unreal.asteroids.world;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The balance of the game: the values someone would tune, such as fire rates and drop chances. Immutable. Rules are
 * equal if all their values are. Shapes, distances of touch and everything else that is not here is part of the code,
 * see {@link World#RULES_VERSION}.
 */
public final class Rules {
    private static final String FILE = "/balance.json";
    private static final String ARMOURED = "asteroids.armoured";
    private static final String ARMOURED_LEVELS = "levels.armouredAsteroids";
    private static final String SURVIVAL = "survival";
    // Nothing may cross half of the playfield in one step, or finding hits and the shortest way across an edge fails.
    private static final double MAX_SPEED = 10_000;
    private static final double MAX_ASTEROID_SPEED = 1000;
    private static final double MAX_SECONDS = 3600;
    private static final int MAX_AMOUNT = 1_000_000;

    final double weaponChance;
    final double shieldChance;
    /** A random number from 0 to 1 picks the dropped weapon: double below this, */
    final double doubleBelow;
    /** gatling below this, otherwise spread. */
    final double gatlingBelow;
    final double turnRate;
    final double thrust;
    final double maxSpeed;
    /** What is left of the speed after a step without thrust: 1 if the ship never slows down by itself. */
    final double speedKept;
    final double shieldSeconds;
    final int firstLarge;
    final int largeGrowth;
    final int maxLarge;
    final int hugeInterval;
    final int maxHuge;
    final double largeSpeed;
    final double hugeSpeed;
    final double speedGrowth;
    final double maxSpeedFactor;
    final double safeDistance;
    /** The asteroids that make it dangerous to stay in one place, or {@code null} if the game has none. */
    final ArmouredRules armoured;
    final SurvivalRules survival;

    private final int weaponPickupPoints;
    private final int shieldPickupPoints;
    private final int extraShips;
    private final WeaponRules basic;
    private final WeaponRules doubleBlaster;
    private final WeaponRules gatling;
    private final WeaponRules spread;
    private final AsteroidRules huge;
    private final AsteroidRules large;
    private final AsteroidRules medium;
    private final AsteroidRules small;
    private final AsteroidRules tiny;
    /** Every key with its value, in a fixed order and notation, as JSON. */
    private final String json;

    /**
     * The values of one weapon.
     *
     * @param maxShotsInFlight how many of its shots can fly at once, or 0 for any number
     */
    record WeaponRules(double cooldown, int damage, double shotSeconds, double shotSpeed, int maxShotsInFlight,
                       int ammo) {
    }

    /** The values of one size of asteroids. */
    record AsteroidRules(int hp, int points) {
    }

    /**
     * The values of armoured asteroids.
     *
     * @param firstLevel the first level that has them
     * @param perLevel how many enter during a level at most
     * @param speed in the first level of the game
     * @param firstStep the step of a level in which the first one enters
     * @param stepsBetween the steps from one to the next
     * @param safeDistance how far from the ship they enter at least
     */
    record ArmouredRules(AsteroidRules asteroid, int firstLevel, int perLevel, double speed, long firstStep,
                         long stepsBetween, double safeDistance) {
    }

    /**
     * The values of survival games. Armoured asteroids enter them at the same times as a level, but without end.
     *
     * @param atStart how many asteroids there are at the start
     * @param stepsBetween the steps from one new asteroid to the next
     * @param speed the highest speed of new asteroids along each axis
     * @param safeDistance how far from the ship they enter at least
     * @param pointsPerSecond the points for staying alive
     */
    record SurvivalRules(int atStart, long stepsBetween, double speed, double safeDistance, int pointsPerSecond) {
    }

    /** Loads the shipped rules when they are first needed. */
    private static final class Standard {
        static final Rules RULES = load();
    }

    private Rules(RulesReader reader) {
        basic = weapon(reader, WeaponType.BASIC, "weapons.basic");
        doubleBlaster = weapon(reader, WeaponType.DOUBLE, "weapons.double");
        gatling = weapon(reader, WeaponType.GATLING, "weapons.gatling");
        spread = weapon(reader, WeaponType.SPREAD, "weapons.spread");

        weaponChance = reader.decimal("drops.weaponChance", 0, 1);
        shieldChance = reader.decimal("drops.shieldChance", 0, 1);
        if (weaponChance + shieldChance > 1) {
            throw RulesReader.problem("drops.shieldChance", "must not exceed 1 together with drops.weaponChance");
        }
        double doubleWeight = reader.decimal("drops.weaponShares.double", 0, MAX_AMOUNT);
        double gatlingWeight = reader.decimal("drops.weaponShares.gatling", 0, MAX_AMOUNT);
        double spreadWeight = reader.decimal("drops.weaponShares.spread", 0, MAX_AMOUNT);
        double allWeights = doubleWeight + gatlingWeight + spreadWeight;
        if (allWeights == 0) {
            throw RulesReader.problem("drops.weaponShares.double", "must be above 0, or the share of another weapon");
        }
        doubleBelow = doubleWeight / allWeights;
        gatlingBelow = (doubleWeight + gatlingWeight) / allWeights;

        weaponPickupPoints = reader.whole("pickups.weaponPoints", 0, MAX_AMOUNT);
        shieldPickupPoints = reader.whole("pickups.shieldPoints", 0, MAX_AMOUNT);

        turnRate = reader.decimal("ship.turnRadiansPerSecond", 0, 100);
        thrust = reader.decimal("ship.thrust", 0, 1_000_000);
        maxSpeed = reader.decimal("ship.maxSpeed", 0, MAX_SPEED);
        double halfLife = reader.decimal("ship.slowdownHalfLifeSeconds", 0, MAX_SECONDS);
        speedKept = halfLife == 0 ? 1 : StrictMath.pow(0.5, World.STEP_SECONDS / halfLife);
        shieldSeconds = reader.decimal("ship.startShieldSeconds", 0, MAX_SECONDS);
        extraShips = reader.whole("ship.extraShips", 0, MAX_AMOUNT);

        huge = asteroid(reader, "asteroids.huge");
        large = asteroid(reader, "asteroids.large");
        medium = asteroid(reader, "asteroids.medium");
        small = asteroid(reader, "asteroids.small");
        tiny = asteroid(reader, "asteroids.tiny");

        // A level without asteroids would be over at once.
        firstLarge = reader.whole("levels.largeAsteroids.inFirstLevel", 1, 1000);
        largeGrowth = reader.whole("levels.largeAsteroids.morePerLevel", 0, 1000);
        maxLarge = reader.whole("levels.largeAsteroids.max", 1, 1000);
        hugeInterval = reader.whole("levels.hugeAsteroids.levelsPerAsteroid", 1, MAX_AMOUNT);
        maxHuge = reader.whole("levels.hugeAsteroids.max", 0, 1000);
        largeSpeed = reader.decimal("levels.largeAsteroids.startSpeed", 0, MAX_ASTEROID_SPEED);
        hugeSpeed = reader.decimal("levels.hugeAsteroids.startSpeed", 0, MAX_ASTEROID_SPEED);
        speedGrowth = reader.decimal("levels.speedGrowthPerLevel", 0, 100);
        maxSpeedFactor = reader.decimal("levels.maxSpeedFactor", 1, 10);
        // Much more would leave no place for a huge asteroid.
        safeDistance = reader.decimal("levels.safeDistance", 0, 500);
        // Trainings from before there were armoured asteroids have rules without them, and go on without them.
        armoured = reader.hasAny(ARMOURED) || reader.hasAny(ARMOURED_LEVELS) ? armoured(reader) : null;
        survival = new SurvivalRules(reader.whole(SURVIVAL + ".asteroidsAtStart", 0, 1000),
                Math.round(reader.decimal(SURVIVAL + ".secondsBetweenAsteroids", World.STEP_SECONDS, MAX_SECONDS)
                        / World.STEP_SECONDS),
                reader.decimal(SURVIVAL + ".speed", 0, MAX_ASTEROID_SPEED),
                // Much more would leave no place on the edges.
                reader.decimal(SURVIVAL + ".safeDistance", 0, 500),
                reader.whole(SURVIVAL + ".pointsPerSecond", 0, MAX_AMOUNT));
        json = reader.finish();
    }

    private static WeaponRules weapon(RulesReader reader, WeaponType type, String key) {
        double cooldown = reader.decimal(key + ".cooldownSeconds", 0, MAX_SECONDS);
        int damage = reader.whole(key + ".damage", 1, MAX_AMOUNT);
        double shotSeconds = reader.decimal(key + ".shotSeconds", World.STEP_SECONDS, MAX_SECONDS);
        double shotSpeed = reader.decimal(key + ".shotSpeed", 0, MAX_SPEED);
        int maxShotsInFlight = reader.whole(key + ".maxShotsInFlight", 0, MAX_AMOUNT);
        if (maxShotsInFlight > 0 && maxShotsInFlight < type.shotsPerVolley()) {
            throw RulesReader.problem(key + ".maxShotsInFlight", "must be 0 for no limit, or at least "
                    + type.shotsPerVolley() + ", the shots of a volley: " + maxShotsInFlight);
        }
        if (type == WeaponType.BASIC) {
            return new WeaponRules(cooldown, damage, shotSeconds, shotSpeed, maxShotsInFlight, Weapon.UNLIMITED);
        }
        int ammo = reader.whole(key + ".ammo", 1, MAX_AMOUNT);
        if (ammo % type.shotsPerVolley() != 0) {
            throw RulesReader.problem(key + ".ammo",
                    "must be a multiple of " + type.shotsPerVolley() + ", the shots of a volley: " + ammo);
        }
        return new WeaponRules(cooldown, damage, shotSeconds, shotSpeed, maxShotsInFlight, ammo);
    }

    private static ArmouredRules armoured(RulesReader reader) {
        return new ArmouredRules(asteroid(reader, ARMOURED),
                reader.whole(ARMOURED_LEVELS + ".firstLevel", 1, MAX_AMOUNT),
                reader.whole(ARMOURED_LEVELS + ".perLevel", 0, 1000),
                reader.decimal(ARMOURED_LEVELS + ".startSpeed", 0, MAX_ASTEROID_SPEED),
                Math.round(reader.decimal(ARMOURED_LEVELS + ".firstAfterSeconds", 0, MAX_SECONDS)
                        / World.STEP_SECONDS),
                Math.round(reader.decimal(ARMOURED_LEVELS + ".secondsBetween", 0, MAX_SECONDS) / World.STEP_SECONDS),
                // Much more would leave no place on the edges.
                reader.decimal(ARMOURED_LEVELS + ".safeDistance", 0, 500));
    }

    private static AsteroidRules asteroid(RulesReader reader, String key) {
        return new AsteroidRules(reader.whole(key + ".hitPoints", 1, MAX_AMOUNT),
                reader.whole(key + ".points", 0, MAX_AMOUNT));
    }

    /** Returns the rules in {@code balance.json}, which is read only once. */
    public static Rules standard() {
        return Standard.RULES;
    }

    private static Rules load() {
        try (InputStream in = Rules.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " is missing");
            }
            return fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Reads rules from JSON in the format of {@code balance.json}.
     *
     * @throws IllegalArgumentException if the text is not valid JSON, a key is missing, unknown or there twice, or a
     *         value is not allowed. The message names the key.
     */
    public static Rules fromJson(String json) {
        return new Rules(new RulesReader(json));
    }

    /** Returns all values as JSON. {@link #fromJson} turns it back into equal rules. */
    public String toJson() {
        return json;
    }

    /** The ships in reserve at the start of a normal game, not counting the first one. */
    public int extraShips() {
        return extraShips;
    }

    WeaponRules weapon(WeaponType type) {
        return switch (type) {
            case BASIC -> basic;
            case DOUBLE -> doubleBlaster;
            case GATLING -> gatling;
            case SPREAD -> spread;
        };
    }

    AsteroidRules asteroid(AsteroidSize size) {
        return switch (size) {
            case HUGE -> huge;
            case LARGE -> large;
            case MEDIUM -> medium;
            case SMALL -> small;
            case TINY -> tiny;
        };
    }

    /** The points for taking a pickup. */
    int points(PickupType type) {
        return type == PickupType.SHIELD ? shieldPickupPoints : weaponPickupPoints;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Rules rules && json.equals(rules.json);
    }

    @Override
    public int hashCode() {
        return json.hashCode();
    }

    @Override
    public String toString() {
        return json;
    }
}
