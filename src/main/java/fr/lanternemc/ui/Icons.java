package fr.lanternemc.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/**
 * Petites icônes vectorielles dessinées en Java2D (aucun fichier, nettes à toutes les tailles).
 * Dessinées sur une grille de 24×24 puis mises à l'échelle.
 */
public enum Icons {
    PLAY, PLUS, FOLDER, TERMINAL, MODS, MORE, USER, UPLOAD, TRASH, EDIT, CLOCK, MEMORY, IMAGE;

    public Icon of(int size, Color color) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                g2.translate(x, y);
                g2.scale(size / 24.0, size / 24.0);
                g2.setColor(color);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                draw(g2);
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    private void draw(Graphics2D g) {
        switch (this) {
            case PLAY -> {
                Path2D p = new Path2D.Double();
                p.moveTo(7, 4.5); p.lineTo(19.5, 12); p.lineTo(7, 19.5); p.closePath();
                g.fill(p);
                g.draw(p);
            }
            case PLUS -> {
                g.draw(new Line2D.Double(12, 5, 12, 19));
                g.draw(new Line2D.Double(5, 12, 19, 12));
            }
            case FOLDER -> {
                Path2D p = new Path2D.Double();
                p.moveTo(3, 7); p.lineTo(3, 18); p.quadTo(3, 20, 5, 20); p.lineTo(19, 20);
                p.quadTo(21, 20, 21, 18); p.lineTo(21, 9); p.quadTo(21, 7, 19, 7); p.lineTo(12, 7);
                p.lineTo(10, 4.5); p.lineTo(5, 4.5); p.quadTo(3, 4.5, 3, 7);
                g.draw(p);
            }
            case TERMINAL -> {
                g.draw(new RoundRectangle2D.Double(2.5, 4, 19, 16, 4, 4));
                Path2D p = new Path2D.Double();
                p.moveTo(7, 9.5); p.lineTo(10, 12); p.lineTo(7, 14.5);
                g.draw(p);
                g.draw(new Line2D.Double(12.5, 15, 17, 15));
            }
            case MODS -> {   // quatre blocs
                g.draw(new RoundRectangle2D.Double(3.5, 3.5, 7, 7, 2.5, 2.5));
                g.draw(new RoundRectangle2D.Double(13.5, 3.5, 7, 7, 2.5, 2.5));
                g.draw(new RoundRectangle2D.Double(3.5, 13.5, 7, 7, 2.5, 2.5));
                g.draw(new RoundRectangle2D.Double(13.5, 13.5, 7, 7, 2.5, 2.5));
            }
            case MORE -> {
                for (int cx : new int[]{5, 12, 19}) g.fill(new Ellipse2D.Double(cx - 1.8, 10.2, 3.6, 3.6));
            }
            case USER -> {
                g.draw(new Ellipse2D.Double(8, 3.5, 8, 8));
                Path2D p = new Path2D.Double();
                p.moveTo(4, 20.5); p.curveTo(4, 15, 8, 13.5, 12, 13.5); p.curveTo(16, 13.5, 20, 15, 20, 20.5);
                g.draw(p);
            }
            case UPLOAD -> {
                g.draw(new Line2D.Double(12, 15, 12, 4));
                Path2D p = new Path2D.Double();
                p.moveTo(7.5, 8.5); p.lineTo(12, 4); p.lineTo(16.5, 8.5);
                g.draw(p);
                Path2D b = new Path2D.Double();
                b.moveTo(4, 15); b.lineTo(4, 18); b.quadTo(4, 20, 6, 20); b.lineTo(18, 20); b.quadTo(20, 20, 20, 18);
                b.lineTo(20, 15);
                g.draw(b);
            }
            case TRASH -> {
                g.draw(new Line2D.Double(4, 6.5, 20, 6.5));
                Path2D p = new Path2D.Double();
                p.moveTo(6, 6.5); p.lineTo(7, 19); p.quadTo(7.2, 20.5, 8.7, 20.5); p.lineTo(15.3, 20.5);
                p.quadTo(16.8, 20.5, 17, 19); p.lineTo(18, 6.5);
                g.draw(p);
                Path2D h = new Path2D.Double();
                h.moveTo(9, 6.5); h.lineTo(9, 4.5); h.quadTo(9, 3.5, 10, 3.5); h.lineTo(14, 3.5);
                h.quadTo(15, 3.5, 15, 4.5); h.lineTo(15, 6.5);
                g.draw(h);
            }
            case EDIT -> {
                Path2D p = new Path2D.Double();
                p.moveTo(16, 4); p.lineTo(20, 8); p.lineTo(9, 19); p.lineTo(4.5, 19.5); p.lineTo(5, 15); p.closePath();
                g.draw(p);
            }
            case CLOCK -> {
                g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                Path2D p = new Path2D.Double();
                p.moveTo(12, 7.5); p.lineTo(12, 12); p.lineTo(15, 14);
                g.draw(p);
            }
            case MEMORY -> {
                g.draw(new RoundRectangle2D.Double(3, 7, 18, 10, 3, 3));
                for (double px : new double[]{7, 11, 15}) g.draw(new Line2D.Double(px, 10.5, px, 13.5));
                for (double px : new double[]{6.5, 12, 17.5}) {
                    g.draw(new Line2D.Double(px, 4, px, 7));
                    g.draw(new Line2D.Double(px, 17, px, 20));
                }
            }
            case IMAGE -> {
                g.draw(new RoundRectangle2D.Double(3, 4, 18, 16, 4, 4));
                g.draw(new Ellipse2D.Double(7, 7.5, 3.5, 3.5));
                Path2D p = new Path2D.Double();
                p.moveTo(3.5, 17.5); p.lineTo(9, 12.5); p.lineTo(13, 16); p.lineTo(16, 13); p.lineTo(20.5, 17.5);
                g.draw(p);
            }
        }
    }
}