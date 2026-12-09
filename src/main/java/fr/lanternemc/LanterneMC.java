package fr.lanternemc;

import fr.lanternemc.ui.LauncherFrame;
import fr.lanternemc.ui.Theme;

import javax.swing.SwingUtilities;

/** Point d'entrée de LanterneMC. */
public final class LanterneMC {

    public static final String NAME = "LanterneMC";
    public static final String VERSION = "1.0.0";
    public static final String AUTHOR = "Frifri";

    private LanterneMC() {}

    public static void main(String[] args) {
        Theme.setup();
        SwingUtilities.invokeLater(() -> new LauncherFrame().setVisible(true));
    }
}