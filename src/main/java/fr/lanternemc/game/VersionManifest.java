package fr.lanternemc.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.lanternemc.util.Http;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Liste officielle des versions : https://minecraft.wiki/w/Version_manifest.json */
public final class VersionManifest {

    public static final String URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";

    private VersionManifest() {}

    /** Toutes les versions, de la plus récente à la plus ancienne. */
    public static List<Version> fetch() throws IOException {
        JsonObject root = Http.getJson(URL);
        List<Version> versions = new ArrayList<>();
        for (JsonElement e : root.getAsJsonArray("versions")) {
            JsonObject v = e.getAsJsonObject();
            versions.add(new Version(
                    v.get("id").getAsString(),
                    v.get("type").getAsString(),
                    v.get("url").getAsString(),
                    v.get("sha1").getAsString()));
        }
        return versions;
    }
}