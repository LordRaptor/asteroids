package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

/** A screen with a title, something in the middle, a message and buttons. Escape goes back. */
@SuppressWarnings("serial") // never serialized
abstract class Form extends JPanel {
    private static final int LARGEST_WIDTH = 760;

    private final JTextArea message = Look.paragraph(Look.MUTED);
    private final JPanel frame = new JPanel(new BorderLayout(0, 14));
    /** Whether the user has left, so that a run opened since then must be closed again. */
    private boolean left;

    Form(String title, Runnable back) {
        super(null);
        setBackground(Look.BACKGROUND);
        frame.setOpaque(false);
        frame.add(Look.label(title, Font.BOLD, 28, Look.TEXT), BorderLayout.NORTH);
        message.setName("message");
        message.setFont(Look.font(Font.PLAIN, 14));
        add(frame);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke("ESCAPE"), "back");
        getActionMap().put("back", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                left = true;
                back.run();
            }
        });
    }

    /** Fills the screen below the title. */
    final void fill(JComponent middle, List<JButton> buttons) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        buttons.forEach(row::add);
        JPanel bottom = new JPanel(new BorderLayout(0, 12));
        bottom.setOpaque(false);
        bottom.add(message);
        bottom.add(row, BorderLayout.SOUTH);
        frame.add(middle);
        frame.add(bottom, BorderLayout.SOUTH);
    }

    final JButton backButton() {
        return Look.button("Back", this::leave);
    }

    final void leave() {
        getActionMap().get("back").actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, "back"));
    }

    final boolean left() {
        return left;
    }

    final void say(String text, boolean problem) {
        message.setText(text);
        message.setForeground(problem ? Look.ERROR : Look.MUTED);
        revalidate();
        repaint();
    }

    @Override
    public void doLayout() {
        int margin = Math.clamp(getWidth() / 20, 8, 60);
        int width = Math.max(0, Math.min(LARGEST_WIDTH, getWidth() - 2 * margin));
        // A text area only knows its height once it knows its width.
        message.setSize(width, Math.max(1, message.getHeight()));
        frame.setBounds((getWidth() - width) / 2, margin, width, Math.max(0, getHeight() - 2 * margin));
    }

    /** Also leaves when the window closes or shows something else. */
    @Override
    public void removeNotify() {
        left = true;
        super.removeNotify();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(LARGEST_WIDTH, 600);
    }
}
