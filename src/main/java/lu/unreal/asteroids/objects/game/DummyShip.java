package lu.unreal.asteroids.objects.game;

import java.awt.Graphics2D;
import java.util.LinkedList;
import java.util.List;

import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.game.BasicShip.Rotation;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.interfaces.Ship;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public class DummyShip implements Ship {
    private final Vector2D position = Vector2D.zero();
    private final Vector2D speed = Vector2D.zero();

    @Override
    public void update(long deltaTime, int fieldWidth, int fieldHeight) {
    }

    @Override
    public Vector2D getPosition() {
	return position;
    }

    @Override
    public Vector2D getSpeed() {
	return speed;
    }

    @Override
    public double getOrientation() {
	return 0;
    }

    @Override
    public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    }

    @Override
    public int getZIndex() {
	return 0;
    }

    @Override
    public int getHp() {
	return 0;
    }

    @Override
    public void setHp(int hp) {
    }

    @Override
    public void rotate(Rotation r) {
    }

    @Override
    public void fireEngine(boolean fireEngine) {
    }

    @Override
    public void fireWeapon(boolean fireWeapon) {
    }

    @Override
    public boolean collidesWith(Asteroid asteroid) {
	return false;
    }

    @Override
    public void raiseShield(boolean on) {
    }

    @Override
    public void setWeapon(Weapon weapon) {
    }

    @Override
    public List<Projectile> getProjectiles() {
	return new LinkedList<>();
    }

}
