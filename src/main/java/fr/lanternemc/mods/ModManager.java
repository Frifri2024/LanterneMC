package fr.lanternemc.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import fr.lanternemc.download.DownloadTask;
import fr.lanternemc.download.Downloader;
import fr.lanternemc.instance.Instance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.stream.Stream;

/**
 * Mods d'une instance (dossier minecraft/mods) : installation depuis Modrinth, activation, suppression.
 * Un mod désactivé est renommé en "xxx.jar.disabled" (même convention que Modrinth App, Prism, CurseForge) :
 * le jeu l'ignore mais il reste dans le dossier.
 */
public class ModManager {

    private static final String DISABLED = ".disabled";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Instance instance;
    private final String loader;
    private final Path modsDir;
    private final Path listFile;
    private final Downloader downloader;
    private final Map<String, InstalledMod> mods = new LinkedHashMap<>();

    public ModManager(Instance instance, Downloader downloader) {
        this.instance = instance;
        this.loader = instance.loader.modrinthId;
        this.modsDir = instance.gameDir().resolve("mods");
        this.listFile = instance.dir().resolve("mods.json");
        this.downloader = downloader;
        load();
    }

    public Path modsDir() {
        return modsDir;
    }

    public boolean isInstalled(String projectId) {
        return mods.containsKey(projectId);
    }

    /** Installe un mod et ses dépendances obligatoires. Renvoie les noms des mods ajoutés. */
    public List<String> install(String projectId, String title) throws IOException {
        List<String> added = new ArrayList<>();
        install(projectId, title, null, added, new HashSet<>());
        save();
        return added;
    }

    private void install(String projectId, String title, String versionId, List<String> added, Set<String> seen)
            throws IOException {
        if (!seen.add(projectId) || mods.containsKey(projectId)) return;

        JsonObject version = versionId != null
                ? ModrinthApi.version(versionId)
                : ModrinthApi.latestVersion(projectId, loader, instance.versionId);
        if (version == null) {
            throw new IOException("« " + title + " » n'existe pas pour " + instance.displayVersion());
        }

        // Fichier principal de la version
        JsonObject file = null;
        for (JsonElement e : version.getAsJsonArray("files")) {
            JsonObject f = e.getAsJsonObject();
            if (file == null || f.get("primary").getAsBoolean()) file = f;
        }
        if (file == null) throw new IOException("Aucun fichier à télécharger pour « " + title + " »");

        String fileName = file.get("filename").getAsString();
        downloader.download(new DownloadTask(file.get("url").getAsString(), modsDir.resolve(fileName),
                file.getAsJsonObject("hashes").get("sha1").getAsString(), file.get("size").getAsLong()));
        mods.put(projectId, new InstalledMod(projectId, title, version.get("id").getAsString(),
                version.get("version_number").getAsString(), fileName));
        added.add(title);
        System.out.println("Mod installé : " + title + " (" + fileName + ")");

        // Dépendances obligatoires (ex : Fabric API)
        for (JsonElement e : version.getAsJsonArray("dependencies")) {
            JsonObject dep = e.getAsJsonObject();
            if (!"required".equals(dep.get("dependency_type").getAsString())) continue;
            String depVersion = dep.has("version_id") && !dep.get("version_id").isJsonNull()
                    ? dep.get("version_id").getAsString() : null;
            String depProject = dep.has("project_id") && !dep.get("project_id").isJsonNull()
                    ? dep.get("project_id").getAsString() : null;
            if (depProject == null && depVersion != null) {
                depProject = ModrinthApi.version(depVersion).get("project_id").getAsString();
            }
            if (depProject == null) continue;
            try {
                install(depProject, ModrinthApi.projectTitle(depProject), depVersion, added, seen);
            } catch (IOException ex) {
                System.out.println("Dépendance ignorée : " + ex.getMessage());
            }
        }
    }

    /** Tous les mods du dossier (Modrinth ou ajoutés à la main), activés ou non, par ordre alphabétique. */
    public List<ModFile> files() {
        Map<String, InstalledMod> byFile = new HashMap<>();
        for (InstalledMod m : mods.values()) byFile.put(m.fileName(), m);

        List<ModFile> list = new ArrayList<>();
        if (!Files.isDirectory(modsDir)) return list;
        try (Stream<Path> stream = Files.list(modsDir)) {
            for (Path p : stream.filter(Files::isRegularFile).toList()) {
                String name = p.getFileName().toString();
                boolean enabled = !name.endsWith(DISABLED);
                String base = enabled ? name : name.substring(0, name.length() - DISABLED.length());
                String lower = base.toLowerCase(Locale.ROOT);
                if (!lower.endsWith(".jar") && !lower.endsWith(".zip")) continue;
                InstalledMod m = byFile.get(base);
                list.add(m != null
                        ? new ModFile(base, m.title(), m.versionNumber(), m.projectId(), enabled)
                        : new ModFile(base, base.substring(0, base.length() - 4), "", null, enabled));
            }
        } catch (IOException e) {
            System.out.println("Dossier mods illisible : " + e.getMessage());
        }
        list.sort(Comparator.comparing(m -> m.title().toLowerCase(Locale.ROOT)));
        return list;
    }

    /** Active (fichier .jar) ou désactive (fichier .jar.disabled) un mod. */
    public void setEnabled(ModFile mod, boolean enabled) throws IOException {
        if (mod.enabled() == enabled) return;
        Path on = modsDir.resolve(mod.fileName());
        Path off = modsDir.resolve(mod.fileName() + DISABLED);
        if (enabled) Files.move(off, on, StandardCopyOption.REPLACE_EXISTING);
        else Files.move(on, off, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Supprime le fichier du mod (activé ou non). */
    public void delete(ModFile mod) throws IOException {
        Files.deleteIfExists(modsDir.resolve(mod.fileName()));
        Files.deleteIfExists(modsDir.resolve(mod.fileName() + DISABLED));
        mods.values().removeIf(m -> m.fileName().equals(mod.fileName()));
        save();
    }

    // ------------------------------------------------------------ mods.json

    private void load() {
        try {
            if (!Files.exists(listFile)) return;
            Map<String, InstalledMod> saved = GSON.fromJson(Files.readString(listFile),
                    new TypeToken<Map<String, InstalledMod>>() {}.getType());
            if (saved == null) return;
            // On oublie les mods dont le fichier a été supprimé à la main
            saved.values().removeIf(m -> !Files.exists(modsDir.resolve(m.fileName()))
                    && !Files.exists(modsDir.resolve(m.fileName() + DISABLED)));
            mods.putAll(saved);
        } catch (Exception e) {
            System.out.println("mods.json illisible : " + e.getMessage());
        }
    }

    private void save() throws IOException {
        Files.writeString(listFile, GSON.toJson(mods));
    }
}