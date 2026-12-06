package fr.lanternemc.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.download.DownloadTask;
import fr.lanternemc.download.Downloader;
import fr.lanternemc.util.Http;
import fr.lanternemc.util.OS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Télécharge le Java officiel de Mojang demandé par chaque version (8, 17, 21…). */
public class JavaRuntimeManager {

    private static final String ALL_URL =
            "https://piston-meta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";

    private final Downloader downloader;

    public JavaRuntimeManager(Downloader downloader) {
        this.downloader = downloader;
    }

    /** Le java à utiliser pour cette version (téléchargé si besoin). */
    public Path getJava(JsonObject versionJson) throws IOException {
        String component = versionJson.has("javaVersion")
                ? versionJson.getAsJsonObject("javaVersion").get("component").getAsString()
                : "jre-legacy";   // très vieilles versions : Java 8

        Path home = LauncherPaths.RUNTIMES.resolve(component);
        Path java = javaExecutable(home);
        Path marker = home.resolve(".installed");
        if (Files.exists(marker) && Files.exists(java)) return java;

        JsonObject platform = Http.getJson(ALL_URL).getAsJsonObject(platformKey());
        if (platform == null || !platform.has(component) || platform.getAsJsonArray(component).isEmpty()) {
            System.out.println("Pas de Java Mojang pour ce système, utilisation du Java actuel");
            return currentJava();
        }
        JsonArray entries = platform.getAsJsonArray(component);
        String manifestUrl = entries.get(0).getAsJsonObject().getAsJsonObject("manifest").get("url").getAsString();

        List<DownloadTask> tasks = new ArrayList<>();
        List<Path> executables = new ArrayList<>();
        List<Map.Entry<Path, String>> links = new ArrayList<>();
        for (Map.Entry<String, JsonElement> e : Http.getJson(manifestUrl).getAsJsonObject("files").entrySet()) {
            JsonObject f = e.getValue().getAsJsonObject();
            Path target = home.resolve(e.getKey());
            switch (f.get("type").getAsString()) {
                case "directory" -> Files.createDirectories(target);
                case "file" -> {
                    JsonObject raw = f.getAsJsonObject("downloads").getAsJsonObject("raw");
                    tasks.add(new DownloadTask(raw.get("url").getAsString(), target,
                            raw.get("sha1").getAsString(), raw.get("size").getAsLong()));
                    if (f.has("executable") && f.get("executable").getAsBoolean()) executables.add(target);
                }
                case "link" -> links.add(Map.entry(target, f.get("target").getAsString()));
                default -> { }
            }
        }
        downloader.downloadAll(tasks, "Java " + component);

        for (Path p : executables) p.toFile().setExecutable(true, false);
        if (OS.current() != OS.WINDOWS) {
            for (Map.Entry<Path, String> link : links) {
                if (Files.exists(link.getKey(), LinkOption.NOFOLLOW_LINKS)) continue;
                Files.createDirectories(link.getKey().getParent());
                Files.createSymbolicLink(link.getKey(), Path.of(link.getValue()));
            }
        }
        Files.writeString(marker, manifestUrl);
        return java;
    }

    private static String platformKey() {
        boolean arm = OS.isArm();
        return switch (OS.current()) {
            case WINDOWS -> arm ? "windows-arm64" : OS.is64Bit() ? "windows-x64" : "windows-x86";
            case OSX -> arm ? "mac-os-arm64" : "mac-os";
            case LINUX -> arm ? "linux-arm64" : OS.is64Bit() ? "linux" : "linux-i386";
        };
    }

    private static Path javaExecutable(Path home) {
        return switch (OS.current()) {
            case WINDOWS -> home.resolve("bin").resolve("javaw.exe");
            case OSX -> home.resolve("jre.bundle/Contents/Home/bin/java");
            case LINUX -> home.resolve("bin").resolve("java");
        };
    }

    /** Le Java qui fait tourner le launcher (solution de repli). */
    public static Path currentJava() {
        String exe = OS.current() == OS.WINDOWS ? "javaw.exe" : "java";
        return Path.of(System.getProperty("java.home"), "bin", exe);
    }
}