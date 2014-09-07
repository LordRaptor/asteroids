package lu.unreal.asteroids.objects.interfaces;

import lu.unreal.asteroids.objects.game.Asteroid;

public interface Projectile extends GameObject {

    public boolean timedOut();

    public int getDamage();

    public boolean checkCollision(Asteroid asteroid);
}
