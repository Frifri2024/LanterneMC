package fr.lanternemc.instance;

import fr.lanternemc.loader.ModLoader;

import java.nio.file.Path;

/**
 * Une instance : un nom, une version et son propre dossier de jeu.
 *
 *   instances/<dossier>/instance.json
 *   instances/<dossier>/minecraft/     mondes, options, packs, captures…
 */
public class Instance {

    public String name;
    public String versionId;
    public ModLoader loader = ModLoader.VANILLA;
    public String loaderVersion;   // null = dernière version stable au prochain lancement
    public int ramMb = 4096;
    public long createdAt;
    public long lastPlayed;   // 0 = jamais lancée

    /** Dossier de l'instance (pas enregistré dans le JSON). */
    transient Path dir;

    public Path dir() {
        return dir;
    }

    public Path gameDir() {
        return dir.resolve("minecraft");
    }

    /** "Minecraft 1.21.4" ou "Fabric 1.21.4". */
    public String displayVersion() {
        return (loader == null || loader == ModLoader.VANILLA ? "Minecraft" : loader.label) + " " + versionId;
    }

    /** Identifiant stable de l'instance = nom de son dossier. */
    public String folderName() {
        return dir.getFileName().toString();
    }

    @Override
    public String toString() {
        return name;
    }
}