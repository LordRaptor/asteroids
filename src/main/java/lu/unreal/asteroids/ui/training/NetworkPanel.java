package lu.unreal.asteroids.ui.training;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import javax.swing.JComponent;
import javax.swing.JPanel;
import lu.unreal.asteroids.player.BrainPlayer;
import lu.unreal.asteroids.player.Player;
import lu.unreal.asteroids.player.Senses;
import lu.unreal.asteroids.ppo.PolicyPilot;
import lu.unreal.asteroids.training.Method;
import lu.unreal.asteroids.training.TrainingSettings;
import lu.unreal.omnius.viewer.GenomeView;

/** Shows the network of a player at work, in the way that fits how it was trained. */
@SuppressWarnings("serial") // never serialized
final class NetworkPanel extends JPanel {
    private final GenomeView genome = new GenomeView();
    private final PolicyView policy;
    private final JComponent view;

    NetworkPanel(TrainingSettings settings) {
        super(new BorderLayout());
        policy = new PolicyView(settings.inputs().labels());
        genome.setInputLabels(settings.inputs().labels());
        genome.setOutputLabels(Senses.OUTPUT_LABELS);
        view = settings.method() == Method.PPO ? policy : genome;
        setBackground(Look.BACKGROUND);
        setForeground(Look.TEXT);
        add(view);
    }

    /** Shows the values of the last decision. */
    void show(Player player) {
        switch (player) {
            case BrainPlayer evolved -> genome.showBrain(evolved.brain());
            case PolicyPilot pilot -> policy.show(pilot);
            default -> clear();
        }
    }

    void clear() {
        genome.clear();
        policy.show(null);
    }

    @Override
    public void setFont(Font font) {
        super.setFont(font);
        if (view != null) { // The constructor of the superclass sets one too.
            view.setFont(font);
        }
    }

    @Override
    public void setBackground(Color color) {
        super.setBackground(color);
        if (view != null) {
            view.setBackground(color);
        }
    }

    @Override
    public void setForeground(Color color) {
        super.setForeground(color);
        if (view != null) {
            view.setForeground(color);
        }
    }
}
