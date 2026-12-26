package lu.unreal.asteroids.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/** Sends the keys to the key bindings of the selected entry, which works without a window. */
class TextMenuTest {
    private final List<String> chosen = new ArrayList<>();
    private final TextMenu menu = new TextMenu("Title", Color.WHITE, "")
            .with("First", () -> chosen.add("First"))
            .with("Second", () -> chosen.add("Second"));

    @Test
    void enterChoosesTheSelectedEntry() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            type(KeyEvent.VK_ENTER);
            type(KeyEvent.VK_DOWN);
            type(KeyEvent.VK_ENTER);
        });
        assertEquals(List.of("First", "Second"), chosen);
    }

    @Test
    void spaceChoosesNothing() throws Exception {
        SwingUtilities.invokeAndWait(() -> type(KeyEvent.VK_SPACE));
        assertEquals(List.of(), chosen);
    }

    @Test
    void arrowKeysStopAtBothEnds() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("> First <", menu.selected().getText());
            type(KeyEvent.VK_UP);
            assertEquals("> First <", menu.selected().getText());
            type(KeyEvent.VK_DOWN);
            type(KeyEvent.VK_DOWN);
            assertEquals("> Second <", menu.selected().getText());
            type(KeyEvent.VK_UP);
            assertEquals("> First <", menu.selected().getText());
        });
    }

    private void type(int keyCode) {
        JButton entry = menu.selected();
        for (int id : new int[] {KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED}) {
            SwingUtilities.processKeyBindings(new KeyEvent(entry, id, 0, 0, keyCode, KeyEvent.CHAR_UNDEFINED));
        }
    }
}
