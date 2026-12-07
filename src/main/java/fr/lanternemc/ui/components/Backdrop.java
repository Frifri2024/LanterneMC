package fr.lanternemc.ui.components;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;

/**
 * Fond flouté et assombri posé sur la fenêtre principale pendant qu'une fenêtre (popup) est ouverte.
 * Usage : Backdrop b = Backdrop.show(owner, onClick);  b.fadeIn(200);  ...  b.hide();
 * L'image finale (flou + voile sombre) est calculée une seule fois : l'animation ne fait que l'afficher.
 */
public final class Backdrop {

    private final JRootPane root;
    private final Component oldGlass;
    private final JComponent glass;
    private Image image;
    private float alpha;
    private Timer fade;

    private Backdrop(JRootPane root, Runnable onClick) {
        this.root = root;
        if (root == null) {   // fenêtre non compatible : ne fait rien
            oldGlass = null;
            glass = null;
            return;
        }
        oldGlass = root.getGlassPane();
        glass = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                if (image == null || alpha <= 0f) return;
                if (alpha >= 1f) {
                    g.drawImage(image, 0, 0, null);
                } else {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setComposite(AlphaComposite.SrcOver.derive(alpha));
                    g2.drawImage(image, 0, 0, null);
                    g2.dispose();
                }
            }
        };
        glass.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (onClick != null) onClick.run();
            }
        });
    }

    /**
     * Pose le fond flouté (invisible au départ) sur owner. Appeler fadeIn() pour le faire apparaître.
     * onClick (peut être null) est appelé quand on clique sur le fond.
     */
    public static Backdrop show(Window owner, Runnable onClick) {
        if (!(owner instanceof RootPaneContainer container) || !owner.isShowing()
                || container.getRootPane().getWidth() <= 0) {
            return new Backdrop(null, null);
        }
        Backdrop b = new Backdrop(container.getRootPane(), onClick);
        b.install();
        return b;
    }

    private void install() {
        // Le panneau prend la place du glass pane : sa taille est fixée par la fenêtre (sous la barre de titre)
        root.setGlassPane(glass);
        root.validate();
        Rectangle area = glass.getBounds();
        if (area.isEmpty()) area = new Rectangle(0, 0, root.getWidth(), root.getHeight());

        // Capture de la zone couverte
        BufferedImage shot = new BufferedImage(area.width, area.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = shot.createGraphics();
        g.translate(-area.x, -area.y);
        root.paint(g);
        g.dispose();

        // Image finale en taille réelle, au format de l'écran (affichage le plus rapide possible)
        BufferedImage small = blur(shot);
        GraphicsConfiguration gc = root.getGraphicsConfiguration();
        BufferedImage finalImage = gc != null
                ? gc.createCompatibleImage(area.width, area.height)
                : new BufferedImage(area.width, area.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D f = finalImage.createGraphics();
        f.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        f.drawImage(small, 0, 0, area.width, area.height, null);
        f.setColor(new Color(5, 7, 10, 100));   // assombrissement
        f.fillRect(0, 0, area.width, area.height);
        f.dispose();
        image = finalImage;

        alpha = 0f;
        glass.setVisible(true);
    }

    /** Fait apparaître le fond en fondu. */
    public void fadeIn(int durationMs) {
        if (glass == null) return;
        fade = Animator.animate(durationMs, v -> {
            alpha = (float) v;
            glass.repaint();
        });
    }

    /** Enlève le fond et remet la fenêtre comme avant. */
    public void hide() {
        if (glass == null) return;
        if (fade != null) fade.stop();
        glass.setVisible(false);
        root.setGlassPane(oldGlass);
        root.repaint();
        image = null;
    }

    private static BufferedImage blur(BufferedImage src) {
        int factor = 1, pad = 4;
        int sw = Math.max(1, src.getWidth() / factor), sh = Math.max(1, src.getHeight() / factor);
        // Image réduite avec une marge (copie étirée) pour que les bords soient flous eux aussi
        BufferedImage small = new BufferedImage(sw + 2 * pad, sh + 2 * pad, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, 0, 0, sw + 2 * pad, sh + 2 * pad, null);
        g.drawImage(src, pad, pad, sw, sh, null);
        g.dispose();

        float[] k = new float[25];
        java.util.Arrays.fill(k, 1f / 25f);
        ConvolveOp op = new ConvolveOp(new Kernel(5, 5, k), ConvolveOp.EDGE_NO_OP, null);
        for (int i = 0; i < 2; i++) small = op.filter(small, null);
        return small.getSubimage(pad, pad, sw, sh);
    }
}