package fr.lanternemc.ui.components;

import javax.swing.*;
import java.awt.*;

/** Petite étiquette arrondie ("Fabric", "1.21.4"…). */
public class Chip extends JLabel {

    private final Color background;

    public Chip(String text, Color background, Color foreground) {
        super(text);
        this.background = background;
        setForeground(foreground);
        setFont(getFont().deriveFont(Font.BOLD, 12f));
        setBorder(BorderFactory.createEmptyBorder(5, 11, 5, 11));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(background);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
        g2.dispose();
        super.paintComponent(g);
    }
}