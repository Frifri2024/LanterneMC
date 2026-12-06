package fr.lanternemc.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.file.Files;

/** Réglages du launcher, enregistrés dans settings.json. */
public class Settings {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public String pseudo = "";
    public int defaultRamMb = 4096;
    public boolean showSnapshots = false;
    public boolean showOldVersions = false;
    public String lastInstance = "";

    public static Settings load() {
        try {
            if (Files.exists(LauncherPaths.SETTINGS_FILE)) {
                Settings s = GSON.fromJson(Files.readString(LauncherPaths.SETTINGS_FILE), Settings.class);
                if (s != null) return s;
            }
        } catch (Exception e) {
            System.out.println("settings.json illisible, valeurs par défaut utilisées");
        }
        return new Settings();
    }

    public void save() {
        try {
            Files.createDirectories(LauncherPaths.ROOT);
            Files.writeString(LauncherPaths.SETTINGS_FILE, GSON.toJson(this));
        } catch (Exception e) {
            System.out.println("Impossible d'enregistrer les réglages : " + e.getMessage());
        }
    }
}