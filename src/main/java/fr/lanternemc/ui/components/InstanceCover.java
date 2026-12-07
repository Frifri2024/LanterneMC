package fr.lanternemc.ui.components;

import java.awt.*;
import java.util.Random;

/**
 * "Jaquette" générée pour chaque instance : un dégradé coloré + des blocs façon Minecraft.
 * Toujours la même pour un même nom, sans aucune image à télécharger.
 */
public final class InstanceCover {

    private InstanceCover() {}

    public static Color baseColor(String name) {
        float hue = (name.hashCode() & 0xFFFF) / 65535f;
        return Color.getHSBColor(hue, 0.55f, 0.55f);
    }

    /** Dessine la jaquette dans le rectangle donné, avec des coins arrondis. */
    public static void paint(Graphics2D g, String name, int x, int y, int w, int h, int arc, int blockSize) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Shape clip = new java.awt.geom.RoundRectangle2D.Float(x, y, w, h, arc, arc);
        g2.clip(clip);

        float hue = (name.hashCode() & 0xFFFF) / 65535f;
        Color top = Color.getHSBColor(hue, 0.55f, 0.62f);
        Color bottom = Color.getHSBColor((hue + 0.08f) % 1f, 0.65f, 0.28f);
        g2.setPaint(new GradientPaint(x, y, top, x + w, y + h, bottom));
        g2.fillRect(x, y, w, h);

        // Blocs pseudo-aléatoires (graine = nom de l'instance)
        Random random = new Random(name.hashCode());
        for (int by = y; by < y + h; by += blockSize) {
            for (int bx = x; bx < x + w; bx += blockSize) {
                int r = random.nextInt(100);
                if (r < 22) {
                    g2.setColor(new Color(255, 255, 255, 8 + random.nextInt(18)));
                } else if (r < 44) {
                    g2.setColor(new Color(0, 0, 0, 14 + random.nextInt(30)));
                } else {
                    continue;
                }
                g2.fillRect(bx, by, blockSize, blockSize);
            }
        }
        g2.dispose();
    }
}