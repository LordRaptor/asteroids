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

  private static final RenderObjectComparator comparator = new RenderObjectComparator();

  private final List<RenderObject> renderObjects;
  private volatile boolean renderObjectsDirty;

  private volatile BufferedImage[] buffers;
  private volatile int bufferIndex;
  boolean debug;
  double frameTime;
  long lastFrameTimestamp;

  private final boolean fullScreen;

  public RenderWindow(int bufferSize, boolean fullScreen, int width, int height) {
    super();
    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);

    this.fullScreen = fullScreen;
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

    renderObjects = new ArrayList<>();
    renderObjectsDirty = false;
    lastFrameTimestamp = System.currentTimeMillis();
    setVisible(true);
  }

  @Override
  public void paint(Graphics g) {
    Insets insets = getInsets();
    ((Graphics2D) g).drawImage(buffers[bufferIndex], null, insets.left, insets.top);
  }

  public void render() {
    synchronized (renderObjects) {
      if (renderObjectsDirty) {
        Collections.sort(renderObjects, comparator);
        renderObjectsDirty = false;
      }
      int windowWidth = getWindowWidth();
      int windowHeight = getWindowHeight();
      int nextIndex = (bufferIndex + 1) % buffers.length;
      Graphics2D g2 = buffers[nextIndex].createGraphics();
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      for (RenderObject renderObject : renderObjects) {
        renderObject.render(g2, windowWidth, windowHeight);
      }
      if (debug) {
        long duration = System.currentTimeMillis() - lastFrameTimestamp;
        lastFrameTimestamp = System.currentTimeMillis();
        frameTime = frameTime * 0.95 + (duration / 1_000.0) * 0.05;
        g2.drawString(String.format("%.0f fps", 1.0 / frameTime), 15, windowHeight - 20);
      }
      bufferIndex = nextIndex;
    }
    repaint();
  }

  public void addRenderObject(RenderObject r) {
    synchronized (renderObjects) {
      renderObjects.add(r);
      renderObjectsDirty = true;
    }
  }

  public void addRenderObjects(Collection<RenderObject> objects) {
    synchronized (renderObjects) {
      renderObjects.addAll(objects);
      renderObjectsDirty = true;
    }
  }

  public boolean removeRenderObject(RenderObject r) {
    synchronized (renderObjects) {
      return renderObjects.remove(r);
    }
  }

  public void clearRenderObjects() {
    synchronized (renderObjects) {
      renderObjects.clear();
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

  public void setShowFPS(boolean showFps) {
    debug = showFps;
  }

  @Override
  public Insets getInsets() {
    if (fullScreen) {
      return new Insets(0, 0, 0, 0);
    }
    return super.getInsets();
  }
}
