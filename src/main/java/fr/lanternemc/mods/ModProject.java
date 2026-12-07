package fr.lanternemc.mods;

/** Un mod trouvé sur Modrinth. */
public record ModProject(String id, String title, String author, String description, long downloads, String iconUrl) {}