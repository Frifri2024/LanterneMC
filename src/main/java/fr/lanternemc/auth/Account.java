package fr.lanternemc.auth;

/**
 * Un compte prêt à lancer le jeu.
 *
 * @param uuid     UUID sans tirets
 * @param userType "legacy" (hors-ligne) ou "msa" (Microsoft, plus tard)
 */
public record Account(String username, String uuid, String accessToken, String userType) {}