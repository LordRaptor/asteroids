package lu.unreal.asteroids.ui.training;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.util.Locale;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.DefaultTableCellRenderer;

/** The dark look that the training screens share. */
final class Look {
    static final Color BACKGROUND = new Color(0x0D0F14);
    static final Color RAISED = new Color(0x1B1F29);
    static final Color HOVER = new Color(0x2A3040);
    static final Color LINE = new Color(0x2A2F3A);
    static final Color TEXT = new Color(0xEFEFEF);
    static final Color MUTED = new Color(0xA3A7AF);
    static final Color DISABLED = new Color(0x5B606B);
    static final Color TEST_SCORE = new Color(0x338CED);
    static final Color AVERAGE_FITNESS = new Color(0xE76624);
    static final Color CHAMPION = new Color(0xFFD24A);
    static final Color WARNING = new Color(0xFBB315);
    static final Color ERROR = new Color(0xFF7B7B);
    static final String STAR = "\u2605";

    private Look() {
    }

    static Font font(int style, int size) {
        return new Font(Font.SANS_SERIF, style, size);
    }

    /** Writes a score with thousands separators and without decimals. */
    static String number(double value) {
        return String.format(Locale.ENGLISH, "%,d", Math.round(value));
    }

    static JLabel label(String text, int style, int size, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font(style, size));
        label.setForeground(color);
        return label;
    }

    /** Text of several lines that wraps. If it can have the focus, typed keys still reach the rest of the window. */
    static JTextArea paragraph(Color color) {
        JTextArea area = new ReadOnlyText();
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(font(Font.PLAIN, 13));
        area.setForeground(color);
        area.setBorder(null);
        return area;
    }

    @SuppressWarnings("serial") // never serialized
    private static final class ReadOnlyText extends JTextArea {
        /** Swing's text areas use up every typed character, even if they can't be edited. */
        @Override
        protected boolean processKeyBinding(KeyStroke key, KeyEvent e, int condition, boolean pressed) {
            return e.getID() != KeyEvent.KEY_TYPED && super.processKeyBinding(key, e, condition, pressed);
        }
    }

    static JTextField input(String name, String text, int columns) {
        JTextField input = new JTextField(text, columns);
        input.setName(name);
        input.setFont(font(Font.PLAIN, 15));
        input.setBackground(RAISED);
        input.setForeground(TEXT);
        input.setCaretColor(TEXT);
        input.setSelectionColor(TEST_SCORE);
        input.setSelectedTextColor(TEXT);
        input.setDisabledTextColor(DISABLED);
        input.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(DISABLED),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        return input;
    }

    static JCheckBox checkBox(String name, String text) {
        return plain(new JCheckBox(text), name);
    }

    static JRadioButton radioButton(String name, String text) {
        return plain(new JRadioButton(text), name);
    }

    private static <T extends AbstractButton> T plain(T button, String name) {
        button.setName(name);
        button.setFont(font(Font.PLAIN, 14));
        button.setForeground(MUTED);
        button.setOpaque(false);
        button.setBorder(BorderFactory.createEmptyBorder());
        return button;
    }

    static JButton button(String text, Runnable action) {
        JButton button = new FlatButton(text);
        button.setName(text);
        button.addActionListener(_ -> action.run());
        return button;
    }

    @SuppressWarnings("serial") // never serialized
    private static final class FlatButton extends JButton {
        FlatButton(String text) {
            super(text);
            setUI(new BasicButtonUI());
            setFont(font(Font.PLAIN, 14));
            setForeground(TEXT);
            setContentAreaFilled(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
            InputMap keys = getInputMap(WHEN_FOCUSED);
            keys.put(KeyStroke.getKeyStroke("ENTER"), "pressed");
            keys.put(KeyStroke.getKeyStroke("released ENTER"), "released");
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = smooth(g);
            boolean lit = isEnabled() && (getModel().isRollover() || getModel().isPressed() || isSelected());
            g2.setColor(lit ? HOVER : RAISED);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            if (isFocusOwner()) {
                g2.setColor(TEST_SCORE);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 7, 7);
            }
            g2.setFont(getFont());
            g2.setColor(isEnabled() ? getForeground() : DISABLED);
            var metrics = g2.getFontMetrics();
            g2.drawString(getText(), (getWidth() - metrics.stringWidth(getText())) / 2,
                    (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
            g2.dispose();
        }
    }

    static Graphics2D smooth(Graphics g) {
        Graphics2D copy = (Graphics2D) g.create();
        copy.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        copy.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        copy.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return copy;
    }

    /** Makes a table with one selected row at a time dark, and puts it into a scroll pane. */
    static JScrollPane scrollable(JTable table) {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setBackground(BACKGROUND);
        table.setForeground(TEXT);
        table.setSelectionBackground(HOVER);
        table.setSelectionForeground(TEXT);
        table.setFont(font(Font.PLAIN, 13));
        table.setRowHeight(24);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setDefaultRenderer(Object.class, new Cell(SwingConstants.LEFT));
        table.setDefaultRenderer(Number.class, new Cell(SwingConstants.RIGHT));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setBackground(BACKGROUND);
        table.getTableHeader().setPreferredSize(new Dimension(0, 28));
        JScrollPane scroll = scrollable((JComponent) table);
        scroll.setColumnHeaderView(table.getTableHeader());
        return scroll;
    }

    /** Puts a component into a dark scroll pane that only scrolls up and down. */
    static JScrollPane scrollable(JComponent content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setBackground(BACKGROUND);
        scroll.getViewport().setBackground(BACKGROUND);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        JScrollBar bar = scroll.getVerticalScrollBar();
        bar.setUI(new DarkScrollBar());
        bar.setPreferredSize(new Dimension(12, 0));
        bar.setBackground(BACKGROUND);
        bar.setUnitIncrement(24);
        return scroll;
    }

    /** A cell without the frame around the focused one, because the whole row is marked. */
    @SuppressWarnings("serial") // never serialized
    static class Cell extends DefaultTableCellRenderer {
        Cell(int alignment) {
            setHorizontalAlignment(alignment);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                                boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            return this;
        }
    }

    private static final class DarkScrollBar extends BasicScrollBarUI {
        @Override
        protected JButton createDecreaseButton(int orientation) {
            return noButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return noButton();
        }

        private static JButton noButton() {
            JButton button = new JButton();
            button.setPreferredSize(new Dimension(0, 0));
            button.setMargin(new Insets(0, 0, 0, 0));
            return button;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent bar, Rectangle track) {
            g.setColor(BACKGROUND);
            g.fillRect(track.x, track.y, track.width, track.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent bar, Rectangle thumb) {
            Graphics2D g2 = smooth(g);
            g2.setColor(isDragging || isThumbRollover() ? DISABLED : HOVER);
            g2.fillRoundRect(thumb.x + 2, thumb.y, thumb.width - 4, thumb.height, 8, 8);
            g2.dispose();
        }
    }
}
