package fr.lanternemc.ui.components;

import fr.lanternemc.skin.SkinRenderer;
import fr.lanternemc.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Tête du personnage (tirée du skin) dans un carré arrondi, ou l'initiale du pseudo. */
public class Avatar extends JComponent {

    private BufferedImage head;
    private String name = "";

    public Avatar(int size) {
        setPreferredSize(new Dimension(size, size));
        setMinimumSize(new Dimension(size, size));
    }

    public void setSkin(BufferedImage skin) {
        head = skin == null ? null : SkinRenderer.renderHead(skin);
        repaint();
    }

    public void setName(String name) {
        this.name = name == null ? "" : name.trim();
        if (head == null) repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int s = Math.min(getWidth(), getHeight());
        int arc = s / 3;
        g2.clip(new java.awt.geom.RoundRectangle2D.Float(0, 0, s, s, arc, arc));

        if (head != null) {
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g2.drawImage(head, 0, 0, s, s, null);
        } else {
            g2.setPaint(new GradientPaint(0, 0, Theme.GREEN_LIGHT, s, s, Theme.GREEN.darker()));
            g2.fillRect(0, 0, s, s);
            String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            g2.setColor(Color.WHITE);
            g2.setFont(getFont().deriveFont(Font.BOLD, s * 0.45f));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(letter, (s - fm.stringWidth(letter)) / 2, (s + fm.getAscent() - fm.getDescent()) / 2);
        }
        g2.dispose();
    }
}