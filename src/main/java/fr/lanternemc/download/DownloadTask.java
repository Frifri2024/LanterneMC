package fr.lanternemc.download;

import java.nio.file.Path;

/**
 * Un fichier à télécharger.
 *
 * @param sha1 empreinte attendue (null si inconnue)
 * @param size taille attendue en octets (-1 si inconnue)
 */
public record DownloadTask(String url, Path target, String sha1, long size) {}