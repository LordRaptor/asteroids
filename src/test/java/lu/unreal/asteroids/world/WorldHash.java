package lu.unreal.asteroids.world;

/** Sums up the exact state of a world in one number. */
public final class WorldHash {
    private WorldHash() {
    }

    /** Returns a hash of everything that is public about a world. Any changed bit gives another hash. */
    public static long of(World world) {
        long hash = mix(0, world.seed());
        hash = mix(hash, world.steps());
        hash = mix(hash, world.level());
        hash = mix(hash, world.score());
        hash = mix(hash, world.extraShips());
        hash = mix(hash, world.gameOver() ? 1 : 0);
        hash = mix(hash, world.shotsFired());
        hash = mix(hash, world.shotsHit());
        hash = mix(hash, world.lastHitStep());
        hash = mix(hash, world.lastControls().turn().ordinal());
        hash = mix(hash, world.lastControls().thrust() ? 1 : 0);
        hash = mix(hash, world.lastControls().fire() ? 1 : 0);
        hash = mixShip(hash, world.ship());
        hash = mix(hash, world.asteroids().size());
        for (Asteroid asteroid : world.asteroids()) {
            hash = mixAsteroid(hash, asteroid);
        }
        hash = mix(hash, world.shots().size());
        for (Shot shot : world.shots()) {
            hash = mix(hash, shot.x());
            hash = mix(hash, shot.y());
            hash = mix(hash, shot.velocityX());
            hash = mix(hash, shot.velocityY());
        }
        hash = mix(hash, world.pickups().size());
        for (Pickup pickup : world.pickups()) {
            hash = mix(hash, pickup.type().ordinal());
            hash = mix(hash, pickup.x());
            hash = mix(hash, pickup.y());
            hash = mix(hash, pickup.angle());
        }
        return hash;
    }

    private static long mixShip(long start, Ship ship) {
        long hash = mix(start, ship.x());
        hash = mix(hash, ship.y());
        hash = mix(hash, ship.velocityX());
        hash = mix(hash, ship.velocityY());
        hash = mix(hash, ship.angle());
        hash = mix(hash, ship.shielded() ? 1 : 0);
        hash = mix(hash, ship.shieldSecondsLeft());
        hash = mix(hash, ship.holdsShield() ? 1 : 0);
        hash = mix(hash, ship.weapon().type().ordinal());
        hash = mix(hash, ship.weapon().ammo());
        return mix(hash, ship.weapon().ready() ? 1 : 0);
    }

    private static long mixAsteroid(long start, Asteroid asteroid) {
        long hash = mix(start, asteroid.size().ordinal());
        hash = mix(hash, asteroid.x());
        hash = mix(hash, asteroid.y());
        hash = mix(hash, asteroid.velocityX());
        hash = mix(hash, asteroid.velocityY());
        hash = mix(hash, asteroid.angle());
        hash = mix(hash, asteroid.outerRadius());
        hash = mix(hash, asteroid.corners());
        for (int i = 0; i < asteroid.corners(); i++) {
            hash = mix(hash, asteroid.cornerX(i));
            hash = mix(hash, asteroid.cornerY(i));
        }
        if (asteroid.armoured()) { // Not for others, so that games recorded earlier keep their hash.
            hash = mix(hash, asteroid.hitPointShare());
        }
        return hash;
    }

    /** Adds the exact bits of a number to a hash. Tells 0.0 and -0.0 apart. */
    public static long mix(long hash, double value) {
        return mix(hash, Double.doubleToRawLongBits(value));
    }

    /** Adds a number to a hash. The order matters. */
    public static long mix(long hash, long value) {
        long mixed = (Long.rotateLeft(hash, 5) ^ value) * 0x9E3779B97F4A7C15L;
        return mixed ^ (mixed >>> 32);
    }
}
