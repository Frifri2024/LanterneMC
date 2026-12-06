package fr.lanternemc.ui.components;

import fr.lanternemc.instance.Instance;
import fr.lanternemc.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.function.Consumer;

/** Tuile cliquable d'une instance : clic = sélection, double-clic = jouer, clic droit = menu. */
public class InstanceTile extends JComponent {

    private final Instance instance;
    private boolean selected;
    private boolean hover;

    public InstanceTile(Instance instance, Consumer<Instance> onSelect, Consumer<Instance> onPlay, JPopupMenu menu) {
        this.instance = instance;
        setPreferredSize(new Dimension(200, 78));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                onSelect.accept(instance);
                showMenuIfPopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                showMenuIfPopup(e);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) onPlay.accept(instance);
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                repaint();
            }

            private void showMenuIfPopup(MouseEvent e) {
                if (e.isPopupTrigger()) menu.show(InstanceTile.this, e.getX(), e.getY());
            }
        });
    }

    public Instance instance() {
        return instance;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();

        g2.setColor(hover || selected ? Theme.TILE_HOVER : Theme.TILE);
        g2.fillRoundRect(0, 0, w, h, 20, 20);
        if (selected) {
            g2.setColor(Theme.GREEN);
            g2.setStroke(new BasicStroke(2.5f));
            g2.drawRoundRect(1, 1, w - 3, h - 3, 20, 20);
        }

        // Icône : carré coloré (couleur tirée du nom) + première lettre
        int size = h - 28;
        int ix = 14, iy = (h - size) / 2;
        float hue = (instance.name.hashCode() & 0xFFFF) / 65535f;
        g2.setColor(Color.getHSBColor(hue, 0.45f, 0.55f));
        g2.fillRoundRect(ix, iy, size, size, 14, 14);
        g2.setColor(Color.WHITE);
        g2.setFont(getFont().deriveFont(Font.BOLD, size * 0.5f));
        String letter = instance.name.substring(0, 1).toUpperCase();
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(letter, ix + (size - fm.stringWidth(letter)) / 2,
                iy + (size + fm.getAscent() - fm.getDescent()) / 2);

        // Textes
        int tx = ix + size + 14;
        g2.setFont(getFont().deriveFont(Font.BOLD, 15f));
        g2.drawString(shorten(g2, instance.name, w - tx - 10), tx, iy + 17);
        g2.setColor(Theme.TEXT_DIM);
        g2.setFont(getFont().deriveFont(13f));
        g2.drawString("Minecraft " + instance.versionId, tx, iy + 36);
        g2.setFont(getFont().deriveFont(11f));
        String played = instance.lastPlayed == 0 ? "Jamais lancée"
                : "Jouée le " + new SimpleDateFormat("dd/MM/yyyy").format(new Date(instance.lastPlayed));
        g2.drawString(played, tx, iy + size - 2);
        g2.dispose();
    }

    private static String shorten(Graphics2D g2, String text, int maxWidth) {
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(text) <= maxWidth) return text;
        while (text.length() > 1 && fm.stringWidth(text + "…") > maxWidth) text = text.substring(0, text.length() - 1);
        return text + "…";
    }
}