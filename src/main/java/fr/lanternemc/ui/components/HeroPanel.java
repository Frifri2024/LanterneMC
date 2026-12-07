package fr.lanternemc.ui.components;

import fr.lanternemc.instance.Instance;
import fr.lanternemc.ui.Theme;

import javax.swing.*;
import java.awt.*;

/** Grande bannière de l'instance sélectionnée (jaquette en fond, contenu par-dessus). */
public class HeroPanel extends JPanel {

    private static final int ARC = 28;
    private String coverName;

    public HeroPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
    }

    /** null = pas d'instance (fond neutre). */
    public void setInstance(Instance instance) {
        coverName = instance == null ? null : instance.name;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();

        if (coverName != null) {
            InstanceCover.paint(g2, coverName, 0, 0, w, h, ARC, 28);
        } else {
            g2.setColor(Theme.CARD);
            g2.fillRoundRect(0, 0, w, h, ARC, ARC);
        }
        // Voile sombre en bas pour la lisibilité du texte
        g2.clip(new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, ARC, ARC));
        g2.setPaint(new GradientPaint(0, h * 0.15f, new Color(0, 0, 0, 0), 0, h, new Color(8, 10, 14, 215)));
        g2.fillRect(0, 0, w, h);
        g2.setColor(Theme.CARD_BORDER);
        g2.drawRoundRect(0, 0, w - 1, h - 1, ARC, ARC);
        g2.dispose();
    }
}