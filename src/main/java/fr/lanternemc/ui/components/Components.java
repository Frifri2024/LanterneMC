package fr.lanternemc.ui.components;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.ui.Theme;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.*;

/** Petites fabriques de composants pour garder LauncherFrame lisible. */
public final class Components {

    private Components() {}

    public static JLabel label(String text, float size, int style, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(l.getFont().deriveFont(style, size));
        l.setForeground(color);
        return l;
    }

    /** Petit titre de section en majuscules ("VERSION", "MÉMOIRE"…). */
    public static JLabel sectionTitle(String text) {
        return label(text, 12, Font.BOLD, Theme.TEXT_DIM);
    }

    public static JPanel transparent(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    public static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.putClientProperty(FlatClientProperties.STYLE, Theme.PRIMARY_BUTTON);
        return b;
    }

    public static JButton ghostButton(String text) {
        JButton b = new JButton(text);
        b.setFocusable(false);
        b.putClientProperty(FlatClientProperties.STYLE, Theme.GHOST_BUTTON);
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