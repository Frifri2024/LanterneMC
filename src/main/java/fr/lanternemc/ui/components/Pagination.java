package fr.lanternemc.ui.components;

import com.formdev.flatlaf.FlatClientProperties;
import fr.lanternemc.ui.Theme;

import javax.swing.*;
import java.awt.*;
import java.util.function.IntConsumer;

/**
 * Barre de pagination réutilisable :  ‹  1  …  4  5  [6]  7  8  …  42  ›
 * Les pages sont numérotées à partir de 0 dans le code, à partir de 1 à l'écran.
 */
public class Pagination extends JPanel {

    /** Nombre de pages affichées de chaque côté de la page courante. */
    private static final int AROUND = 2;
    private static final String PAGE_STYLE = "margin: 3,9,3,9; arc: 10";

    private final IntConsumer onPageChange;
    private int page;
    private int pageCount = 1;

    /** @param onPageChange appelé avec le numéro de la page demandée */
    public Pagination(IntConsumer onPageChange) {
        super(new FlowLayout(FlowLayout.CENTER, 4, 0));
        setOpaque(false);
        this.onPageChange = onPageChange;
    }

    public int page() {
        return page;
    }

    /** Met à jour la barre après le chargement d'une page. */
    public void update(int page, int totalItems, int pageSize) {
        this.page = page;
        this.pageCount = Math.max(1, (totalItems + pageSize - 1) / pageSize);
        rebuild();
    }

    /** Grise la barre pendant un chargement. */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (Component c : getComponents()) {
            if (c instanceof JButton b) b.setEnabled(enabled && Boolean.TRUE.equals(b.getClientProperty("active")));
        }
    }

    private void rebuild() {
        removeAll();
        if (pageCount > 1) {
            add(button("‹", page - 1, page > 0, false));

            int from = Math.max(0, page - AROUND);
            int to = Math.min(pageCount - 1, page + AROUND);
            if (from > 0) {
                add(button("1", 0, true, false));
                if (from > 1) add(dots());
            }
            for (int i = from; i <= to; i++) add(button(String.valueOf(i + 1), i, true, i == page));
            if (to < pageCount - 1) {
                if (to < pageCount - 2) add(dots());
                add(button(String.valueOf(pageCount), pageCount - 1, true, false));
            }

            add(button("›", page + 1, page < pageCount - 1, false));
        }
        revalidate();
        repaint();
    }

    private JButton button(String text, int target, boolean active, boolean current) {
        JButton b = new JButton(text);
        b.setFocusable(false);
        b.putClientProperty("active", active && !current);
        b.setEnabled(active && !current);
        b.putClientProperty(FlatClientProperties.STYLE, current
                ? Theme.PRIMARY_BUTTON + "; " + PAGE_STYLE + "; disabledText: #FFFFFF; disabledBackground: #3C8527"
                : PAGE_STYLE);
        b.addActionListener(e -> onPageChange.accept(target));
        return b;
    }

    /** "…" cliquable : se transforme en petit champ pour taper un numéro de page. */
    private JButton dots() {
        JButton b = new JButton("…");
        b.setFocusable(false);
        b.putClientProperty("active", true);
        b.setToolTipText("Aller à une page");
        b.putClientProperty(FlatClientProperties.STYLE, PAGE_STYLE + "; borderWidth: 0; background: null");
        b.addActionListener(e -> showPageField(b));
        return b;
    }

    /** Remplace le "…" par un champ texte : Entrée = aller à la page, Échap ou clic ailleurs = annuler. */
    private void showPageField(JButton dots) {
        JTextField field = new JTextField(3);
        field.setHorizontalAlignment(JTextField.CENTER);
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "");
        field.putClientProperty(FlatClientProperties.STYLE, "margin: 2,4,2,4");

        field.addActionListener(e -> {
            try {
                int target = Integer.parseInt(field.getText().trim()) - 1;
                if (target >= 0 && target < pageCount && target != page) {
                    onPageChange.accept(target);
                    return;
                }
            } catch (NumberFormatException ignored) {
                // pas un nombre
            }
            field.selectAll();   // numéro invalide : on laisse corriger
        });
        field.addKeyListener(new java.awt.event.KeyAdapter() {
            @Override
            public void keyPressed(java.awt.event.KeyEvent e) {
                if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) rebuild();
            }
        });
        field.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                SwingUtilities.invokeLater(Pagination.this::rebuild);
            }
        });

        int index = getComponentZOrder(dots);
        remove(dots);
        add(field, index);
        revalidate();
        repaint();
        field.requestFocusInWindow();
    }
}