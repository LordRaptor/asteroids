package lu.unreal.asteroids.logic;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.HashMap;
import java.util.Map;

import lu.unreal.asteroids.engine.RenderWindow;
import lu.unreal.asteroids.objects.game.BasicShip.Rotation;

public class KeyInput implements KeyListener {
  private final GameLoop loop;
  private final RenderWindow frame;

  private Map<Integer, Action> actionMap;

  public KeyInput(GameLoop loop, RenderWindow frame) {
    this.loop = loop;
    this.frame = frame;

    frame.addKeyListener(this);
    actionMap = new HashMap<>();

    initKeyMap();
  }

  private void initKeyMap() {
    Action fireEngine = new FireEngineAction();
    Action fireWeapon = new FireWeaponAction();
    Action rotateLeft = new RotateLeftAction();
    Action rotateRight = new RotateRightAction();
    Action quitGame = new QuitGameAction();

    actionMap.put(KeyEvent.VK_UP, fireEngine);
    actionMap.put(KeyEvent.VK_W, fireEngine);

    actionMap.put(KeyEvent.VK_SPACE, fireWeapon);

    actionMap.put(KeyEvent.VK_LEFT, rotateLeft);
    actionMap.put(KeyEvent.VK_A, rotateLeft);

    actionMap.put(KeyEvent.VK_RIGHT, rotateRight);
    actionMap.put(KeyEvent.VK_D, rotateRight);

    actionMap.put(KeyEvent.VK_ESCAPE, quitGame);
  }

  @Override
  public void keyTyped(KeyEvent e) {
  }

  @Override
  public void keyPressed(KeyEvent e) {
    if (actionMap.containsKey(e.getKeyCode())) {
      actionMap.get(e.getKeyCode()).execute(e.getID());
    }
  }

  @Override
  public void keyReleased(KeyEvent e) {
    if (actionMap.containsKey(e.getKeyCode())) {
      actionMap.get(e.getKeyCode()).execute(e.getID());
    }
  }

  private interface Action {
    public void execute(int keyEventId);
  }

  private class FireWeaponAction implements Action {

    @Override
    public void execute(int keyEventId) {
      if (loop.getShip() == null) return;
      switch (keyEventId) {
      case KeyEvent.KEY_PRESSED:
        loop.getShip().fireWeapon(true);
        break;
      case KeyEvent.KEY_RELEASED:
        loop.getShip().fireWeapon(false);
        break;
      }

    }
  }

  private class FireEngineAction implements Action {

    @Override
    public void execute(int keyEventId) {
      if (loop.getShip() == null) return;
      switch (keyEventId) {
      case KeyEvent.KEY_PRESSED:
        loop.getShip().fireEngine(true);
        break;
      case KeyEvent.KEY_RELEASED:
        loop.getShip().fireEngine(false);
        break;
      }
    }
  }

  private class RotateLeftAction implements Action {

    @Override
    public void execute(int keyEventId) {
      if (loop.getShip() == null) return;
      switch (keyEventId) {
      case KeyEvent.KEY_PRESSED:
        loop.getShip().rotate(Rotation.LEFT);
        break;
      case KeyEvent.KEY_RELEASED:
        loop.getShip().rotate(Rotation.NONE);
        break;
      }
    }
  }

  private class RotateRightAction implements Action {

    @Override
    public void execute(int keyEventId) {
      if (loop.getShip() == null) return;
      switch (keyEventId) {
      case KeyEvent.KEY_PRESSED:
        loop.getShip().rotate(Rotation.RIGHT);
        break;
      case KeyEvent.KEY_RELEASED:
        loop.getShip().rotate(Rotation.NONE);
        break;
      }
    }
  }

  private class QuitGameAction implements Action {

    @Override
    public void execute(int keyEventId) {
      loop.stop();
      frame.dispose();
    }

  }

}
