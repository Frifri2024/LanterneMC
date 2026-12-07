package fr.lanternemc.ui.components;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.ui.Theme;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.*;

/** Petites fabriques de composants pour garder les écrans lisibles. */
public final class Components {

    private Components() {}

    public static JLabel label(String text, float size, int style, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(l.getFont().deriveFont(style, size));
        l.setForeground(color);
        return l;
    }

    /** Petit titre de section en majuscules ("INSTANCES", "MÉMOIRE"…). */
    public static JLabel sectionTitle(String text) {
        JLabel l = label(text, 11, Font.BOLD, Theme.TEXT_MUTED);
        l.putClientProperty(FlatClientProperties.STYLE, "font: bold -2");
        return l;
    }

    public static JPanel transparent(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    public static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.putClientProperty(FlatClientProperties.STYLE, Theme.PRIMARY_BUTTON);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    public static JButton ghostButton(String text) {
        JButton b = new JButton(text);
        b.setFocusable(false);
        b.putClientProperty(FlatClientProperties.STYLE, Theme.GHOST_BUTTON + "; margin: 7,12,7,12");
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /** Bouton discret avec une icône et un texte, aligné à gauche. */
    public static JButton ghostButton(String text, Icon icon) {
        JButton b = ghostButton(text);
        b.setIcon(icon);
        b.setIconTextGap(10);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        return b;
    }

    /** Bouton carré avec seulement une icône (+ infobulle). */
    public static JButton iconButton(Icon icon, String tooltip, int size) {
        JButton b = new JButton(icon);
        b.setFocusable(false);
        b.setToolTipText(tooltip);
        b.setPreferredSize(new Dimension(size, size));
        b.putClientProperty(FlatClientProperties.STYLE, Theme.GHOST_BUTTON + "; margin: 0,0,0,0");
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    /** Appelle action à chaque modification du texte. */
    public static void onTextChange(JTextComponent field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { action.run(); }
            @Override public void removeUpdate(DocumentEvent e) { action.run(); }
            @Override public void changedUpdate(DocumentEvent e) { action.run(); }
        });
    }
}