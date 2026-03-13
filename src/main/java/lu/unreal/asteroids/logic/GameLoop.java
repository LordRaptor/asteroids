package lu.unreal.asteroids.logic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import javax.swing.SwingUtilities;

import lu.unreal.asteroids.engine.RenderWindow;
import lu.unreal.asteroids.engine.data.Vector2D;
import lu.unreal.asteroids.objects.GameOverOverlay;
import lu.unreal.asteroids.objects.Score;
import lu.unreal.asteroids.objects.StarBackground;
import lu.unreal.asteroids.objects.game.Asteroid;
import lu.unreal.asteroids.objects.game.Asteroid.AsteroidSize;
import lu.unreal.asteroids.objects.game.BasicShip;
import lu.unreal.asteroids.objects.game.pickups.DoubleBlasterPickup;
import lu.unreal.asteroids.objects.game.pickups.GatlingBlasterPickup;
import lu.unreal.asteroids.objects.game.pickups.SpreadBlasterPickup;
import lu.unreal.asteroids.objects.game.pickups.ShieldPickup;
import lu.unreal.asteroids.objects.game.pickups.WeaponPickup;
import lu.unreal.asteroids.objects.interfaces.Projectile;
import lu.unreal.asteroids.objects.interfaces.Ship;

public class GameLoop {
  private final Random randomGenerator;
  private final List<Asteroid> asteroids;
  private final List<Projectile> projectiles;
  private final List<WeaponPickup> pickups;
  private final List<ShieldPickup> shieldPickups;
  private static final int TARGET_FPS = 60;
  private static final long FRAME_BUDGET_MS = 1000 / TARGET_FPS;

  private Ship playerShip;
  private final Score scoreBoard;

  private final RenderWindow frame;
  private volatile boolean running;
  private Thread gameThread;
  private long lastTickTimestamp;

  public GameLoop(RenderWindow frame) {
    this.frame = frame;

    randomGenerator = new Random();
    asteroids = new ArrayList<>();
    projectiles = new ArrayList<>();
    pickups = new ArrayList<>();
    shieldPickups = new ArrayList<>();
    scoreBoard = new Score(0, 3);

  }

  public synchronized void initLevel() {
    asteroids.clear();
    projectiles.clear();
    pickups.clear();
    shieldPickups.clear();
    frame.clearRenderObjects();

    //Set timestamp
    lastTickTimestamp = 0;

    //Increase level
    scoreBoard.increaseLevel();

    //init Background
    frame.addRenderObject(new StarBackground(frame.getWindowWidth(), frame.getWindowHeight()));

    //Init asteroids
    int largeAsteroids = 6 + randomGenerator.nextInt(7);
    for (int i = 0; i < largeAsteroids; i++) {
      Vector2D position = new Vector2D(randomGenerator.nextInt(frame.getWindowWidth()), randomGenerator.nextInt(frame.getWindowHeight()));
      Vector2D speed = new Vector2D(randomGenerator.nextDouble() * 55, randomGenerator.nextDouble() * 55);
      double omega = (-0.5 + randomGenerator.nextDouble()) * 2;

      Asteroid a = new Asteroid(position, speed, omega, Asteroid.AsteroidSize.LARGE);
      asteroids.add(a);
      frame.addRenderObject(a);
    }
    int hugeAsteroids = randomGenerator.nextInt(4);
    for (int i = 0; i < hugeAsteroids; i++) {
      Vector2D position = new Vector2D(randomGenerator.nextInt(frame.getWindowWidth()), randomGenerator.nextInt(frame.getWindowHeight()));
      Vector2D speed = new Vector2D(randomGenerator.nextDouble() * 50, randomGenerator.nextDouble() * 50);
      double omega = (-0.5 + randomGenerator.nextDouble()) * 2;

      Asteroid a = new Asteroid(position, speed, omega, Asteroid.AsteroidSize.HUGE);
      asteroids.add(a);
      frame.addRenderObject(a);
    }

    //Init ship
    playerShip = new BasicShip(new Vector2D(frame.getWindowWidth() / 2, frame.getWindowHeight() / 2));
    playerShip.raiseShield(true);
    frame.addRenderObject(playerShip);
    frame.addRenderObject(scoreBoard);
  }

