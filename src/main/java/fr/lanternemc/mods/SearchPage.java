package fr.lanternemc.mods;

import java.util.List;

/** Une page de résultats Modrinth + le nombre total de résultats (pour la pagination). */
public record SearchPage(List<ModProject> hits, int total) {}