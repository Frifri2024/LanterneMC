package fr.lanternemc.mods;

/**
 * Un mod présent dans le dossier mods de l'instance (installé depuis Modrinth ou ajouté à la main).
 *
 * @param fileName  nom du fichier sans ".disabled" (ex : "sodium-0.6.0.jar")
 * @param title     nom affiché (titre Modrinth, sinon nom du fichier)
 * @param version   version Modrinth ("" si mod ajouté à la main)
 * @param projectId identifiant Modrinth (null si mod ajouté à la main)
 * @param enabled   false = fichier renommé en ".disabled", le jeu l'ignore
 */
public record ModFile(String fileName, String title, String version, String projectId, boolean enabled) {}