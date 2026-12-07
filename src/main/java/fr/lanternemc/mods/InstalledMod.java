package fr.lanternemc.mods;

/** Un mod installé dans une instance (enregistré dans instances/<nom>/mods.json). */
public record InstalledMod(String projectId, String title, String versionId, String versionNumber, String fileName) {}