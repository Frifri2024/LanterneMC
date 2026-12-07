package fr.lanternemc.ui.components;

import fr.lanternemc.instance.Instance;
import fr.lanternemc.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/** Ligne d'instance dans la barre latérale : clic = sélection, double-clic = jouer, clic droit = menu. */
public class InstanceRow extends JComponent {

    private static final int HEIGHT = 58;

    private final Instance instance;
    private boolean selected;
    private boolean hover;

    public InstanceRow(Instance instance, Consumer<Instance> onSelect, Consumer<Instance> onPlay, JPopupMenu menu) {
        this.instance = instance;
        setPreferredSize(new Dimension(200, HEIGHT));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, HEIGHT));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(instance.name + " — " + instance.displayVersion());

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
                if (e.isPopupTrigger()) menu.show(InstanceRow.this, e.getX(), e.getY());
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

        if (selected || hover) {
            g2.setColor(selected ? Theme.TILE_SELECTED : Theme.TILE_HOVER);
            g2.fillRoundRect(0, 2, w, h - 4, 14, 14);
        }
        if (selected) {
            g2.setColor(Theme.GREEN_LIGHT);
            g2.fillRoundRect(0, h / 2 - 11, 4, 22, 4, 4);
        }

        // Miniature : jaquette + initiale
        int size = 38, ix = 12, iy = (h - size) / 2;
        InstanceCover.paint(g2, instance.name, ix, iy, size, size, 12, 6);
        g2.setColor(Color.WHITE);
        g2.setFont(getFont().deriveFont(Font.BOLD, 17f));
        String letter = instance.name.substring(0, 1).toUpperCase();
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(letter, ix + (size - fm.stringWidth(letter)) / 2, iy + (size + fm.getAscent() - fm.getDescent()) / 2);

        // Textes
        int tx = ix + size + 12;
        g2.setColor(Theme.TEXT);
        g2.setFont(getFont().deriveFont(Font.BOLD, 14f));
        g2.drawString(shorten(g2, instance.name, w - tx - 10), tx, h / 2 - 3);
        g2.setColor(Theme.TEXT_DIM);
        g2.setFont(getFont().deriveFont(12f));
        g2.drawString(shorten(g2, instance.displayVersion(), w - tx - 10), tx, h / 2 + 14);
        g2.dispose();
    }

    private static String shorten(Graphics2D g2, String text, int maxWidth) {
        FontMetrics fm = g2.getFontMetrics();
        if (fm.stringWidth(text) <= maxWidth) return text;
        while (text.length() > 1 && fm.stringWidth(text + "…") > maxWidth) text = text.substring(0, text.length() - 1);
        return text + "…";
    }
}