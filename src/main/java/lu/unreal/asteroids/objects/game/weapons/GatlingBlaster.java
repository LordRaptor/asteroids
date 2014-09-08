package lu.unreal.asteroids.objects.game.weapons;

import java.util.LinkedList;
import java.util.List;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.projectiles.PlasmaBlast;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public class GatlingBlaster implements Weapon {
    private long lastShot;
    private final double cooldown = 0.075;

    @Override
    public List<Projectile> fireWeapon(Vector2D shipPosition, Vector2D shipSpeed, double shipOrientation) {
	List<Projectile> shots = new LinkedList<>();

	long now = System.currentTimeMillis();

	if ((now - lastShot) / 1000.0 > cooldown) {
	    Vector2D initialPosition = new Vector2D(0, 11).rotate(shipOrientation).add(shipPosition);
	    shots.add(new PlasmaBlast(initialPosition, shipSpeed, shipOrientation, 2.0, 5));
	    lastShot = now;
	}

	return shots;
    }

}
