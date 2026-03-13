package lu.unreal.asteroids.logic;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.HashMap;
import java.util.Map;

import lu.unreal.asteroids.engine.RenderWindow;
import lu.unreal.asteroids.objects.game.BasicShip.Rotation;
import lu.unreal.asteroids.objects.game.weapons.BasicBlaster;
import lu.unreal.asteroids.objects.game.weapons.DoubleBlaster;
import lu.unreal.asteroids.objects.game.weapons.GatlingBlaster;
import lu.unreal.asteroids.objects.game.weapons.SpreadBlaster;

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

    Action selectBasicBlaster = new SelectBasicBlasterAction();
    Action selectDoubleBlaster = new SelectDoubleBlasterAction();
    Action selectGatlingBlaster = new SelectGatlingBlasterAction();
    Action selectSpreadBlaster = new SelectSpreadBlasterAction();

    actionMap.put(KeyEvent.VK_UP, fireEngine);
    actionMap.put(KeyEvent.VK_W, fireEngine);

    actionMap.put(KeyEvent.VK_SPACE, fireWeapon);

    actionMap.put(KeyEvent.VK_LEFT, rotateLeft);
    actionMap.put(KeyEvent.VK_A, rotateLeft);

    actionMap.put(KeyEvent.VK_RIGHT, rotateRight);
    actionMap.put(KeyEvent.VK_D, rotateRight);

    actionMap.put(KeyEvent.VK_ESCAPE, quitGame);

    actionMap.put(KeyEvent.VK_1, selectBasicBlaster);
    actionMap.put(KeyEvent.VK_2, selectDoubleBlaster);
    actionMap.put(KeyEvent.VK_3, selectGatlingBlaster);
    actionMap.put(KeyEvent.VK_4, selectSpreadBlaster);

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

  private class SelectBasicBlasterAction implements Action {

    @Override
    public void execute(int keyEventId) {
      if (loop.getShip() == null) return;
      loop.getShip().setWeapon(new BasicBlaster());
    }

  }

  private class SelectDoubleBlasterAction implements Action {

    @Override
    public void execute(int keyEventId) {
      if (loop.getShip() == null) return;
      loop.getShip().setWeapon(new DoubleBlaster());
    }

  }

  private class SelectGatlingBlasterAction implements Action {

    @Override
    public void execute(int keyEventId) {
      if (loop.getShip() == null) return;
      loop.getShip().setWeapon(new GatlingBlaster());
    }

  }

  private class SelectSpreadBlasterAction implements Action {

    @Override
    public void execute(int keyEventId) {
      if (loop.getShip() == null) return;
      loop.getShip().setWeapon(new SpreadBlaster());
    }

  }
}
