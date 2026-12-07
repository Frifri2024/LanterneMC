package fr.lanternemc.util;

/** Coordonnées Maven "groupe:artefact:version[:classifier]" utilisées par les chargeurs de mods. */
public final class Maven {

    private Maven() {}

    /** "net.fabricmc:fabric-loader:0.16.9" → "net/fabricmc/fabric-loader/0.16.9/fabric-loader-0.16.9.jar" */
    public static String path(String coordinates) {
        String[] p = coordinates.split(":");
        String group = p[0].replace('.', '/');
        String artifact = p[1];
        String version = p[2];
        String classifier = p.length > 3 ? "-" + p[3] : "";
        return group + "/" + artifact + "/" + version + "/" + artifact + "-" + version + classifier + ".jar";
    }

    /** "groupe:artefact[:classifier]" sans la version : sert à repérer deux versions d'une même bibliothèque. */
    public static String key(String coordinates) {
        String[] p = coordinates.split(":");
        return p.length > 3 ? p[0] + ":" + p[1] + ":" + p[3] : p[0] + ":" + p[1];
    }
}