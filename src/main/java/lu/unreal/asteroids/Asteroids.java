package lu.unreal.asteroids;

import lu.unreal.asteroids.engine.RenderWindow;
import lu.unreal.asteroids.logic.GameLoop;
import lu.unreal.asteroids.logic.KeyInput;
import lu.unreal.asteroids.logic.WindowInput;

public class Asteroids {
  RenderWindow frame;
  GameLoop loop;

  public Asteroids(int width, int height) {

    frame = new RenderWindow(2, false, width, height);
    frame.setShowFPS(true);
    loop = new GameLoop(frame);
    new KeyInput(loop, frame);
    new WindowInput(loop, frame);

    loop.start();

  }

  public static void main(String[] args) {
    if (args.length == 1 && args[0].matches("\\d+x\\d+")) {
      String[] parts = args[0].split("x");
      int width = Integer.parseInt(parts[0]);
      int height = Integer.parseInt(parts[1]);
      new Asteroids(width, height);
    } else {
      new Asteroids(1280, 900);
    }

  }

}
