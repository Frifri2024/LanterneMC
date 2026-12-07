package fr.lanternemc.mods;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.lanternemc.util.Http;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** API publique de Modrinth (sans clé) : https://docs.modrinth.com/api/ */
public final class ModrinthApi {

    private static final String API = "https://api.modrinth.com/v2/";

    private ModrinthApi() {}

    /** Recherche des mods compatibles avec ce loader et cette version (populaires si query est vide). */
    public static List<ModProject> search(String query, String loader, String gameVersion) throws IOException {
        String facets = "[[\"project_type:mod\"],[\"categories:" + loader + "\"],[\"versions:" + gameVersion + "\"]]";
        String url = API + "search?limit=40"
                + "&index=" + (query.isBlank() ? "downloads" : "relevance")
                + "&query=" + encode(query)
                + "&facets=" + encode(facets);

        List<ModProject> result = new ArrayList<>();
        for (JsonElement e : Http.getJson(url).getAsJsonArray("hits")) {
            JsonObject hit = e.getAsJsonObject();
            result.add(new ModProject(
                    hit.get("project_id").getAsString(),
                    hit.get("title").getAsString(),
                    text(hit, "author"),
                    text(hit, "description"),
                    hit.has("downloads") ? hit.get("downloads").getAsLong() : 0,
                    text(hit, "icon_url")));
        }
        return result;
    }

    /** Version la plus récente d'un mod pour ce loader et cette version de Minecraft (null si aucune). */
    public static JsonObject latestVersion(String projectId, String loader, String gameVersion) throws IOException {
        String url = API + "project/" + encode(projectId) + "/version"
                + "?loaders=" + encode("[\"" + loader + "\"]")
                + "&game_versions=" + encode("[\"" + gameVersion + "\"]");
        JsonArray versions = JsonParser.parseString(Http.getString(url)).getAsJsonArray();
        return versions.isEmpty() ? null : versions.get(0).getAsJsonObject();
    }

    public static JsonObject version(String versionId) throws IOException {
        return Http.getJson(API + "version/" + encode(versionId));
    }

    public static String projectTitle(String projectId) throws IOException {
        return Http.getJson(API + "project/" + encode(projectId)).get("title").getAsString();
    }

    private static String text(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }
}