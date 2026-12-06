package fr.lanternemc.ui.components;

import javax.swing.*;
import java.awt.*;
import java.net.URL;

/** Fond de la fenêtre : image (resources/background.png) ou dégradé vert, assombri vers le bas. */
public class BackgroundPanel extends JPanel {

    private final Image image;

    public BackgroundPanel() {
        URL url = getClass().getResource("/background.png");
        image = url != null ? new ImageIcon(url).getImage() : null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int w = getWidth(), h = getHeight();

        if (image != null) {
            double scale = Math.max((double) w / image.getWidth(null), (double) h / image.getHeight(null));
            int iw = (int) (image.getWidth(null) * scale), ih = (int) (image.getHeight(null) * scale);
            g2.drawImage(image, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
        } else {
            g2.setPaint(new GradientPaint(0, 0, new Color(0x1F4A2E), w, h, new Color(0x0B0F14)));
            g2.fillRect(0, 0, w, h);
        }
        g2.setPaint(new GradientPaint(0, h * 0.35f, new Color(0, 0, 0, 0), 0, h, new Color(0, 0, 0, 190)));
        g2.fillRect(0, 0, w, h);
        g2.dispose();
    }
}