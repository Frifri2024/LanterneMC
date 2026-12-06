package fr.lanternemc.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.lanternemc.util.OS;

import java.util.Map;

/**
 * Règles "rules" des libraries et des arguments (https://minecraft.wiki/w/Client.json).
 * Pas de règles = autorisé. Sinon on part de "refusé" et la dernière règle qui correspond l'emporte.
 */
public final class Rules {

    private Rules() {}

    public static boolean isAllowed(JsonArray rules) {
        return isAllowed(rules, Map.of());
    }

    public static boolean isAllowed(JsonArray rules, Map<String, Boolean> features) {
        if (rules == null) return true;
        boolean allowed = false;
        for (JsonElement element : rules) {
            JsonObject rule = element.getAsJsonObject();
            if (matches(rule, features)) {
                allowed = rule.get("action").getAsString().equals("allow");
            }
        }
        return allowed;
    }

    private static boolean matches(JsonObject rule, Map<String, Boolean> features) {
        if (rule.has("os")) {
            JsonObject os = rule.getAsJsonObject("os");
            if (os.has("name") && !os.get("name").getAsString().equals(OS.current().id)) return false;
            if (os.has("arch") && os.get("arch").getAsString().equals("x86") && OS.is64Bit()) return false;
        }
        if (rule.has("features")) {
            for (Map.Entry<String, JsonElement> f : rule.getAsJsonObject("features").entrySet()) {
                if (features.getOrDefault(f.getKey(), false) != f.getValue().getAsBoolean()) return false;
            }
        }
        return true;
    }
}