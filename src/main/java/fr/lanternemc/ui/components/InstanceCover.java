package fr.lanternemc.ui.components;

import fr.lanternemc.instance.Instance;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Apparence d'une instance :
 * - la bannière (grand fond de l'instance sélectionnée),
 * - l'icône (petite image carrée, comme une photo de profil).
 * Sans image choisie, on dessine une jaquette générée (dégradé + blocs), toujours la même pour une même graine.
 */
public final class InstanceCover {

    /** Les deux images qu'un joueur peut choisir. */
    public enum Kind {
        BANNER(1600), ICON(256);

        /** Taille maximale enregistrée (largeur ou hauteur). */
        final int maxSize;

        Kind(int maxSize) {
            this.maxSize = maxSize;
        }

        Path file(Instance instance) {
            return this == BANNER ? instance.bannerFile() : instance.iconFile();
        }
    }

    /** Images chargées, avec leurs versions déjà redimensionnées (clé = "largeurxhauteur"). */
    private static final Map<Path, Cached> CACHE = new HashMap<>();

    private record Cached(long modified, BufferedImage image, Map<String, BufferedImage> scaled) {}

    private InstanceCover() {}

    public static Color baseColor(String name) {
        float hue = (name.hashCode() & 0xFFFF) / 65535f;
        return Color.getHSBColor(hue, 0.55f, 0.55f);
    }

    // =================================================================== Dessin

    /** Bannière de l'instance : l'image choisie, sinon la jaquette générée. */
    public static void paintBanner(Graphics2D g, Instance instance, int x, int y, int w, int h, int arc, int blockSize) {
        if (!paintImage(g, Kind.BANNER, instance, x, y, w, h, arc)) {
            paint(g, instance.coverSeed(), x, y, w, h, arc, blockSize);
        }
    }

    /** Icône carrée de l'instance : l'image choisie, sinon la jaquette générée + l'initiale du nom. */
    public static void paintIcon(Graphics2D g, Instance instance, int x, int y, int size, int arc, int blockSize, Font font) {
        if (paintImage(g, Kind.ICON, instance, x, y, size, size, arc)) return;
        paint(g, instance.coverSeed(), x, y, size, size, arc, blockSize);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setColor(Color.WHITE);
        g2.setFont(font);
        String letter = instance.name.isEmpty() ? "?" : instance.name.substring(0, 1).toUpperCase();
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(letter, x + (size - fm.stringWidth(letter)) / 2, y + (size + fm.getAscent() - fm.getDescent()) / 2);
        g2.dispose();
    }

    /** Jaquette générée dans le rectangle donné, avec des coins arrondis. */
    public static void paint(Graphics2D g, String seed, int x, int y, int w, int h, int arc, int blockSize) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Shape clip = new RoundRectangle2D.Float(x, y, w, h, arc, arc);
        g2.clip(clip);

        float hue = (seed.hashCode() & 0xFFFF) / 65535f;
        Color top = Color.getHSBColor(hue, 0.55f, 0.62f);
        Color bottom = Color.getHSBColor((hue + 0.08f) % 1f, 0.65f, 0.28f);
        g2.setPaint(new GradientPaint(x, y, top, x + w, y + h, bottom));
        g2.fillRect(x, y, w, h);

        // Blocs pseudo-aléatoires (toujours les mêmes pour une même graine)
        Random random = new Random(seed.hashCode());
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

    /** Dessine l'image choisie (recadrée pour remplir le rectangle). false si l'instance n'en a pas. */
    private static boolean paintImage(Graphics2D g, Kind kind, Instance instance, int x, int y, int w, int h, int arc) {
        // Écrans avec mise à l'échelle Windows (125 %, 150 %…) : image en pleine résolution, donc nette
        double sx = g.getTransform().getScaleX(), sy = g.getTransform().getScaleY();
        BufferedImage image = scaled(kind.file(instance), (int) Math.ceil(w * sx), (int) Math.ceil(h * sy));
        if (image == null) return false;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.clip(new RoundRectangle2D.Float(x, y, w, h, arc, arc));
        g2.drawImage(image, x, y, w, h, null);
        g2.dispose();
        return true;
    }

    // =================================================================== Images du joueur

    public static boolean hasImage(Instance instance, Kind kind) {
        return Files.isRegularFile(kind.file(instance));
    }

    /**
     * Copie l'image choisie dans le dossier de l'instance (en PNG).
     * L'icône est recadrée en carré (centre de l'image), la bannière est seulement réduite si elle est très grande.
     */
    public static void setImage(Instance instance, Kind kind, Path source) throws IOException {
        BufferedImage image = ImageIO.read(source.toFile());
        if (image == null) throw new IOException("Ce fichier n'est pas une image reconnue (png, jpg, gif, bmp)");

        BufferedImage out;
        if (kind == Kind.ICON) {
            int side = Math.min(kind.maxSize, Math.min(image.getWidth(), image.getHeight()));
            out = cover(image, side, side);
        } else {
            double ratio = Math.min(1, (double) kind.maxSize / Math.max(image.getWidth(), image.getHeight()));
            out = cover(image, Math.max(1, (int) Math.round(image.getWidth() * ratio)),
                    Math.max(1, (int) Math.round(image.getHeight() * ratio)));
        }
        Path file = kind.file(instance);
        ImageIO.write(out, "png", file.toFile());
        synchronized (CACHE) {
            CACHE.remove(file);
        }
    }

    public static void removeImage(Instance instance, Kind kind) throws IOException {
        Path file = kind.file(instance);
        Files.deleteIfExists(file);
        synchronized (CACHE) {
            CACHE.remove(file);
        }
    }

    /** L'image recadrée pour remplir exactement w×h (comme un fond d'écran), null si pas d'image. */
    private static BufferedImage scaled(Path file, int w, int h) {
        if (w <= 0 || h <= 0) return null;
        synchronized (CACHE) {
            Cached cached = CACHE.get(file);
            try {
                if (!Files.isRegularFile(file)) {
                    CACHE.remove(file);
                    return null;
                }
                long modified = Files.getLastModifiedTime(file).toMillis();
                if (cached == null || cached.modified() != modified) {
                    BufferedImage image = ImageIO.read(file.toFile());
                    if (image == null) return null;
                    cached = new Cached(modified, image, new HashMap<>());
                    CACHE.put(file, cached);
                }
            } catch (IOException e) {
                return null;
            }
            Map<String, BufferedImage> sizes = cached.scaled();
            if (sizes.size() > 12) sizes.clear();   // la bannière change de taille avec la fenêtre
            BufferedImage source = cached.image();
            return sizes.computeIfAbsent(w + "x" + h, k -> cover(source, w, h));
        }
    }

    /** Redimensionne en gardant les proportions puis coupe ce qui dépasse (centré). */
    private static BufferedImage cover(BufferedImage src, int w, int h) {
        double scale = Math.max((double) w / src.getWidth(), (double) h / src.getHeight());
        int sw = (int) Math.ceil(src.getWidth() * scale), sh = (int) Math.ceil(src.getHeight() * scale);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(src, (w - sw) / 2, (h - sh) / 2, sw, sh, null);
        g.dispose();
        return out;
    }
}