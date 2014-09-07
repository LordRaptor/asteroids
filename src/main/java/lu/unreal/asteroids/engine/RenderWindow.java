package lu.unreal.asteroids.engine;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import javax.swing.JFrame;

import lu.unreal.asteroids.engine.comparator.RenderObjectComparator;
import lu.unreal.asteroids.engine.interfaces.RenderObject;

public class RenderWindow extends JFrame {

    private static final long serialVersionUID = -1384578365529999713L;

    private static final RenderObjectComparator comperator = new RenderObjectComparator();

    private final List<RenderObject> renderOjects;

    private volatile BufferedImage[] buffers;
    private volatile int bufferIndex;

    public RenderWindow(int bufferSize, boolean fullScreen, int width, int height) {
	super();
	setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

	if (fullScreen) {
	    GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().setFullScreenWindow(this);
	} else {
	    setSize(width, height);
	    setResizable(false);
	}

	bufferIndex = 0;
	buffers = new BufferedImage[bufferSize];
	for (int i = 0; i < bufferSize; i++) {
	    buffers[i] = new BufferedImage(getWindowWidth(), getWindowHeight(), BufferedImage.TYPE_INT_RGB);
	}

	renderOjects = new ArrayList<>();
	setVisible(true);
    }

    @Override
    public void paint(Graphics g) {
	Insets insets = getInsets();
	((Graphics2D) g).drawImage(buffers[bufferIndex], null, insets.left, insets.top);
	synchronized (renderOjects) {
	    bufferIndex = (bufferIndex + 1) % buffers.length;
	    Graphics2D g2 = buffers[bufferIndex].createGraphics();
	    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
	    for (RenderObject renderOject : renderOjects) {
		renderOject.render(g2, getWindowWidth(), getWindowHeight());
	    }
	}

    }

    public void render() {
	repaint();
    }

    public void addRenderObject(RenderObject r) {
	synchronized (renderOjects) {
	    renderOjects.add(r);
	    Collections.sort(renderOjects, comperator);
	}
    }

    public void addRenderObjects(Collection<RenderObject> objects) {
	synchronized (renderOjects) {
	    renderOjects.addAll(objects);
	    Collections.sort(renderOjects, comperator);
	}
    }

    public boolean removeRenderObject(RenderObject r) {
	synchronized (renderOjects) {
	    return renderOjects.remove(r);
	}
    }

    public void clearRenderObjects() {
	synchronized (renderOjects) {
	    renderOjects.clear();
	}
    }

    public int getWindowWidth() {
	Insets insets = getInsets();
	return super.getWidth() - insets.left - insets.right;
    }

    public int getWindowHeight() {
	Insets insets = getInsets();
	return super.getHeight() - insets.top - insets.bottom;
    }
}
