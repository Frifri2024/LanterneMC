package fr.lanternemc.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.download.DownloadTask;
import fr.lanternemc.download.Downloader;
import fr.lanternemc.game.InstalledVersion;
import fr.lanternemc.util.FileUtil;
import fr.lanternemc.util.Http;
import fr.lanternemc.util.Maven;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Installe Fabric par-dessus une version vanilla déjà installée.
 * API officielle : https://meta.fabricmc.net
 */
public class FabricInstaller {

    private static final String META = "https://meta.fabricmc.net/v2/versions/";

    private final Downloader downloader;

    public FabricInstaller(Downloader downloader) {
        this.downloader = downloader;
    }

    // ------------------------------------------------------------ Infos

    /** Versions de Minecraft compatibles avec Fabric. */
    public static Set<String> supportedGameVersions() throws IOException {
        Set<String> ids = new HashSet<>();
        for (JsonElement e : JsonParser.parseString(Http.getString(META + "game")).getAsJsonArray()) {
            ids.add(e.getAsJsonObject().get("version").getAsString());
        }
        return ids;
    }

    /** Dernière version stable du Fabric Loader pour cette version de Minecraft. */
    public static String latestLoader(String gameVersion) throws IOException {
        JsonArray list = JsonParser.parseString(Http.getString(META + "loader/" + encode(gameVersion)))
                .getAsJsonArray();
        if (list.isEmpty()) throw new IOException("Fabric n'est pas disponible pour Minecraft " + gameVersion);
        for (JsonElement e : list) {
            JsonObject loader = e.getAsJsonObject().getAsJsonObject("loader");
            if (loader.get("stable").getAsBoolean()) return loader.get("version").getAsString();
        }
        return list.get(0).getAsJsonObject().getAsJsonObject("loader").get("version").getAsString();
    }

    // ------------------------------------------------------------ Installation

    /** Télécharge Fabric et renvoie la version vanilla "fusionnée" avec Fabric, prête à lancer. */
    public InstalledVersion install(InstalledVersion vanilla, String loaderVersion) throws IOException {
        if (!vanilla.json().has("arguments")) {
            throw new IOException("Fabric n'est pas disponible pour Minecraft " + vanilla.id());
        }

        // 1) Profil Fabric (gardé en cache pour pouvoir relancer hors connexion)
        String id = "fabric-loader-" + loaderVersion + "-" + vanilla.id();
        Path profileFile = LauncherPaths.VERSIONS.resolve(id).resolve(id + ".json");
        if (!Files.exists(profileFile)) {
            String json = Http.getString(META + "loader/" + encode(vanilla.id()) + "/" + encode(loaderVersion)
                    + "/profile/json");
            Files.createDirectories(profileFile.getParent());
            Files.writeString(profileFile, json);
        }
        JsonObject profile = FileUtil.readJson(profileFile);

        // 2) Bibliothèques Fabric (format Maven : "name" + "url")
        List<DownloadTask> tasks = new ArrayList<>();
        List<Path> classpath = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (JsonElement e : profile.getAsJsonArray("libraries")) {
            JsonObject lib = e.getAsJsonObject();
            String name = lib.get("name").getAsString();
            String repo = lib.has("url") ? lib.get("url").getAsString() : "https://maven.fabricmc.net/";
            if (!repo.endsWith("/")) repo += "/";
            String path = Maven.path(name);
            Path target = LauncherPaths.LIBRARIES.resolve(path);
            tasks.add(new DownloadTask(repo + path, target,
                    lib.has("sha1") ? lib.get("sha1").getAsString() : null,
                    lib.has("size") ? lib.get("size").getAsLong() : -1));
            classpath.add(target);
            keys.add(Maven.key(name));
        }
        downloader.downloadAll(tasks, "Fabric " + loaderVersion);

        // 3) Classpath : Fabric d'abord, puis vanilla sans les bibliothèques remplacées par Fabric
        for (Path p : vanilla.classpath()) {
            String key = keyFromPath(p);
            if (key == null || !keys.contains(key)) classpath.add(p);
        }

        // 4) JSON fusionné : classe principale et arguments de Fabric ajoutés à ceux de vanilla
        JsonObject merged = vanilla.json().deepCopy();
        merged.add("mainClass", profile.get("mainClass"));
        JsonObject arguments = merged.getAsJsonObject("arguments");
        if (profile.has("arguments")) {
            JsonObject extra = profile.getAsJsonObject("arguments");
            for (String side : new String[]{"jvm", "game"}) {
                if (!extra.has(side)) continue;
                if (!arguments.has(side)) arguments.add(side, new JsonArray());
                arguments.getAsJsonArray(side).addAll(extra.getAsJsonArray(side));
            }
        }

        System.out.println("Fabric " + loaderVersion + " prêt pour Minecraft " + vanilla.id());
        return new InstalledVersion(vanilla.id(), merged, classpath, vanilla.assetIndex());
    }

    /** Retrouve "groupe:artefact" à partir du chemin d'un jar dans libraries/ (null pour client.jar). */
    private static String keyFromPath(Path jar) {
        Path libs = LauncherPaths.LIBRARIES.toAbsolutePath();
        Path abs = jar.toAbsolutePath();
        if (!abs.startsWith(libs)) return null;
        Path rel = libs.relativize(abs);
        int n = rel.getNameCount();
        if (n < 4) return null;
        String file = rel.getFileName().toString();
        String artifact = rel.getName(n - 3).toString();
        String version = rel.getName(n - 2).toString();
        String group = rel.subpath(0, n - 3).toString().replace('\\', '/').replace('/', '.');
        String prefix = artifact + "-" + version;
        String classifier = file.length() > prefix.length() + 4 && file.startsWith(prefix + "-")
                ? file.substring(prefix.length() + 1, file.length() - 4) : null;
        return classifier == null ? group + ":" + artifact : group + ":" + artifact + ":" + classifier;
    }

    private static String encode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }
}