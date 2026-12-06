package fr.lanternemc.ui.components;

import fr.lanternemc.skin.SkinRenderer;
import fr.lanternemc.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Affiche le personnage de face, agrandi en pixels nets. */
public class SkinPreview extends JComponent {

    private BufferedImage front;

    public SkinPreview() {
        setPreferredSize(new Dimension(200, 300));
        setOpaque(false);
    }

    public void setSkin(BufferedImage skin) {
        front = skin == null ? null : SkinRenderer.renderFront(skin);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (front == null) {
            g2.setColor(Theme.TEXT_DIM);
            g2.setFont(getFont().deriveFont(14f));
            String text = "Aucun skin";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, getHeight() / 2);
            g2.dispose();
            return;
        }

        double scale = Math.min((double) getWidth() / front.getWidth(), (getHeight() - 12.0) / front.getHeight());
        int w = (int) (front.getWidth() * scale), h = (int) (front.getHeight() * scale);
        int x = (getWidth() - w) / 2, y = (getHeight() - h - 12) / 2;

        int s = (int) Math.max(1, scale);
        g2.setColor(new Color(0, 0, 0, 110));
        g2.fillOval(x - s * 2, y + h - s, w + s * 4, s * 3);   // ombre

        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.drawImage(front, x, y, w, h, null);
        g2.dispose();
    }
}