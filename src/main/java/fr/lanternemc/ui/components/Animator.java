package fr.lanternemc.ui.components;

import javax.swing.*;
import java.awt.*;
import java.util.function.DoubleConsumer;

/** Petite animation : appelle step avec une valeur qui va de 0 à 1 (adoucie) pendant durationMs. */
public final class Animator {

    private Animator() {}

    public static javax.swing.Timer animate(int durationMs, DoubleConsumer step) {
        long start = System.nanoTime();
        javax.swing.Timer timer = new javax.swing.Timer(8, null);
        timer.addActionListener(e -> {
            double t = Math.min(1, (System.nanoTime() - start) / (durationMs * 1_000_000.0));
            step.accept(1 - Math.pow(1 - t, 3));   // ralentit à la fin (ease-out)
            Toolkit.getDefaultToolkit().sync();     // affichage immédiat (plus fluide)
            if (t >= 1) timer.stop();
        });
        step.accept(0);
        timer.start();
        return timer;
    }
}