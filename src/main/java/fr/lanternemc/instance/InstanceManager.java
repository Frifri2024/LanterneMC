package fr.lanternemc.instance;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.util.FileUtil;
import fr.lanternemc.loader.ModLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Crée, liste, enregistre et supprime les instances. */
public final class InstanceManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "instance.json";

    private InstanceManager() {}

    /** Toutes les instances, la dernière jouée en premier. */
    public static List<Instance> list() {
        List<Instance> result = new ArrayList<>();
        if (!Files.isDirectory(LauncherPaths.INSTANCES)) return result;
        try (Stream<Path> dirs = Files.list(LauncherPaths.INSTANCES)) {
            for (Path dir : dirs.toList()) {
                Path json = dir.resolve(FILE_NAME);
                if (!Files.exists(json)) continue;
                try {
                    Instance instance = GSON.fromJson(Files.readString(json), Instance.class);
                    instance.dir = dir;
                    if (instance.coverSeed == null) {   // anciennes instances : on garde la bannière actuelle
                        instance.coverSeed = instance.name;
                        save(instance);
                    }
                    result.add(instance);
                } catch (Exception e) {
                    System.out.println("Instance illisible ignorée : " + dir.getFileName());
                }
            }
        } catch (IOException e) {
            System.out.println("Impossible de lire les instances : " + e.getMessage());
        }
        result.sort(Comparator.comparingLong((Instance i) -> i.lastPlayed).reversed()
                .thenComparing(i -> i.name.toLowerCase()));
        return result;
    }

    public static Instance create(String name, String versionId, ModLoader loader, int ramMb) throws IOException {
        Instance instance = new Instance();
        instance.name = name;
        instance.coverSeed = name;
        instance.versionId = versionId;
        instance.loader = loader;
        instance.ramMb = ramMb;
        instance.createdAt = System.currentTimeMillis();
        instance.dir = uniqueFolder(name);
        Files.createDirectories(instance.gameDir());
        save(instance);
        return instance;
    }

    public static void save(Instance instance) throws IOException {
        Files.writeString(instance.dir().resolve(FILE_NAME), GSON.toJson(instance));
    }

    /** Supprime l'instance et tous ses fichiers (mondes compris). */
    public static void delete(Instance instance) throws IOException {
        FileUtil.deleteRecursively(instance.dir());
    }

    /** Nom de dossier sans caractères spéciaux et pas encore utilisé ("Survie", "Survie-2"…). */
    private static Path uniqueFolder(String name) throws IOException {
        String base = name.replaceAll("[^A-Za-z0-9 _.-]", "").trim();
        if (base.isEmpty()) base = "instance";
        Files.createDirectories(LauncherPaths.INSTANCES);
        Path dir = LauncherPaths.INSTANCES.resolve(base);
        for (int n = 2; Files.exists(dir); n++) dir = LauncherPaths.INSTANCES.resolve(base + "-" + n);
        return dir;
    }
}