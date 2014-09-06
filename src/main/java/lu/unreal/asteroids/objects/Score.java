package lu.unreal.asteroids.objects;

import java.awt.Color;
import java.awt.Graphics2D;

import lu.unreal.asteroids.engine.interfaces.RenderObject;

public class Score implements RenderObject {
    private int score;
    private int lives;

    public Score(int score, int lives) {
	super();
	this.score = score;
	this.lives = lives;
    }

    @Override
    public String getId() {
	return "Score";
    }

    @Override
    public void render(Graphics2D g2, int windowWidth, int windowHeight) {
	g2.setColor(Color.WHITE);
	g2.drawString(String.format("Score: %d", score), 20, 45);
	g2.drawString(String.format("Remaining Lives: %d", lives), 20, 65);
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

    public void addScore(int score) {
	this.score += score;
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

}
