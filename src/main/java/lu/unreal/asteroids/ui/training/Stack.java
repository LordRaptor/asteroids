package lu.unreal.asteroids.ui.training;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.LayoutManager;

/** Puts components below each other. Each gets the full width first, because text needs more lines if it is narrow. */
final class Stack implements LayoutManager {
    @Override
    public Dimension preferredLayoutSize(Container parent) {
        int height = 0;
        for (Component child : parent.getComponents()) {
            height += height(parent, child);
        }
        return new Dimension(parent.getWidth(), height);
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return preferredLayoutSize(parent);
    }

    @Override
    public void layoutContainer(Container parent) {
        int y = 0;
        for (Component child : parent.getComponents()) {
            int height = height(parent, child);
            child.setBounds(0, y, parent.getWidth(), height);
            y += height;
        }
    }

    private static int height(Container parent, Component child) {
        if (!child.isVisible()) {
            return 0;
        }
        // A text area ignores a size that is not larger than its border.
        child.setSize(Math.max(1, parent.getWidth()), Math.max(1000, child.getHeight()));
        return child.getPreferredSize().height;
    }

    @Override
    public void addLayoutComponent(String name, Component component) {
        // Nothing to remember.
    }

    @Override
    public void removeLayoutComponent(Component component) {
        // Nothing to forget.
    }
}
