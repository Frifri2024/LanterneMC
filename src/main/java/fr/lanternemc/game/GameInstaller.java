package fr.lanternemc.game;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.download.DownloadTask;
import fr.lanternemc.download.Downloader;
import fr.lanternemc.util.FileUtil;
import fr.lanternemc.util.OS;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Télécharge tout ce qu'il faut pour lancer une version : JSON, client, libraries, natives, assets. */
public class GameInstaller {

    private static final String RESOURCES_URL = "https://resources.download.minecraft.net/";

    private final Downloader downloader;

    public GameInstaller(Downloader downloader) {
        this.downloader = downloader;
    }

    /** @param gameDir dossier de jeu de l'instance (utilisé par les très vieilles versions pour leurs sons) */
    public InstalledVersion install(Version version, Path gameDir) throws IOException {
        String id = version.id();
        Path versionDir = LauncherPaths.VERSIONS.resolve(id);

        // 1) JSON de la version
        Path jsonFile = versionDir.resolve(id + ".json");
        downloader.download(new DownloadTask(version.url(), jsonFile, version.sha1(), -1));
        JsonObject json = FileUtil.readJson(jsonFile);

        // 2) Libraries, natives, client, config de logs
        List<DownloadTask> tasks = new ArrayList<>();
        List<Path> classpath = new ArrayList<>();
        List<Path> nativeJars = new ArrayList<>();

        for (JsonElement element : json.getAsJsonArray("libraries")) {
            JsonObject lib = element.getAsJsonObject();
            if (!Rules.isAllowed(lib.getAsJsonArray("rules")) || !lib.has("downloads")) continue;
            JsonObject downloads = lib.getAsJsonObject("downloads");

            if (downloads.has("artifact")) {
                DownloadTask task = libraryTask(downloads.getAsJsonObject("artifact"));
                tasks.add(task);
                if (!classpath.contains(task.target())) classpath.add(task.target());
            }

            // Anciennes versions (≤ 1.18) : jar de natives séparé, à extraire
            String classifier = nativeClassifier(lib);
            if (classifier != null && downloads.has("classifiers")
                    && downloads.getAsJsonObject("classifiers").has(classifier)) {
                DownloadTask task = libraryTask(downloads.getAsJsonObject("classifiers").getAsJsonObject(classifier));
                tasks.add(task);
                nativeJars.add(task.target());
            }
        }

        JsonObject client = json.getAsJsonObject("downloads").getAsJsonObject("client");
        Path clientJar = versionDir.resolve(id + ".jar");
        tasks.add(new DownloadTask(client.get("url").getAsString(), clientJar,
                client.get("sha1").getAsString(), client.get("size").getAsLong()));
        classpath.add(clientJar);

        if (json.has("logging")) {
            JsonObject file = json.getAsJsonObject("logging").getAsJsonObject("client").getAsJsonObject("file");
            tasks.add(new DownloadTask(file.get("url").getAsString(), logConfigPath(file.get("id").getAsString()),
                    file.get("sha1").getAsString(), file.get("size").getAsLong()));
        }

        downloader.downloadAll(tasks, "Client et bibliothèques");
        extractNatives(nativeJars, nativesDir(id));

        // 3) Assets
        String assetIndex = installAssets(json, gameDir);

        System.out.println("Version " + id + " prête");
        return new InstalledVersion(id, json, classpath, assetIndex);
    }

    public static Path nativesDir(String versionId) {
        return LauncherPaths.VERSIONS.resolve(versionId).resolve("natives");
    }

    public static Path logConfigPath(String id) {
        return LauncherPaths.ASSETS.resolve("log_configs").resolve(id);
    }

    private static DownloadTask libraryTask(JsonObject artifact) {
        return new DownloadTask(artifact.get("url").getAsString(),
                LauncherPaths.LIBRARIES.resolve(artifact.get("path").getAsString()),
                artifact.get("sha1").getAsString(), artifact.get("size").getAsLong());
    }

    /** "natives": {"windows": "natives-windows-${arch}", ...} → classifier pour ce système. */
    private static String nativeClassifier(JsonObject lib) {
        if (!lib.has("natives")) return null;
        JsonObject natives = lib.getAsJsonObject("natives");
        if (!natives.has(OS.current().id)) return null;
        return natives.get(OS.current().id).getAsString().replace("${arch}", OS.is64Bit() ? "64" : "32");
    }

    /** Dézippe les .dll / .so / .dylib à plat dans le dossier natives (sans META-INF). */
    private static void extractNatives(List<Path> jars, Path nativesDir) throws IOException {
        Files.createDirectories(nativesDir);
        for (Path jar : jars) {
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (entry.isDirectory() || entry.getName().startsWith("META-INF/")) continue;
                    Path out = nativesDir.resolve(Path.of(entry.getName()).getFileName().toString());
                    if (Files.exists(out) && Files.size(out) == entry.getSize()) continue;
                    try (InputStream in = zip.getInputStream(entry)) {
                        Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }
    }

    private String installAssets(JsonObject json, Path gameDir) throws IOException {
        JsonObject ai = json.getAsJsonObject("assetIndex");
        String indexId = ai.get("id").getAsString();
        Path indexFile = LauncherPaths.ASSETS.resolve("indexes").resolve(indexId + ".json");
        downloader.download(new DownloadTask(ai.get("url").getAsString(), indexFile,
                ai.get("sha1").getAsString(), ai.get("size").getAsLong()));

        JsonObject index = FileUtil.readJson(indexFile);
        JsonObject objects = index.getAsJsonObject("objects");

        List<DownloadTask> tasks = new ArrayList<>();
        for (String name : objects.keySet()) {
            JsonObject o = objects.getAsJsonObject(name);
            String hash = o.get("hash").getAsString();
            tasks.add(new DownloadTask(RESOURCES_URL + objectPath(hash), assetObject(hash), hash, o.get("size").getAsLong()));
        }
        downloader.downloadAll(tasks, "Assets");

        // ≤ 1.6 : le jeu veut les fichiers sous leur vrai nom
        boolean virtual = index.has("virtual") && index.get("virtual").getAsBoolean();
        boolean mapToResources = index.has("map_to_resources") && index.get("map_to_resources").getAsBoolean();
        if (virtual || mapToResources) {
            Path base = virtual ? LauncherPaths.ASSETS.resolve("virtual").resolve(indexId) : gameDir.resolve("resources");
            for (String name : objects.keySet()) {
                Path target = base.resolve(name);
                if (Files.exists(target)) continue;
                Files.createDirectories(target.getParent());
                Files.copy(assetObject(objects.getAsJsonObject(name).get("hash").getAsString()), target);
            }
        }
        return indexId;
    }

    private static String objectPath(String hash) {
        return hash.substring(0, 2) + "/" + hash;
    }

    private static Path assetObject(String hash) {
        return LauncherPaths.ASSETS.resolve("objects").resolve(objectPath(hash));
    }
}