  public synchronized void calculateTick() {
    if (lastTickTimestamp == 0) {
      lastTickTimestamp = System.currentTimeMillis();
    }
    if (asteroids.isEmpty()) {
      initLevel();
    } else {
      //Calculate deltaT
      long currentTime = System.currentTimeMillis();
      long deltaT = currentTime - lastTickTimestamp;
      lastTickTimestamp = currentTime;
      int windowWidth = frame.getWindowWidth();
      int windowHeight = frame.getWindowHeight();
      //Update asteroids
      for (Asteroid a : asteroids) {
        a.update(deltaT, windowWidth, windowHeight);
      }

      //Update projectiles
      Set<Projectile> projectilesToRemove = new HashSet<>();
      Set<Asteroid> destroyedAsteroids = new HashSet<>();
      List<Asteroid> newAsteroids = new LinkedList<>();
      for (Projectile m : projectiles) {
        m.update(deltaT, windowWidth, windowHeight);

        //Check hits
        for (Asteroid asteroid : asteroids) {
          if (!destroyedAsteroids.contains(asteroid) && !projectilesToRemove.contains(m)) {
            double dx = m.getPosition().x - asteroid.getPosition().x;
            double dy = m.getPosition().y - asteroid.getPosition().y;
            double cr = asteroid.getCollisionRadius();
            if (dx * dx + dy * dy > cr * cr) continue;
          }
          if (!destroyedAsteroids.contains(asteroid) && !projectilesToRemove.contains(m) && m.collidesWith(asteroid)) {
            projectilesToRemove.add(m);
            asteroid.setHp(asteroid.getHp() - m.getDamage());
            if (asteroid.getHp() <= 0) {
              //Destroy asteroid
              destroyedAsteroids.add(asteroid);
              scoreBoard.addPoints(asteroid.getScore());
              //Spawn new asteroids
              AsteroidSize size = AsteroidSize.getSmaller(asteroid.getSize());
              spawnPickup(asteroid.getPosition());
              if (size != null) {
                Vector2D parentSpeed = asteroid.getVelocity();
                Vector2D parentPosition = asteroid.getPosition();
                double ejectionAngle = randomGenerator.nextDouble() * Math.PI;

                Vector2D position1 = new Vector2D(10, 0).rotate(ejectionAngle).add(parentPosition);
                Vector2D speed1 = new Vector2D(randomGenerator.nextDouble() * 65, 0).rotate(ejectionAngle).add(parentSpeed);
                double omega1 = (-0.5 + randomGenerator.nextDouble()) * 2;

                Vector2D position2 = new Vector2D(-10, 0).rotate(ejectionAngle).add(parentPosition);
                Vector2D speed2 = new Vector2D(-randomGenerator.nextDouble() * 65, 0).rotate(ejectionAngle).add(parentSpeed);
                double omega2 = (-0.5 + randomGenerator.nextDouble()) * 2;

                Asteroid a1 = new Asteroid(position1, speed1, omega1, size);
                Asteroid a2 = new Asteroid(position2, speed2, omega2, size);

                newAsteroids.add(a1);
                newAsteroids.add(a2);
              }
            }
          }
        }

        if (m.timedOut()) {
          projectilesToRemove.add(m);
        }
      }
      projectiles.removeAll(projectilesToRemove);
      for (Projectile m : projectilesToRemove) {
        frame.removeRenderObject(m);
      }

      asteroids.removeAll(destroyedAsteroids);
      for (Asteroid a : destroyedAsteroids) {
        frame.removeRenderObject(a);
      }

      asteroids.addAll(newAsteroids);
      for (Asteroid a : newAsteroids) {
        frame.addRenderObject(a);
      }

      //Update pickups
      Set<WeaponPickup> pickupsToRemove = new HashSet<>();
      for (WeaponPickup pickup : pickups) {
        pickup.update(deltaT, windowWidth, windowHeight);
        if (playerShip != null) {
          double dist = Vector2D.substractVectors(playerShip.getPosition(), pickup.getPosition()).abs();
          if (dist < 25) {
            playerShip.setWeapon(pickup.getWeapon());
            pickupsToRemove.add(pickup);
          }
        }
      }
      pickups.removeAll(pickupsToRemove);
      for (WeaponPickup p : pickupsToRemove) {
        frame.removeRenderObject(p);
      }

      //Update shield pickups
      Set<ShieldPickup> shieldPickupsToRemove = new HashSet<>();
      for (ShieldPickup sp : shieldPickups) {
        sp.update(deltaT, windowWidth, windowHeight);
        if (playerShip != null) {
          double dist = Vector2D.substractVectors(playerShip.getPosition(), sp.getPosition()).abs();
          if (dist < 25) {
            playerShip.raiseShield(true);
            shieldPickupsToRemove.add(sp);
          }
        }
      }
      shieldPickups.removeAll(shieldPickupsToRemove);
      for (ShieldPickup sp : shieldPickupsToRemove) {
        frame.removeRenderObject(sp);
      }

      //Update ship
      if (playerShip != null) {
        playerShip.update(deltaT, windowWidth, windowHeight);
        //Check collision
        for (Asteroid asteroid : asteroids) {
          if (playerShip.collidesWith(asteroid)) {
            scoreBoard.addLive(-1);
            frame.removeRenderObject(playerShip);
            if (scoreBoard.getLives() >= 0) {
              playerShip = new BasicShip(new Vector2D(windowWidth / 2, windowHeight / 2));
              playerShip.raiseShield(true);
              frame.addRenderObject(playerShip);
            } else {
              //Game over
              playerShip = null;
              frame.addRenderObject(new GameOverOverlay());
            }
            break;
          }
        }
        List<Projectile> shots = playerShip != null ? playerShip.getProjectiles() : new LinkedList<>();
        projectiles.addAll(shots);
        for (Projectile p : shots) {
          frame.addRenderObject(p);
        }

        scoreBoard.setCurrentWeapon(playerShip != null ? playerShip.getWeapon() : null);
      }
    }

  }

