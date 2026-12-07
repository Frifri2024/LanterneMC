package fr.lanternemc.loader;

/** Le "moteur" d'une instance : Minecraft seul, ou avec un chargeur de mods. */
public enum ModLoader {
    VANILLA("Vanilla", null),
    FABRIC("Fabric", "fabric"),
    FORGE("Forge", "forge"),
    NEOFORGE("NeoForge", "neoforge");

    public final String label;
    /** Nom du loader sur Modrinth (null = pas de mods). */
    public final String modrinthId;

    ModLoader(String label, String modrinthId) {
        this.label = label;
        this.modrinthId = modrinthId;
    }

    @Override
    public String toString() {
        return label;
    }
}