package fr.lanternemc.ui;

import com.formdev.flatlaf.util.SystemFileChooser;
import fr.lanternemc.util.OS;

import java.awt.*;
import java.io.File;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Fenêtres "Ouvrir" / "Enregistrer" du système : sur Windows, l'explorateur moderne
 * (le même que dans les autres applications), au lieu de celles de Java.
 * Fourni par FlatLaf (SystemFileChooser).
 */
public final class NativeFiles {

    private NativeFiles() {}

    /**
     * Choisir un fichier à ouvrir.
     * @param description texte du filtre ("Images", "Skin Minecraft"…)
     * @param extensions  extensions acceptées, sans le point ("png", "jpg"…)
     * @return le fichier choisi, ou null si annulé
     */
    public static Path open(Component parent, String title, String description, String... extensions) {
        SystemFileChooser chooser = new SystemFileChooser();
        chooser.setDialogTitle(title);
        if (extensions.length > 0) {
            chooser.setFileFilter(new SystemFileChooser.FileNameExtensionFilter(description, extensions));
        }
        if (chooser.showOpenDialog(parent) != SystemFileChooser.APPROVE_OPTION) return null;
        File file = chooser.getSelectedFile();
        return file != null && file.isFile() ? file.toPath() : null;
    }

    /**
     * Choisir où enregistrer un fichier.
     * @param folder   dossier proposé
     * @param fileName nom proposé (avec son extension)
     * @return le fichier choisi (l'extension est ajoutée si elle manque), ou null si annulé
     */
    public static Path save(Component parent, String title, File folder, String fileName,
                            String description, String extension) {
        SystemFileChooser chooser = new SystemFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new SystemFileChooser.FileNameExtensionFilter(description, extension));
        if (folder != null) chooser.setCurrentDirectory(folder);
        chooser.setSelectedFile(new File(folder, fileName));
        if (chooser.showSaveDialog(parent) != SystemFileChooser.APPROVE_OPTION) return null;
        File file = chooser.getSelectedFile();
        if (file == null) return null;
        if (!file.getName().toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            file = new File(file.getParentFile(), file.getName() + "." + extension);
        }
        return file.toPath();
    }

    /** Windows demande déjà lui-même s'il faut remplacer un fichier existant. */
    public static boolean asksBeforeOverwrite() {
        return OS.current() == OS.WINDOWS;
    }
}