  public void stop() {
    running = false;
  }

  public void start() {
    running = true;
    lastTickTimestamp = System.currentTimeMillis();
    gameThread = new Thread(() -> {
      while (running) {
        long frameStart = System.currentTimeMillis();
        calculateTick();
        SwingUtilities.invokeLater(frame::render);
        long elapsed = System.currentTimeMillis() - frameStart;
        long sleepTime = FRAME_BUDGET_MS - elapsed;
        if (sleepTime > 0) {
          try {
            Thread.sleep(sleepTime);
          } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            break;
          }
        }
      }
    }, "game-loop");
    gameThread.setDaemon(true);
    gameThread.start();
  }

  private void spawnPickup(Vector2D position) {
    // Chance to spawn a pickup (0.00-0.10: weapon, 0.10-0.15: shield)
    double dropRoll = randomGenerator.nextDouble();
    if (dropRoll < 0.10) {
      Vector2D pickupSpeed = new Vector2D(randomGenerator.nextDouble() * 30 - 15, randomGenerator.nextDouble() * 30 - 15);
      double pickupOmega = (-0.5 + randomGenerator.nextDouble()) * 2;
      double pickupRoll = randomGenerator.nextDouble();
      WeaponPickup pickup;
      if (pickupRoll < 0.40) {
        pickup = new DoubleBlasterPickup(position, pickupSpeed, 0, pickupOmega);
      } else if (pickupRoll < 0.75) {
        pickup = new GatlingBlasterPickup(position, pickupSpeed, 0, pickupOmega);
      } else {
        pickup = new SpreadBlasterPickup(position, pickupSpeed, 0, pickupOmega);
      }
      pickups.add(pickup);
      frame.addRenderObject(pickup);
    } else if (dropRoll < 0.15) {
      // 5% chance for shield pickup
      double pickupOmega = (-0.5 + randomGenerator.nextDouble()) * 3;
      Vector2D pickupSpeed = new Vector2D((-0.5 + randomGenerator.nextDouble()) * 60, (-0.5 + randomGenerator.nextDouble()) * 60);
      ShieldPickup shieldPickup = new ShieldPickup(position, pickupSpeed, 0, pickupOmega);
      shieldPickups.add(shieldPickup);
      frame.addRenderObject(shieldPickup);
    }
  }

  public Ship getShip() {
    return playerShip;
  }

}
