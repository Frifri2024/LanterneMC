package fr.lanternemc.ui.components;

import fr.lanternemc.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.net.URL;

/**
 * Fond de la fenêtre : image (resources/background.png) ou fond sombre avec halos vert et ambre.
 * Le fond est calculé une seule fois par taille de fenêtre puis réutilisé (rapide).
 */
public class BackgroundPanel extends JPanel {

    private final Image image;
    private BufferedImage cache;

    public BackgroundPanel() {
        URL url = getClass().getResource("/background.png");
        image = url != null ? new ImageIcon(url).getImage() : null;
        setBackground(Theme.BG);
    }

    @Override
    protected void paintComponent(Graphics g) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (cache == null || cache.getWidth() != w || cache.getHeight() != h) cache = render(w, h);
        g.drawImage(cache, 0, 0, null);
    }

    private BufferedImage render(int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g2.setColor(Theme.BG);
        g2.fillRect(0, 0, w, h);
        if (image != null) {
            double scale = Math.max((double) w / image.getWidth(null), (double) h / image.getHeight(null));
            int iw = (int) (image.getWidth(null) * scale), ih = (int) (image.getHeight(null) * scale);
            g2.drawImage(image, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
            g2.setColor(new Color(11, 14, 19, 200));
            g2.fillRect(0, 0, w, h);
        } else {
            glow(g2, w, h, w * 0.85f, -h * 0.1f, Math.max(w, h) * 0.75f, new Color(60, 133, 39, 70));
            glow(g2, w, h, w * 0.25f, h * 1.05f, Math.max(w, h) * 0.6f, new Color(245, 165, 36, 26));
        }
        g2.dispose();
        return img;
    }

    private static void glow(Graphics2D g2, int w, int h, float x, float y, float radius, Color color) {
        g2.setPaint(new RadialGradientPaint(new Point2D.Float(x, y), radius, new float[]{0f, 1f},
                new Color[]{color, new Color(color.getRed(), color.getGreen(), color.getBlue(), 0)}));
        g2.fillRect(0, 0, w, h);
    }
}