package lu.unreal.asteroids.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;
import java.util.concurrent.ThreadLocalRandom;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import lu.unreal.asteroids.ui.training.Session;
import lu.unreal.asteroids.world.GameMode;
import lu.unreal.asteroids.world.Rules;
import lu.unreal.asteroids.world.World;

/** A game for a person at the keyboard. It runs on Swing's thread only, and only while the panel is in a window. */
@SuppressWarnings("serial") // never serialized
final class PlayPanel extends JPanel {
    private static final int TIMER_MILLIS = 10;
    private static final Color SHADE = new Color(0, 0, 0, 160);

    private final Runnable toMenu;
    private final Rules rules;
    private final GameMode mode;
    private final Session session;
    private final WorldPainter painter = new WorldPainter();
    private final KeyboardPlayer player = new KeyboardPlayer();
    private final StepClock clock = new StepClock();
    private final Timer timer = new Timer(TIMER_MILLIS, _ -> tick(System.nanoTime()));
    private final KeyEventDispatcher keys = this::keyEvent;
    private final WindowFocusListener focus = new WindowFocusListener() {
        @Override
        public void windowGainedFocus(WindowEvent e) {
            requestFocusInWindow();
        }

        @Override
        public void windowLostFocus(WindowEvent e) {
            focusLost();
        }
    };
    private World world;
    /** Shown while the game is paused or over, otherwise {@code null}. */
    private TextMenu menu;
    private boolean escapeHeld;
    /** The window around this panel, or {@code null}. */
    private Window window;

    /** @param session remembers whether the points for asteroids are shown, also for the next game */
    PlayPanel(Runnable toMenu, Rules rules, GameMode mode, Session session) {
        super(new BorderLayout());
        this.toMenu = toMenu;
        this.rules = rules;
        this.mode = mode;
        this.session = session;
        painter.setAsteroidPoints(session.asteroidPoints());
        setFocusable(true);
        startGame();
    }

    private void startGame() {
        long seed = ThreadLocalRandom.current().nextLong();
        world = switch (mode) {
            case LEVELS -> new World(seed, rules.extraShips(), rules);
            case SURVIVAL -> World.survival(seed, rules);
        };
        player.reset();
        resume();
    }

    World world() {
        return world;
    }

    /** Whether the game is neither paused nor over. */
    boolean running() {
        return menu == null;
    }

    /** Plays the steps that are due. */
    void tick(long nowNanos) {
        if (!running()) {
            return;
        }
        int due = clock.dueSteps(nowNanos);
        for (int i = 0; i < due && !world.gameOver(); i++) {
            world.step(player.decide(world));
        }
        if (world.gameOver()) {
            show(new TextMenu("GAME OVER", Color.RED, "Score: " + world.score() + "     "
                    + WorldPainter.progress(world))
                    .with("Play again", this::startGame)
                    .with("Menu", toMenu));
        } else if (due > 0) {
            repaint();
        }
    }

    private void pause() {
        if (running()) {
            show(new TextMenu("PAUSED", Color.WHITE, "")
                    .with("Continue", this::resume)
                    .withSwitch("Asteroid points", session.asteroidPoints(), this::showAsteroidPoints)
                    .with("Menu", toMenu));
        }
    }

    private void showAsteroidPoints(boolean shown) {
        session.setAsteroidPoints(shown);
        painter.setAsteroidPoints(shown);
        repaint();
    }

    private void show(TextMenu newMenu) {
        timer.stop();
        menu = newMenu;
        add(menu);
        changed();
    }

    private void resume() {
        if (menu != null) {
            remove(menu);
            menu = null;
        }
        clock.restart();
        if (isDisplayable()) {
            timer.start();
        }
        changed();
    }

    private void changed() {
        requestFocusInWindow();
        revalidate();
        repaint();
    }

    /** Pauses. The keys count as released, because their release goes to another window. */
    void focusLost() {
        player.releaseAll();
        escapeHeld = false;
        pause();
    }

    /** Sees all keys, also while an entry of a menu has the focus, so that no release is missed. */
    private boolean keyEvent(KeyEvent e) {
        // Keys typed into another window, such as a dialog, are not for the game.
        if (SwingUtilities.getRoot(e.getComponent()) == window) {
            if (e.getID() == KeyEvent.KEY_PRESSED) {
                pressed(e.getKeyCode());
            } else if (e.getID() == KeyEvent.KEY_RELEASED) {
                released(e.getKeyCode());
            }
        }
        return false;
    }

    void pressed(int keyCode) {
        player.pressed(keyCode);
        if (keyCode == KeyEvent.VK_ESCAPE && !escapeHeld) { // a held key repeats
            escapeHeld = true;
            if (running()) {
                pause();
            } else if (!world.gameOver()) {
                resume();
            }
        }
    }

    void released(int keyCode) {
        player.released(keyCode);
        if (keyCode == KeyEvent.VK_ESCAPE) {
            escapeHeld = false;
        }
    }

    @Override
    public boolean requestFocusInWindow() {
        return menu == null ? super.requestFocusInWindow() : menu.requestFocusInWindow();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        window = SwingUtilities.getWindowAncestor(this);
        if (window != null) {
            window.addWindowFocusListener(focus);
        }
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keys);
        if (running()) {
            clock.restart();
            timer.start();
        }
    }

    @Override
    public void removeNotify() {
        timer.stop();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keys);
        if (window != null) {
            window.removeWindowFocusListener(focus);
            window = null;
        }
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        painter.paint((Graphics2D) g, world, getWidth(), getHeight());
        if (menu != null) {
            g.setColor(SHADE);
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}
