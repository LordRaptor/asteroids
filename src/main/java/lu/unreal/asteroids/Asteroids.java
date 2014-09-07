package lu.unreal.asteroids;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

import javax.swing.Timer;

import lu.unreal.asteroids.engine.RenderWindow;
import lu.unreal.asteroids.engine.data.Point2D;
import lu.unreal.asteroids.objects.Score;
import lu.unreal.asteroids.objects.StarBackground;
import lu.unreal.asteroids.objects.game.Asteroid;
import lu.unreal.asteroids.objects.game.PlayerShip;
import lu.unreal.asteroids.objects.game.PlayerShip.Rotation;
import lu.unreal.asteroids.objects.projectiles.Missile;

public class Asteroids implements WindowListener, ActionListener, KeyListener {

    private RenderWindow window;
    private Timer timer;
    private final int numberOfInitialAsteroids = 10;

    private List<Asteroid> asteroids;
    private PlayerShip ship;
    private List<Missile> missiles;
    private Score score;

    public Asteroids() {

	window = new RenderWindow(3, false, 1280, 1024);

	window.addWindowListener(this);
	window.addKeyListener(this);
	init();

	timer = new Timer(32, this);
	timer.start();
    }

    public void init() {
	window.addRenderObject(new StarBackground(window.getWindowWidth(), window.getWindowHeight()));
	Random rng = new SecureRandom();

	asteroids = new ArrayList<>(numberOfInitialAsteroids);
	for (int i = 0; i < numberOfInitialAsteroids; i++) {
	    Point2D position = new Point2D(rng.nextInt(window.getWindowWidth()), rng.nextInt(window.getWindowHeight()));
	    Point2D speed = new Point2D(rng.nextDouble() * 2, rng.nextDouble() * 2);
	    double omega = (-0.5 + rng.nextDouble()) / 10.0;

	    Asteroid a = new Asteroid(position, speed, omega, Asteroid.AsteroidSize.LARGE, 100);
	    asteroids.add(a);
	    window.addRenderObject(a);
	}

	ship = new PlayerShip(new Point2D(window.getWindowWidth() / 2, window.getWindowHeight() / 2));
	window.addRenderObject(ship);
	missiles = new LinkedList<Missile>();

	score = new Score(0, 3);
	window.addRenderObject(score);

    }

    public static void main(String[] args) {
	new Asteroids();

    }

    @Override
    public void windowOpened(WindowEvent e) {
    }

    @Override
    public void windowClosing(WindowEvent e) {
	timer.stop();
	window.dispose();

    }

    @Override
    public void windowClosed(WindowEvent e) {
	// TODO Auto-generated method stub

    }

    @Override
    public void windowIconified(WindowEvent e) {
	timer.stop();

    }

    @Override
    public void windowDeiconified(WindowEvent e) {
	timer.start();

    }

    @Override
    public void windowActivated(WindowEvent e) {

    }

    @Override
    public void windowDeactivated(WindowEvent e) {

    }

    @Override
    public void actionPerformed(ActionEvent e) {
	if (e.getSource() == timer) {
	    for (Asteroid a : asteroids) {
		a.update(window.getWindowWidth(), window.getWindowHeight());
	    }
	    List<Missile> missilesToRemove = new LinkedList<Missile>();
	    for (Missile m : missiles) {
		m.update(window.getWindowWidth(), window.getWindowHeight());
		if (m.timedOut()) {
		    missilesToRemove.add(m);
		}
	    }

	    missiles.removeAll(missilesToRemove);
	    for (Missile m : missilesToRemove) {
		window.removeRenderObject(m);
	    }
	    ship.update(window.getWindowWidth(), window.getWindowHeight());
	    Missile m = ship.fireMissile();
	    if (m != null) {
		missiles.add(m);
		window.addRenderObject(m);
	    }
	    window.render();
	}

    }

    @Override
    public void keyTyped(KeyEvent e) {

    }

    @Override
    public void keyPressed(KeyEvent e) {
	switch (e.getKeyCode()) {
	case KeyEvent.VK_UP:
	case KeyEvent.VK_W:
	    ship.fireEngine(true);
	    break;
	case KeyEvent.VK_LEFT:
	case KeyEvent.VK_A:
	    ship.rotate(Rotation.LEFT);
	    break;
	case KeyEvent.VK_RIGHT:
	case KeyEvent.VK_D:
	    ship.rotate(Rotation.RIGHT);
	    break;
	case KeyEvent.VK_ESCAPE: {
	    timer.stop();
	    window.dispose();
	    break;
	}
	case KeyEvent.VK_SPACE:
	    ship.fireWeapon(true);
	    break;
	}

    }

    @Override
    public void keyReleased(KeyEvent e) {
	switch (e.getKeyCode()) {
	case KeyEvent.VK_UP:
	case KeyEvent.VK_W:
	    ship.fireEngine(false);
	    break;
	case KeyEvent.VK_LEFT:
	case KeyEvent.VK_A:
	case KeyEvent.VK_RIGHT:
	case KeyEvent.VK_D:
	    ship.rotate(Rotation.NONE);
	    break;
	case KeyEvent.VK_SPACE:
	    ship.fireWeapon(false);
	    break;
	}

    }

}
