package lu.unreal.asteroids.logic;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

import javax.swing.Timer;

import lu.unreal.asteroids.engine.RenderWindow;
import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.Score;
import lu.unreal.asteroids.objects.StarBackground;
import lu.unreal.asteroids.objects.game.Asteroid;
import lu.unreal.asteroids.objects.game.PlayerShip;
import lu.unreal.asteroids.objects.interfaces.Projectile;

public class GameLoop implements ActionListener {
    private final List<Asteroid> asteroids;
    private final List<Projectile> projectiles;

    private PlayerShip playerShip;
    private Score scoreBoard;

    private final RenderWindow frame;
    private final Timer timer;

    public GameLoop(RenderWindow frame) {
	this.frame = frame;

	asteroids = new ArrayList<>();
	projectiles = new ArrayList<>();
	scoreBoard = new Score(0, 3);

	timer = new Timer(32, this);
    }

    public void initLevel() {
	asteroids.clear();
	projectiles.clear();
	frame.clearRenderObjects();

	//init Background
	frame.addRenderObject(new StarBackground(frame.getWindowWidth(), frame.getWindowHeight()));

	//Init asteroids
	Random rng = new SecureRandom();
	int largeAsteroids = 6 + rng.nextInt(7);
	for (int i = 0; i < largeAsteroids; i++) {
	    Vector2D position = new Vector2D(rng.nextInt(frame.getWindowWidth()), rng.nextInt(frame.getWindowHeight()));
	    Vector2D speed = new Vector2D(rng.nextDouble() * 2, rng.nextDouble() * 2);
	    double omega = (-0.5 + rng.nextDouble()) / 10.0;

	    Asteroid a = new Asteroid(position, speed, omega, Asteroid.AsteroidSize.LARGE, 100);
	    asteroids.add(a);
	    frame.addRenderObject(a);
	}
	int hugeAsteroids = rng.nextInt(4);
	for (int i = 0; i < hugeAsteroids; i++) {
	    Vector2D position = new Vector2D(rng.nextInt(frame.getWindowWidth()), rng.nextInt(frame.getWindowHeight()));
	    Vector2D speed = new Vector2D(rng.nextDouble() * 2, rng.nextDouble() * 2);
	    double omega = (-0.5 + rng.nextDouble()) / 10.0;

	    Asteroid a = new Asteroid(position, speed, omega, Asteroid.AsteroidSize.HUGE, 150);
	    asteroids.add(a);
	    frame.addRenderObject(a);
	}

	//Init ship
	playerShip = new PlayerShip(new Vector2D(frame.getWindowWidth() / 2, frame.getWindowHeight() / 2));
	frame.addRenderObject(playerShip);
	frame.addRenderObject(scoreBoard);
    }

    public void calculateTick() {
	//Update asteroids
	for (Asteroid a : asteroids) {
	    a.update(frame.getWindowWidth(), frame.getWindowHeight());
	}

	//Update projectiles
	List<Projectile> projectilesToRemove = new LinkedList<Projectile>();
	for (Projectile m : projectiles) {
	    m.update(frame.getWindowWidth(), frame.getWindowHeight());
	    if (m.timedOut()) {
		projectilesToRemove.add(m);
	    }
	}
	projectiles.removeAll(projectilesToRemove);
	for (Projectile m : projectilesToRemove) {
	    frame.removeRenderObject(m);
	}

	//Update ship
	if (playerShip != null) {
	    playerShip.update(frame.getWindowWidth(), frame.getWindowHeight());
	    Projectile m = playerShip.getProjectile();
	    if (m != null) {
		projectiles.add(m);
		frame.addRenderObject(m);
	    }
	}

	//Render
	frame.render();
    }

    public void stop() {
	timer.stop();
    }

    public void start() {
	timer.start();
    }

    public PlayerShip getShip() {
	return playerShip;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
	calculateTick();
    }

}
