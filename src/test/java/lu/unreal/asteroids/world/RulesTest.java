package lu.unreal.asteroids.world;

import static lu.unreal.asteroids.world.Worlds.RULES;
import static lu.unreal.asteroids.world.Worlds.rulesWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RulesTest {
    private static final String THRUST = "\"thrust\": 400.0,";

    /** Tests no values, because anyone may change them. */
    @Test
    void shippedFileIsValidAndUsedByDefault() {
        Rules standard = Rules.standard();
        assertEquals(standard, Rules.fromJson(standard.toJson()));
        assertEquals(Worlds.describe(new World(3, 1, standard)), Worlds.describe(new World(3, 1)));
    }

    @Test
    void jsonKeepsEveryValueExactly() {
        Rules rules = rulesWith("weapons.basic.cooldownSeconds = " + 1.0 / 3, "ship.thrust = 1.0E-7",
                "ship.extraShips = 17");
        Rules copy = Rules.fromJson(rules.toJson());
        assertEquals(rules, copy);
        assertEquals(rules.hashCode(), copy.hashCode());
        assertEquals(1.0 / 3, copy.weapon(WeaponType.BASIC).cooldown());
        assertEquals(1.0E-7, copy.thrust);
        assertEquals(17, copy.extraShips());
        assertNotEquals(RULES, copy);
    }

    /** Trainings from before there were armoured asteroids have stored such rules. */
    @Test
    void rulesWithoutArmouredAsteroidsStayAsTheyAre() {
        assertNull(RULES.armoured);
        assertFalse(RULES.toJson().contains("armoured"));
        Rules armoured = Worlds.armouredRules();
        assertNotEquals(RULES, armoured);
        assertEquals(armoured, Rules.fromJson(armoured.toJson()));
    }

    @Test
    void someValuesOfArmouredAsteroidsAreNotEnough() {
        assertRejected("levels.armouredAsteroids.firstLevel is missing", "asteroids.armoured.hitPoints = 600",
                "asteroids.armoured.points = 5");
        assertRejected("asteroids.armoured.hitPoints is missing", "levels.armouredAsteroids.perLevel = 0");
    }

    @Test
    void layoutAndNotationDoNotMatter() {
        assertEquals(RULES, Rules.fromJson(RULES.toJson().replaceAll("\\s", "").replace("400.0", "4e2")));
    }

    @Test
    void problemsNameTheKey() {
        assertProblem("ship.thrust is missing", "");
        assertProblem("ship.trust is unknown", THRUST + "\"trust\": 5,");
        assertProblem("ship.thrust is there twice", THRUST + THRUST);
        assertProblem("ship.thrust must be a number", "\"thrust\": \"400\",");
        assertProblem("ship.thrust must be a number", "\"thrust\": null,");
        assertProblem("ship.thrust must be a number", "\"thrust\": [400],");
        assertProblem("ship.thrust must be from 0.0 to 1000000.0: -1", "\"thrust\": -1,");
        assertProblem("ship.thrust must be from 0.0 to 1000000.0: 1e999", "\"thrust\": 1e999,");
    }

    @Test
    void valuesMustBeAllowed() {
        assertRejected("ship.extraShips must be a whole number from 0 to 1000000: 1.5", "ship.extraShips = 1.5");
        assertRejected("ship.extraShips must be from 0 to 1000000: -1", "ship.extraShips = -1");
        assertRejected("levels.largeAsteroids.inFirstLevel must be from 1 to 1000: 0",
                "levels.largeAsteroids.inFirstLevel = 0");
        assertRejected("weapons.spread.ammo must be a multiple of 5, the shots of a volley: 99",
                "weapons.spread.ammo = 99");
        assertRejected("weapons.spread.maxShotsInFlight must be 0 for no limit, or at least 5, the shots of a volley: 4",
                "weapons.spread.maxShotsInFlight = 4");
        assertRejected("drops.shieldChance must not exceed 1 together with drops.weaponChance",
                "drops.weaponChance = 0.6", "drops.shieldChance = 0.5");
        assertRejected("drops.weaponShares.double must be above 0", "drops.weaponShares.double = 0",
                "drops.weaponShares.gatling = 0", "drops.weaponShares.spread = 0");
    }

    @Test
    void brokenJsonIsRejected() {
        String json = RULES.toJson();
        for (String broken : new String[] {"", "[]", json.substring(0, json.length() / 2), json + "{}",
                json.replace(THRUST, "thrust: 400,"), json.replace(THRUST, "\"thrust\": NaN,")}) {
            String message = assertThrows(IllegalArgumentException.class, () -> Rules.fromJson(broken)).getMessage();
            assertTrue(message.contains("not a valid JSON object"), message);
        }
    }

    /** Replaces the line with the thrust. */
    private static void assertProblem(String problem, String replacement) {
        String json = RULES.toJson().replace(THRUST, replacement);
        assertMessage(problem, assertThrows(IllegalArgumentException.class, () -> Rules.fromJson(json)));
    }

    private static void assertRejected(String problem, String... changes) {
        assertMessage(problem, assertThrows(IllegalArgumentException.class, () -> rulesWith(changes)));
    }

    private static void assertMessage(String expected, Exception e) {
        assertTrue(e.getMessage().contains(expected), e.getMessage());
    }
}
