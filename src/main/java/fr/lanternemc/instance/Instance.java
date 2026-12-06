package fr.lanternemc.instance;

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

    /** Identifiant stable de l'instance = nom de son dossier. */
    public String folderName() {
        return dir.getFileName().toString();
    }

    @Override
    public String toString() {
        return name;
    }
}