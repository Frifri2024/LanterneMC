package fr.lanternemc.loader;

/** Le "moteur" d'une instance : Minecraft seul, ou avec un chargeur de mods. */
public enum ModLoader {
    VANILLA("Vanilla"),
    FABRIC("Fabric");

    public final String label;

    ModLoader(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}