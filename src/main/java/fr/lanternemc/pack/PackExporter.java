package fr.lanternemc.pack;

import com.google.gson.*;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.instance.InstanceManager;
import fr.lanternemc.loader.Loaders;
import fr.lanternemc.loader.ModLoader;
import fr.lanternemc.util.FileUtil;
import fr.lanternemc.util.Http;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Exporte une instance en modpack.
 *
 * - .mrpack (format Modrinth) : les mods/packs trouvés sur Modrinth sont juste référencés (lien de
 *   téléchargement), tout le reste va dans overrides/. S'importe dans Modrinth App, Prism Launcher…
 * - .zip : simple archive des fichiers choisis.
 */
public final class PackExporter {

    public enum Format { MRPACK, ZIP }

    /** Dossiers dont les fichiers peuvent être sur Modrinth. */
    private static final Set<String> MODRINTH_FOLDERS = Set.of("mods", "resourcepacks", "shaderpacks", "datapacks");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private PackExporter() {}

    /**
     * @param files    fichiers à exporter (dans instance.gameDir())
     * @param progress (message, pourcentage 0-100)
     */
    public static void export(Instance instance, List<Path> files, Format format, String name, String version,
                              Path output, BiConsumer<String, Integer> progress) throws IOException {
        Path gameDir = instance.gameDir();
        Map<Path, JsonObject> remote = format == Format.MRPACK ? findOnModrinth(gameDir, files, progress) : Map.of();

        Path tmp = output.resolveSibling(output.getFileName() + ".part");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(tmp))) {
            if (format == Format.MRPACK) {
                writeEntry(zip, "modrinth.index.json",
                        GSON.toJson(index(instance, name, version, remote)).getBytes(StandardCharsets.UTF_8));
            }
            int done = 0;
            for (Path file : files) {
                done++;
                if (remote.containsKey(file)) continue;
                String path = relative(gameDir, file);
                progress.accept("Ajout de " + path, 30 + 70 * done / Math.max(1, files.size()));
                zip.putNextEntry(new ZipEntry((format == Format.MRPACK ? "overrides/" : "") + path));
                Files.copy(file, zip);
                zip.closeEntry();
            }
        } catch (IOException e) {
            Files.deleteIfExists(tmp);
            throw e;
        }
        Files.move(tmp, output, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        System.out.println("Pack exporté : " + output + " (" + remote.size() + " fichier(s) Modrinth, "
                + (files.size() - remote.size()) + " fichier(s) inclus)");
    }

    // ------------------------------------------------------------ Modrinth

    /** Cherche sur Modrinth (par empreinte SHA-1) les mods et packs exportés. Fichier → entrée "files" du .mrpack. */
    private static Map<Path, JsonObject> findOnModrinth(Path gameDir, List<Path> files,
                                                        BiConsumer<String, Integer> progress) {
        Map<String, Path> bySha1 = new LinkedHashMap<>();
        Map<Path, String> sha512 = new HashMap<>();
        int done = 0;
        for (Path file : files) {
            done++;
            String path = relative(gameDir, file);
            String folder = path.contains("/") ? path.substring(0, path.indexOf('/')) : "";
            String lower = path.toLowerCase(Locale.ROOT);
            if (!MODRINTH_FOLDERS.contains(folder) || !(lower.endsWith(".jar") || lower.endsWith(".zip"))) continue;
            progress.accept("Analyse de " + path, 25 * done / Math.max(1, files.size()));
            try {
                bySha1.put(FileUtil.sha1(file), file);
                sha512.put(file, FileUtil.hash(file, "SHA-512"));
            } catch (IOException e) {
                System.out.println("Empreinte impossible : " + path);
            }
        }
        if (bySha1.isEmpty()) return Map.of();

        progress.accept("Recherche des mods sur Modrinth…", 27);
        Map<Path, JsonObject> result = new LinkedHashMap<>();
        try {
            JsonObject body = new JsonObject();
            JsonArray hashes = new JsonArray();
            bySha1.keySet().forEach(hashes::add);
            body.add("hashes", hashes);
            body.addProperty("algorithm", "sha1");
            JsonObject response = JsonParser.parseString(
                    Http.postJson("https://api.modrinth.com/v2/version_files", body.toString())).getAsJsonObject();

            for (Map.Entry<String, JsonElement> e : response.entrySet()) {
                Path file = bySha1.get(e.getKey());
                if (file == null) continue;
                for (JsonElement f : e.getValue().getAsJsonObject().getAsJsonArray("files")) {
                    JsonObject remoteFile = f.getAsJsonObject();
                    if (!e.getKey().equalsIgnoreCase(remoteFile.getAsJsonObject("hashes").get("sha1").getAsString())) continue;

                    JsonObject entry = new JsonObject();
                    entry.addProperty("path", relative(gameDir, file));
                    JsonObject h = new JsonObject();
                    h.addProperty("sha1", e.getKey());
                    h.addProperty("sha512", sha512.get(file));
                    entry.add("hashes", h);
                    JsonArray downloads = new JsonArray();
                    downloads.add(remoteFile.get("url").getAsString());
                    entry.add("downloads", downloads);
                    entry.addProperty("fileSize", Files.size(file));
                    result.put(file, entry);
                    break;
                }
            }
        } catch (Exception e) {
            // Pas d'Internet : tous les fichiers seront simplement inclus dans le pack
            System.out.println("Modrinth injoignable, fichiers inclus dans le pack : " + e.getMessage());
        }
        return result;
    }

    private static JsonObject index(Instance instance, String name, String version, Map<Path, JsonObject> remote)
            throws IOException {
        JsonObject index = new JsonObject();
        index.addProperty("formatVersion", 1);
        index.addProperty("game", "minecraft");
        index.addProperty("versionId", version);
        index.addProperty("name", name);
        index.addProperty("summary", "Exporté depuis LanterneMC");
        JsonArray files = new JsonArray();
        remote.values().forEach(files::add);
        index.add("files", files);

        JsonObject deps = new JsonObject();
        deps.addProperty("minecraft", instance.versionId);
        ModLoader loader = instance.loader == null ? ModLoader.VANILLA : instance.loader;
        if (loader != ModLoader.VANILLA) {
            if (instance.loaderVersion == null) {   // jamais lancée : on fixe la version maintenant
                instance.loaderVersion = Loaders.latestVersion(loader, instance.versionId);
                InstanceManager.save(instance);
            }
            switch (loader) {
                case FABRIC -> deps.addProperty("fabric-loader", instance.loaderVersion);
                case FORGE -> deps.addProperty("forge", forgeNumber(instance.loaderVersion, instance.versionId));
                case NEOFORGE -> deps.addProperty("neoforge", instance.loaderVersion);
                default -> { }
            }
        }
        index.add("dependencies", deps);
        return index;
    }

    /** "1.20.1-47.3.0" → "47.3.0", "1.7.10-10.13.4.1614-1.7.10" → "10.13.4.1614" (format attendu par .mrpack). */
    static String forgeNumber(String loaderVersion, String gameVersion) {
        String v = loaderVersion;
        if (v.startsWith(gameVersion + "-")) v = v.substring(gameVersion.length() + 1);
        if (v.endsWith("-" + gameVersion)) v = v.substring(0, v.length() - gameVersion.length() - 1);
        return v;
    }

    // ------------------------------------------------------------ Utilitaires

    private static String relative(Path gameDir, Path file) {
        return gameDir.relativize(file).toString().replace('\\', '/');
    }

    private static void writeEntry(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        OutputStream out = zip;
        out.write(data);
        zip.closeEntry();
    }
}