package lu.unreal.asteroids.ppo;

import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Frame;
import java.io.IOException;
import javax.swing.JFrame;

/** The window that shows how the player of a training plays, at first and later. */
final class PpoWindow {
    private PpoWindow() {
    }

    /**
     * Opens the window.
     *
     * @param round the snapshot to begin with, or -1 for the latest
     */
    static void open(PpoFolder folder, int round, boolean minimized) throws IOException {
        SnapshotPanel panel = new SnapshotPanel(folder, round);
        EventQueue.invokeLater(() -> {
            JFrame frame = new JFrame("Asteroids: learning with PPO");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            panel.setPreferredSize(new Dimension(1100, 860));
            frame.setContentPane(panel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            if (minimized) {
                frame.setFocusableWindowState(false);
                frame.setExtendedState(Frame.ICONIFIED);
            }
            frame.setVisible(true);
        });
    }
}
