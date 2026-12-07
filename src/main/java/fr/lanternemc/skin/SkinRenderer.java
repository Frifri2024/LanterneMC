package fr.lanternemc.skin;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Assemble la vue de face d'un personnage à partir d'un fichier de skin (64×64 ou 64×32). */
public final class SkinRenderer {

    private SkinRenderer() {}

    /** Skin "fin" (bras de 3 pixels) : la zone (54,20) est vide sur ces skins. */
    public static boolean isSlim(BufferedImage skin) {
        return skin.getHeight() == 64 && (skin.getRGB(54, 20) >>> 24) == 0;
    }

    /** Image de face en taille réelle (14 ou 16 × 32 pixels). */
    public static BufferedImage renderFront(BufferedImage skin) {
        boolean modern = skin.getHeight() == 64;
        int arm = isSlim(skin) ? 3 : 4;
        BufferedImage out = new BufferedImage(8 + 2 * arm, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();

        //                source(x, y, w, h)        destination(x, y)
        part(g, skin, 8, 8, 8, 8, arm, 0, false);          // tête
        part(g, skin, 20, 20, 8, 12, arm, 8, false);       // corps
        part(g, skin, 44, 20, arm, 12, 0, 8, false);       // bras droit
        part(g, skin, 4, 20, 4, 12, arm, 20, false);       // jambe droite

        if (modern) {
            part(g, skin, 36, 52, arm, 12, arm + 8, 8, false);  // bras gauche
            part(g, skin, 20, 52, 4, 12, arm + 4, 20, false);   // jambe gauche
            part(g, skin, 20, 36, 8, 12, arm, 8, false);        // veste
            part(g, skin, 44, 36, arm, 12, 0, 8, false);        // manche droite
            part(g, skin, 52, 52, arm, 12, arm + 8, 8, false);  // manche gauche
            part(g, skin, 4, 36, 4, 12, arm, 20, false);        // pantalon droit
            part(g, skin, 4, 52, 4, 12, arm + 4, 20, false);    // pantalon gauche
        } else {
            part(g, skin, 44, 20, 4, 12, arm + 8, 8, true);     // ancien format : côté gauche = miroir
            part(g, skin, 4, 20, 4, 12, arm + 4, 20, true);
        }
        part(g, skin, 40, 8, 8, 8, arm, 0, false);         // chapeau

        g.dispose();
        return out;
    }

    /** Tête du skin (visage + couche chapeau), 8 × 8 pixels. */
    public static BufferedImage renderHead(BufferedImage skin) {
        BufferedImage out = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(skin, 0, 0, 8, 8, 8, 8, 16, 16, null);
        g.drawImage(skin, 0, 0, 8, 8, 40, 8, 48, 16, null);
        g.dispose();
        return out;
    }

    private static void part(Graphics2D g, BufferedImage skin, int sx, int sy, int w, int h,
                             int dx, int dy, boolean mirror) {
        int left = mirror ? dx + w : dx;
        int right = mirror ? dx : dx + w;
        g.drawImage(skin, left, dy, right, dy + h, sx, sy, sx + w, sy + h, null);
    }
}