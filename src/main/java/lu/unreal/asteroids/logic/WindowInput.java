package lu.unreal.asteroids.logic;

import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;

import lu.unreal.asteroids.engine.RenderWindow;

public class WindowInput implements WindowListener {
    private final GameLoop loop;
    private final RenderWindow frame;

    public WindowInput(GameLoop loop, RenderWindow frame) {
	this.loop = loop;
	this.frame = frame;

	frame.addWindowListener(this);
    }

    @Override
    public void windowOpened(WindowEvent e) {
    }

    @Override
    public void windowClosing(WindowEvent e) {
	loop.stop();
	frame.dispose();
    }

    @Override
    public void windowClosed(WindowEvent e) {
    }

    @Override
    public void windowIconified(WindowEvent e) {
	loop.stop();
    }

    @Override
    public void windowDeiconified(WindowEvent e) {
	loop.start();
    }

    @Override
    public void windowActivated(WindowEvent e) {
	loop.start();
    }

    @Override
    public void windowDeactivated(WindowEvent e) {
	loop.stop();
    }

}
