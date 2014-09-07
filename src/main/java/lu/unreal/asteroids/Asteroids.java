package lu.unreal.asteroids;

import lu.unreal.asteroids.engine.RenderWindow;
import lu.unreal.asteroids.logic.GameLoop;
import lu.unreal.asteroids.logic.KeyInput;
import lu.unreal.asteroids.logic.WindowInput;

public class Asteroids {
    RenderWindow frame;
    GameLoop loop;

    public Asteroids(boolean fullScreen) {

	frame = new RenderWindow(3, fullScreen, 1280, 1024);
	frame.setShowFPS(true);
	loop = new GameLoop(frame);
	new KeyInput(loop, frame);
	new WindowInput(loop, frame);

	loop.start();

    }

    public static void main(String[] args) {
	boolean fullScreen = false;
	if (args.length == 1 && args[0].equalsIgnoreCase("-f")) {
	    fullScreen = true;
	}
	new Asteroids(fullScreen);

    }

}
