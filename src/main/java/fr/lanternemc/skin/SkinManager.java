package fr.lanternemc.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.game.InstalledVersion;
import fr.lanternemc.util.FileUtil;
import fr.lanternemc.util.Http;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Skin du joueur hors-ligne.
 * Un pack de ressources remplace les skins par défaut (Steve, Alex…) par le tien,
 * et il est activé automatiquement dans le options.txt de l'instance.
 * Seul le joueur voit ce skin.
 */
public final class SkinManager {

    private static final Path SKIN_FILE = LauncherPaths.SKIN_FILE;
    private static final String PACK_NAME = "LanterneMCSkin";
    private static final String[] DEFAULT_SKINS = {"steve", "alex", "ari", "efe", "kai", "makena", "noor", "sunny", "zuri"};

    private SkinManager() {}

    // ------------------------------------------------------------ Fichier skin

    public static BufferedImage load() {
        try {
            return Files.exists(SKIN_FILE) ? ImageIO.read(SKIN_FILE.toFile()) : null;
        } catch (IOException e) {
            return null;
        }
    }

    public static void importFile(File file) throws IOException {
        save(ImageIO.read(file));
    }

    /** Copie le skin d'un joueur premium à partir de son pseudo. */
    public static void importFromPlayer(String name) throws IOException {
        JsonObject user = Http.getJsonOrNull("https://api.mojang.com/users/profiles/minecraft/"
                + URLEncoder.encode(name, StandardCharsets.UTF_8));
        if (user == null || !user.has("id")) throw new IOException("Aucun joueur premium ne s'appelle « " + name + " »");

        JsonObject profile = Http.getJsonOrNull("https://sessionserver.mojang.com/session/minecraft/profile/"
                + user.get("id").getAsString());
        if (profile == null) throw new IOException("Profil introuvable");

        String base64 = profile.getAsJsonArray("properties").get(0).getAsJsonObject().get("value").getAsString();
        JsonObject textures = JsonParser.parseString(new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("textures");
        if (!textures.has("SKIN")) throw new IOException("Ce joueur utilise un skin par défaut");

        String url = textures.getAsJsonObject("SKIN").get("url").getAsString().replace("http://", "https://");
        save(ImageIO.read(new ByteArrayInputStream(Http.getBytes(url))));
    }

    public static void remove() throws IOException {
        Files.deleteIfExists(SKIN_FILE);
    }

    private static void save(BufferedImage img) throws IOException {
        if (img == null || img.getWidth() != 64 || (img.getHeight() != 64 && img.getHeight() != 32)) {
            throw new IOException("Le skin doit être une image PNG de 64×64 pixels (ou 64×32)");
        }
        Files.createDirectories(SKIN_FILE.getParent());
        ImageIO.write(img, "png", SKIN_FILE.toFile());
    }

    // ------------------------------------------------------------ Pack de ressources

    /** À appeler juste avant le lancement. */
    public static void applyToGame(InstalledVersion version, Path gameDir) throws IOException {
        Path packDir = gameDir.resolve("resourcepacks").resolve(PACK_NAME);
        FileUtil.deleteRecursively(packDir);
        if (!Files.exists(SKIN_FILE)) return;

        Path entity = packDir.resolve("assets/minecraft/textures/entity");
        List<Path> targets = new ArrayList<>();
        targets.add(entity.resolve("steve.png"));            // 1.6 à 1.19.2
        targets.add(entity.resolve("alex.png"));             // 1.8 à 1.19.2
        for (String name : DEFAULT_SKINS) {                  // 1.19.3+
            targets.add(entity.resolve("player/wide/" + name + ".png"));
            targets.add(entity.resolve("player/slim/" + name + ".png"));
        }
        for (Path target : targets) {
            Files.createDirectories(target.getParent());
            Files.copy(SKIN_FILE, target);
        }

        Path clientJar = LauncherPaths.VERSIONS.resolve(version.id()).resolve(version.id() + ".jar");
        PackFormat format = packFormat(clientJar, version.id());
        Files.writeString(packDir.resolve("pack.mcmeta"), format.mcmeta());
        Files.copy(SKIN_FILE, packDir.resolve("pack.png"));

        boolean modern = version.json().has("arguments");   // 1.13+ : "file/<nom>"
        String packId = modern ? "file/" + PACK_NAME : PACK_NAME;
        enableInOptions(gameDir.resolve("options.txt"), packId, modern, !format.known());
    }

    /**
     * Format du pack. known = on est sûr qu'il correspond au jeu.
     * Important : un pack compatible ne doit PAS être dans incompatibleResourcePacks,
     * sinon certaines versions (1.14, 1.15…) le désactivent.
     */
    private record PackFormat(int format, boolean newStyle, boolean known) {
        String mcmeta() {
            JsonObject pack = new JsonObject();
            pack.addProperty("pack_format", format);
            if (newStyle) {
                pack.addProperty("min_format", format);
                pack.addProperty("max_format", format);
            }
            pack.addProperty("description", "Skin LanterneMC");
            JsonObject root = new JsonObject();
            root.add("pack", pack);
            return root.toString();
        }
    }

    /** Lu dans version.json du client.jar (1.14+), sinon déduit du numéro de version (1.6 à 1.13). */
    private static PackFormat packFormat(Path clientJar, String versionId) {
        int format = 3;
        boolean newStyle = false;
        boolean found = false;
        try (ZipFile zip = new ZipFile(clientJar.toFile())) {
            ZipEntry entry = zip.getEntry("version.json");
            if (entry != null) {
                try (InputStream in = zip.getInputStream(entry)) {
                    JsonElement pv = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                            .getAsJsonObject().get("pack_version");
                    if (pv.isJsonPrimitive()) {
                        format = pv.getAsInt();
                    } else if (pv.getAsJsonObject().has("resource")) {
                        format = pv.getAsJsonObject().get("resource").getAsInt();
                    } else if (pv.getAsJsonObject().has("resource_major")) {
                        format = pv.getAsJsonObject().get("resource_major").getAsInt();
                        newStyle = true;
                    }
                    found = true;
                }
            }
        } catch (Exception ignored) {
        }

        if (found) return new PackFormat(format, newStyle, true);

        // Anciennes versions sans version.json : 1.6-1.8 → 1, 1.9-1.10 → 2, 1.11-1.12 → 3, 1.13 → 4
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^1\\.(\\d+)").matcher(versionId);
        if (m.find()) {
            int minor = Integer.parseInt(m.group(1));
            int guess = minor <= 8 ? 1 : minor <= 10 ? 2 : minor <= 12 ? 3 : 4;
            return new PackFormat(guess, false, true);
        }
        return new PackFormat(3, false, false);   // snapshot inconnu : on force l'activation
    }

    private static void enableInOptions(Path options, String packId, boolean withVanilla, boolean forceIncompatible)
            throws IOException {
        List<String> lines = Files.exists(options) ? new ArrayList<>(Files.readAllLines(options)) : new ArrayList<>();
        addToList(lines, "resourcePacks", packId, withVanilla);
        if (forceIncompatible) {
            addToList(lines, "incompatibleResourcePacks", packId, false);   // accepté même si le format diffère
        } else {
            removeFromList(lines, "incompatibleResourcePacks", packId);
        }
        Files.write(options, lines);
    }

    private static void removeFromList(List<String> lines, String key, String packId) {
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).startsWith(key + ":")) continue;
            try {
                JsonArray list = JsonParser.parseString(lines.get(i).substring(key.length() + 1)).getAsJsonArray();
                list.remove(new JsonPrimitive(packId));
                lines.set(i, key + ":" + list);
            } catch (Exception ignored) {
            }
        }
    }

    /** Ajoute le pack à la fin de la liste (= priorité la plus haute). */
    private static void addToList(List<String> lines, String key, String packId, boolean withVanilla) {
        JsonPrimitive pack = new JsonPrimitive(packId);
        for (int i = 0; i < lines.size(); i++) {
            if (!lines.get(i).startsWith(key + ":")) continue;
            JsonArray list;
            try {
                list = JsonParser.parseString(lines.get(i).substring(key.length() + 1)).getAsJsonArray();
            } catch (Exception e) {
                list = new JsonArray();
            }
            list.remove(pack);
            list.add(pack);
            lines.set(i, key + ":" + list);
            return;
        }
        JsonArray list = new JsonArray();
        if (withVanilla) list.add("vanilla");
        list.add(pack);
        lines.add(key + ":" + list);
    }
}