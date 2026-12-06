package fr.lanternemc.auth;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Comptes hors-ligne. */
public final class OfflineAuth {

    private OfflineAuth() {}

    public static boolean isValidUsername(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{3,16}");
    }

    /** Même UUID que celui calculé par un serveur en online-mode=false. */
    public static Account login(String username) {
        if (!isValidUsername(username)) {
            throw new IllegalArgumentException("Pseudo invalide (3 à 16 caractères : lettres, chiffres, _)");
        }
        String uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8))
                .toString().replace("-", "");
        String token = UUID.randomUUID().toString().replace("-", "");   // jamais vérifié hors-ligne
        return new Account(username, uuid, token, "legacy");
    }
}