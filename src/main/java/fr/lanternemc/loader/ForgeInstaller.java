package fr.lanternemc.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.download.DownloadTask;
import fr.lanternemc.download.Downloader;
import fr.lanternemc.game.InstalledVersion;
import fr.lanternemc.game.Rules;
import fr.lanternemc.util.FileUtil;
import fr.lanternemc.util.Http;
import fr.lanternemc.util.Maven;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Installe Forge ou NeoForge par-dessus une version vanilla déjà installée.
 *
 * - Forge 1.7.10 → 1.12.2 (ancien installateur) : on fait l'installation nous-mêmes
 *   (jar "universal" extrait de l'installateur + téléchargement des bibliothèques).
 * - Forge 1.13+ et NeoForge : on utilise l'installateur officiel en mode invisible (--installClient),
 *   qui patche le jeu dans nos dossiers versions/ et libraries/. On lit ensuite le JSON qu'il a créé.
 * Dans les deux cas, le résultat est fusionné avec vanilla.
 */
public class ForgeInstaller {

    private static final String FORGE_REPO = "https://maven.minecraftforge.net/";
    private static final String FORGE_MAVEN = FORGE_REPO + "net/minecraftforge/forge/";
    private static final String FORGE_PROMOTIONS =
            "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json";
    private static final String NEOFORGE_MAVEN = "https://maven.neoforged.net/releases/net/neoforged/neoforge/";
    /** Dépôts essayés dans l'ordre pour les bibliothèques des anciens Forge. */
    private static final List<String> LEGACY_REPOS = List.of(
            FORGE_REPO, "https://libraries.minecraft.net/", "https://repo1.maven.org/maven2/");

    private static final Pattern VERSION_TAG = Pattern.compile("<version>([^<]+)</version>");
    /** Marqueur écrit quand l'installation a réussi (évite de relancer l'installateur à chaque partie). */
    private static final String MARKER = ".lanternemc-installed";

    private final Downloader downloader;
    private final ModLoader loader;

    public ForgeInstaller(Downloader downloader, ModLoader loader) {
        this.downloader = downloader;
        this.loader = loader;
    }

    // =================================================================== Versions disponibles

    /** Toutes les versions du loader publiées (ordre du dépôt Maven : de la plus ancienne à la plus récente). */
    private static List<String> allVersions(ModLoader loader) throws IOException {
        String xml = Http.getString((loader == ModLoader.FORGE ? FORGE_MAVEN : NEOFORGE_MAVEN) + "maven-metadata.xml");
        List<String> list = new ArrayList<>();
        Matcher m = VERSION_TAG.matcher(xml);
        while (m.find()) list.add(m.group(1).trim());
        return list;
    }

    /** Version de Minecraft correspondant à une version du loader (null si non gérée). */
    static String gameVersionOf(ModLoader loader, String loaderVersion) {
        if (loader == ModLoader.FORGE) {
            // "1.20.1-47.3.0" → "1.20.1", "1.7.10-10.13.4.1614-1.7.10" → "1.7.10" (1.7 et plus)
            int dash = loaderVersion.indexOf('-');
            if (dash <= 0) return null;
            String mc = loaderVersion.substring(0, dash);
            Matcher old = Pattern.compile("^1\\.(\\d+)").matcher(mc);
            if (old.find() && Integer.parseInt(old.group(1)) < 7) return null;
            return mc;
        }
        // NeoForge : "21.1.77" → "1.21.1", "20.2.86" → "1.20.2", "21.0.10-beta" → "1.21"
        //            nouvelles versions du jeu (26.1…) : "26.1.0.5" → "26.1"
        String[] p = loaderVersion.split("[.-]");
        if (p.length < 2) return null;
        try {
            int major = Integer.parseInt(p[0]);
            int minor = Integer.parseInt(p[1]);
            if (major >= 25) {
                int patch = p.length > 2 && p[2].matches("\\d+") ? Integer.parseInt(p[2]) : 0;
                return major + "." + minor + (patch == 0 ? "" : "." + patch);
            }
            if (major < 20) return null;
            return "1." + major + (minor == 0 ? "" : "." + minor);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Set<String> supportedGameVersions(ModLoader loader) throws IOException {
        Set<String> result = new HashSet<>();
        for (String v : allVersions(loader)) {
            String mc = gameVersionOf(loader, v);
            if (mc != null) result.add(mc);
        }
        return result;
    }

    /** Forge : version "recommandée" sinon la dernière. NeoForge : dernière stable sinon la dernière bêta. */
    static String latestVersion(ModLoader loader, String gameVersion) throws IOException {
        List<String> all = allVersions(loader);
        if (loader == ModLoader.FORGE) {
            try {
                JsonObject promos = Http.getJson(FORGE_PROMOTIONS).getAsJsonObject("promos");
                for (String kind : new String[]{"-recommended", "-latest"}) {
                    if (!promos.has(gameVersion + kind)) continue;
                    // Anciennes versions : le vrai nom a un suffixe ("1.7.10-10.13.4.1614-1.7.10")
                    String wanted = gameVersion + "-" + promos.get(gameVersion + kind).getAsString();
                    for (String v : all) {
                        if (v.equals(wanted) || v.startsWith(wanted + "-")) return v;
                    }
                }
            } catch (Exception e) {
                System.out.println("Promotions Forge indisponibles : " + e.getMessage());
            }
        }
        String stable = null, any = null;
        for (String v : all) {
            if (!gameVersion.equals(gameVersionOf(loader, v))) continue;
            any = v;
            if (!v.contains("beta") && !v.contains("alpha")) stable = v;
        }
        String chosen = stable != null ? stable : any;
        if (chosen == null) throw new IOException(loader.label + " n'est pas disponible pour Minecraft " + gameVersion);
        return chosen;
    }

    // =================================================================== Installation

    /** Installe (si besoin) puis renvoie la version vanilla "fusionnée" avec Forge/NeoForge. */
    public InstalledVersion install(InstalledVersion vanilla, String loaderVersion, Path java) throws IOException {
        Path installer = downloadInstaller(loaderVersion);
        JsonObject installProfile = readInstallProfile(installer);

        if (installProfile.has("versionInfo")) {   // Forge 1.7.10 → 1.12.2
            return installLegacy(vanilla, installer, installProfile, loaderVersion);
        }
        if (!installProfile.has("version")) {
            throw new IOException("Installateur " + loader.label + " non reconnu : " + installer.getFileName());
        }

        String id = installProfile.get("version").getAsString();
        Path versionJson = LauncherPaths.VERSIONS.resolve(id).resolve(id + ".json");
        Path marker = LauncherPaths.VERSIONS.resolve(id).resolve(MARKER);

        if (!Files.exists(marker) || !Files.exists(versionJson)) {
            runInstaller(installer, java);
            if (!Files.exists(versionJson)) {
                throw new IOException("L'installateur " + loader.label + " n'a pas créé " + id + ".json (voir les Logs)");
            }
            Files.writeString(marker, loaderVersion);
        }

        JsonObject profile = FileUtil.readJson(versionJson);
        return mergeModern(vanilla, profile, loaderVersion);
    }

    private Path downloadInstaller(String loaderVersion) throws IOException {
        String base = loader == ModLoader.FORGE ? FORGE_MAVEN : NEOFORGE_MAVEN;
        String artifact = loader == ModLoader.FORGE ? "forge" : "neoforge";
        String file = artifact + "-" + loaderVersion + "-installer.jar";
        Path target = LauncherPaths.ROOT.resolve("installers").resolve(file);
        if (!Files.exists(target)) {
            downloader.download(new DownloadTask(base + loaderVersion + "/" + file, target, null, -1));
        }
        return target;
    }

    /** Contenu de install_profile.json, à la racine de l'installateur. */
    private static JsonObject readInstallProfile(Path installer) throws IOException {
        try (ZipFile zip = new ZipFile(installer.toFile())) {
            ZipEntry entry = zip.getEntry("install_profile.json");
            if (entry == null) throw new IOException("Installateur invalide : " + installer.getFileName());
            try (InputStream in = zip.getInputStream(entry)) {
                return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            }
        }
    }

    // =================================================================== Ancien Forge (1.7.10 → 1.12.2)

    private InstalledVersion installLegacy(InstalledVersion vanilla, Path installer, JsonObject installProfile,
                                           String loaderVersion) throws IOException {
        JsonObject install = installProfile.getAsJsonObject("install");
        JsonObject info = installProfile.getAsJsonObject("versionInfo");

        // 1) Le jar de Forge ("universal") est dans l'installateur : on l'extrait dans libraries/
        String forgeName = install.get("path").getAsString();
        Path forgeJar = LauncherPaths.LIBRARIES.resolve(Maven.path(forgeName));
        if (!Files.exists(forgeJar)) {
            try (ZipFile zip = new ZipFile(installer.toFile())) {
                ZipEntry entry = zip.getEntry(install.get("filePath").getAsString());
                if (entry == null) throw new IOException("Jar Forge introuvable dans l'installateur");
                Files.createDirectories(forgeJar.getParent());
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, forgeJar, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }

        // 2) Les bibliothèques (les natives restent gérées par vanilla)
        List<Path> classpath = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        List<JsonObject> missing = new ArrayList<>();
        for (JsonElement e : info.getAsJsonArray("libraries")) {
            JsonObject lib = e.getAsJsonObject();
            if (lib.has("natives") || !Rules.isAllowed(lib.getAsJsonArray("rules"))) continue;
            String name = lib.get("name").getAsString();
            Path target = name.equals(forgeName) ? forgeJar : LauncherPaths.LIBRARIES.resolve(Maven.path(name));
            if (!Files.exists(target)) missing.add(lib);
            if (!classpath.contains(target)) classpath.add(target);
            keys.add(Maven.key(name));
        }

        int done = 0;
        for (JsonObject lib : missing) {
            downloadLegacyLibrary(lib);
            System.out.println("Bibliothèques Forge : " + (++done) + "/" + missing.size());
        }

        return finish(vanilla, info, classpath, keys, loaderVersion);
    }

    /** Essaie le dépôt indiqué par Forge, puis les dépôts connus. */
    private void downloadLegacyLibrary(JsonObject lib) throws IOException {
        String name = lib.get("name").getAsString();
        String path = Maven.path(name);
        Path target = LauncherPaths.LIBRARIES.resolve(path);

        Set<String> repos = new LinkedHashSet<>();
        if (lib.has("url")) {
            String url = lib.get("url").getAsString().replace("http://", "https://");
            if (url.contains("files.minecraftforge.net")) url = FORGE_REPO;   // ancienne adresse du dépôt
            repos.add(url.endsWith("/") ? url : url + "/");
        }
        repos.addAll(LEGACY_REPOS);

        IOException last = null;
        for (String repo : repos) {
            try {
                downloader.download(new DownloadTask(repo + path, target, null, -1));
                return;
            } catch (IOException e) {
                last = e;
            }
        }
        throw new IOException("Bibliothèque Forge introuvable : " + name, last);
    }

    // =================================================================== Forge 1.13+ / NeoForge

    /** Lance l'installateur officiel sans fenêtre, ses messages vont dans la fenêtre Logs. */
    private void runInstaller(Path installer, Path java) throws IOException {
        Path root = LauncherPaths.ROOT;
        // L'installateur exige ce fichier (celui du launcher officiel) pour accepter le dossier
        Path profiles = root.resolve("launcher_profiles.json");
        if (!Files.exists(profiles)) Files.writeString(profiles, "{\"profiles\":{}}");

        // java.exe plutôt que javaw.exe pour bien récupérer les messages
        Path console = java.resolveSibling(java.getFileName().toString().replace("javaw", "java"));
        if (Files.exists(console)) java = console;

        System.out.println("Installation de " + loader.label + " (cela peut prendre une à deux minutes)...");
        List<String> cmd = List.of(java.toAbsolutePath().toString(), "-Djava.awt.headless=true",
                "-jar", installer.toAbsolutePath().toString(), "--installClient", root.toAbsolutePath().toString());
        Process process = new ProcessBuilder(cmd)
                .directory(installer.getParent().toFile())
                .redirectErrorStream(true)
                .start();
        try (BufferedReader in = process.inputReader()) {
            String line;
            while ((line = in.readLine()) != null) System.out.println("[" + loader.label + "] " + line);
        }
        try {
            int code = process.waitFor();
            if (code != 0) throw new IOException("L'installation de " + loader.label + " a échoué (code " + code + "), voir les Logs");
        } catch (InterruptedException e) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new IOException("Installation interrompue", e);
        }
    }

    private InstalledVersion mergeModern(InstalledVersion vanilla, JsonObject profile, String loaderVersion) throws IOException {
        // Bibliothèques du loader (déjà téléchargées ou générées par l'installateur)
        List<DownloadTask> missing = new ArrayList<>();
        List<Path> classpath = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (JsonElement e : profile.getAsJsonArray("libraries")) {
            JsonObject lib = e.getAsJsonObject();
            String name = lib.get("name").getAsString();
            JsonObject artifact = lib.has("downloads") && lib.getAsJsonObject("downloads").has("artifact")
                    ? lib.getAsJsonObject("downloads").getAsJsonObject("artifact") : null;
            String path = artifact != null && artifact.has("path") ? artifact.get("path").getAsString() : Maven.path(name);
            Path target = LauncherPaths.LIBRARIES.resolve(path);

            String url = artifact != null && artifact.has("url") ? artifact.get("url").getAsString() : "";
            if (!url.isEmpty()) {
                missing.add(new DownloadTask(url, target,
                        artifact.has("sha1") ? artifact.get("sha1").getAsString() : null,
                        artifact.has("size") ? artifact.get("size").getAsLong() : -1));
            } else if (!Files.exists(target)) {
                throw new IOException("Fichier " + loader.label + " manquant : " + path + " (réinstalle l'instance)");
            }
            if (!classpath.contains(target)) classpath.add(target);
            keys.add(Maven.key(name));
        }
        downloader.downloadAll(missing, loader.label + " " + loaderVersion);   // vérifie / complète
        return finish(vanilla, profile, classpath, keys, loaderVersion);
    }

    // =================================================================== Fusion avec vanilla

    /** Bibliothèques du loader d'abord, puis celles de vanilla qu'il ne remplace pas ; classe principale et arguments du loader. */
    private InstalledVersion finish(InstalledVersion vanilla, JsonObject profile, List<Path> loaderLibs,
                                    Set<String> keys, String loaderVersion) {
        List<Path> classpath = new ArrayList<>(loaderLibs);
        for (Path p : vanilla.classpath()) {
            String key = FabricInstaller.keyFromPath(p);
            if ((key == null || !keys.contains(key)) && !classpath.contains(p)) classpath.add(p);
        }

        JsonObject merged = vanilla.json().deepCopy();
        merged.add("mainClass", profile.get("mainClass"));
        // ≤ 1.12.2 : chaîne complète qui remplace celle de vanilla (avec le --tweakClass de Forge)
        if (profile.has("minecraftArguments")) merged.add("minecraftArguments", profile.get("minecraftArguments"));
        // 1.13+ : arguments ajoutés à ceux de vanilla
        if (profile.has("arguments")) {
            if (!merged.has("arguments")) merged.add("arguments", new JsonObject());
            JsonObject arguments = merged.getAsJsonObject("arguments");
            JsonObject extra = profile.getAsJsonObject("arguments");
            for (String side : new String[]{"jvm", "game"}) {
                if (!extra.has(side)) continue;
                if (!arguments.has(side)) arguments.add(side, new JsonArray());
                arguments.getAsJsonArray(side).addAll(extra.getAsJsonArray(side));
            }
        }

        System.out.println(loader.label + " " + loaderVersion + " prêt pour Minecraft " + vanilla.id());
        return new InstalledVersion(vanilla.id(), merged, classpath, vanilla.assetIndex());
    }
}