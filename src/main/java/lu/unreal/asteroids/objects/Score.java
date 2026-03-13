package lu.unreal.asteroids.objects;

import java.awt.Color;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.interfaces.RenderObject;
import lu.unreal.asteroids.objects.interfaces.Weapon;

public class Score implements RenderObject {
  private int score;
  private int lives;
  private int level;
  private Weapon currentWeapon;

  public Score(int score, int lives) {
    super();
    this.score = score;
    this.lives = lives;
    this.level = 0;
  }

  @Override
  public void render(Graphics2D g2, int windowWidth, int windowHeight) {
    g2.setColor(Color.WHITE);
    g2.drawString(String.format("Level: %d", level), 15, 15);
    g2.drawString(String.format("Score: %d", score), 15, 30);
    g2.drawString(String.format("Remaining Lives: %d", lives), 15, 45);
    if (currentWeapon != null) {
      String ammo = currentWeapon.getAmmoCount().map(a -> String.valueOf(a)).orElse("\u221e");
      g2.drawString(String.format("Weapon: %s [%s]", currentWeapon.getName(), ammo), 15, 60);
    }
  }

  @Override
  public int getZIndex() {
    return 1000;
  }

  public int getScore() {
    return score;
  }

  public void setScore(int score) {
    this.score = score;
  }

  public void addPoints(int points) {
    this.score += points;
  }

  public int getLives() {
    return lives;
  }

  public void setLives(int lives) {
    this.lives = lives;
  }

  public void addLive(int live) {
    this.lives += live;
  }

  public void increaseLevel() {
    level++;
  }

  public void setCurrentWeapon(Weapon weapon) {
    this.currentWeapon = weapon;
  }

}
