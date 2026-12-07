package fr.lanternemc.ui.components;

import fr.lanternemc.ui.Theme;

import javax.swing.*;
import java.awt.*;

/** Panneau aux coins arrondis, semi-transparent, avec un fin liseré. */
public class Card extends JPanel {

    private final int arc;
    private final Color fill;

    public Card(LayoutManager layout) {
        this(layout, Theme.CARD, 22);
    }

    public Card(LayoutManager layout, Color fill, int arc) {
        super(layout);
        this.fill = fill;
        this.arc = arc;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(fill);
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
        g2.setColor(Theme.CARD_BORDER);
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
        g2.dispose();
    }
}