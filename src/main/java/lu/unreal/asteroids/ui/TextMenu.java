package lu.unreal.asteroids.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import lu.unreal.asteroids.world.Field;

/**
 * A title, a line of text and entries to choose from, in the middle of a see-through panel. Everything grows and
 * shrinks with the panel like the playfield does. Up, Down, Enter and the mouse work, but Space does not: whoever
 * still holds the fire key when the game ends must not choose something by accident.
 */
@SuppressWarnings("serial") // never serialized
final class TextMenu extends JPanel {
    private static final int TITLE_SIZE = 72;
    private static final int TEXT_SIZE = 24;
    private static final int LINE_HEIGHT = 50;

    private final JLabel title;
    private final JLabel text;
    private final List<JButton> buttons = new ArrayList<>();
    /** The entry shown as selected. It also gets the focus. */
    private JButton selected;
    private double scale;

    TextMenu(String title, Color titleColor, String text) {
        super(null);
        setOpaque(false);
        this.title = label(title, titleColor);
        this.text = label(text, Color.WHITE);
        InputMap keys = getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        keys.put(KeyStroke.getKeyStroke("UP"), "up");
        keys.put(KeyStroke.getKeyStroke("DOWN"), "down");
        getActionMap().put("up", action(() -> moveSelection(-1)));
        getActionMap().put("down", action(() -> moveSelection(1)));
    }

    private JLabel label(String text, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setForeground(color);
        add(label);
        return label;
    }

    /** Adds an entry below the others. */
    TextMenu with(String name, Runnable whenChosen) {
        addEntry(name).addActionListener(_ -> whenChosen.run());
        return this;
    }

    /** Adds an entry that switches something on and off, and says which of them it is now. The menu stays open. */
    TextMenu withSwitch(String name, boolean on, Consumer<Boolean> whenSwitched) {
        JButton button = addEntry(switchName(name, on));
        button.addActionListener(_ -> {
            boolean nowOn = !button.getName().equals(switchName(name, true));
            rename(button, switchName(name, nowOn));
            mark(button);
            whenSwitched.accept(nowOn);
        });
        return this;
    }

    private static String switchName(String name, boolean on) {
        return name + (on ? ": on" : ": off");
    }

    private static void rename(JButton button, String name) {
        button.setName(name);
        button.getAccessibleContext().setAccessibleName(name);
    }

    private JButton addEntry(String name) {
        JButton button = new JButton(name);
        rename(button, name);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        InputMap keys = button.getInputMap(JComponent.WHEN_FOCUSED);
        keys.put(KeyStroke.getKeyStroke("SPACE"), "none");
        keys.put(KeyStroke.getKeyStroke("released SPACE"), "none");
        keys.put(KeyStroke.getKeyStroke("ENTER"), "pressed");
        keys.put(KeyStroke.getKeyStroke("released ENTER"), "released");
        button.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                mark(button);
            }
        });
        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                select(button);
            }
        });
        buttons.add(button);
        add(button);
        mark(buttons.getFirst());
        scale = 0; // the new button has no font yet
        return button;
    }

    private static AbstractAction action(Runnable action) {
        return new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        };
    }

    /** Stops at both ends, so that a held thrust key always ends at the first entry. */
    private void moveSelection(int by) {
        select(buttons.get(Math.clamp(buttons.indexOf(selected) + by, 0, buttons.size() - 1)));
    }

    private boolean select(JButton button) {
        mark(button);
        return button.requestFocusInWindow();
    }

    private void mark(JButton button) {
        selected = button;
        for (JButton each : buttons) {
            each.setForeground(each == selected ? Color.YELLOW : Color.LIGHT_GRAY);
            each.setText(each == selected ? "> " + each.getName() + " <" : each.getName());
        }
    }

    /** Selects the first entry. */
    @Override
    public boolean requestFocusInWindow() {
        return select(buttons.getFirst());
    }

    JButton selected() {
        return selected;
    }

    @Override
    public void doLayout() {
        double newScale = Math.min(getWidth() / Field.WIDTH, getHeight() / Field.HEIGHT);
        // Setting a font asks for another layout, so it must not happen every time.
        if (newScale != scale) {
            scale = newScale;
            title.setFont(font(Font.BOLD, TITLE_SIZE));
            text.setFont(font(Font.PLAIN, TEXT_SIZE));
            buttons.forEach(button -> button.setFont(font(Font.PLAIN, TEXT_SIZE)));
        }
        int line = scaled(LINE_HEIGHT);
        int y = getHeight() / 2 - (4 + buttons.size()) * line / 2;
        title.setBounds(0, y, getWidth(), 2 * line);
        text.setBounds(0, y + 2 * line, getWidth(), line);
        y += 4 * line;
        int width = scaled(400);
        for (JButton button : buttons) {
            button.setBounds((getWidth() - width) / 2, y, width, line);
            y += line;
        }
    }

    private Font font(int style, int size) {
        return new Font("Arial", style, Math.max(1, scaled(size)));
    }

    private int scaled(int size) {
        return (int) Math.round(size * scale);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension((int) Field.WIDTH, (int) Field.HEIGHT);
    }
}
