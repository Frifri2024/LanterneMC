package fr.lanternemc.game;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.lanternemc.LanterneMC;
import fr.lanternemc.auth.Account;
import fr.lanternemc.config.LauncherPaths;
import fr.lanternemc.util.OS;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Construit la ligne de commande "java [args JVM] mainClass [args jeu]" et démarre le jeu. */
public final class GameLauncher {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");

    private GameLauncher() {}

    public static Process launch(InstalledVersion version, Account account, int ramMb, Path java, Path gameDir)
            throws IOException {
        JsonObject json = version.json();
        Path nativesDir = GameInstaller.nativesDir(version.id());
        Files.createDirectories(nativesDir);
        Files.createDirectories(gameDir);

        String classpath = String.join(File.pathSeparator,
                version.classpath().stream().map(p -> p.toAbsolutePath().toString()).toList());

        Path gameAssets = LauncherPaths.ASSETS.resolve("virtual").resolve(version.assetIndex());
        if (!Files.exists(gameAssets)) gameAssets = LauncherPaths.ASSETS;

        Map<String, String> vars = new HashMap<>();
        vars.put("auth_player_name", account.username());
        vars.put("auth_uuid", account.uuid());
        vars.put("auth_access_token", account.accessToken());
        vars.put("auth_session", "token:" + account.accessToken() + ":" + account.uuid());
        vars.put("auth_xuid", "0");
        vars.put("clientid", "0");
        vars.put("user_type", account.userType());
        vars.put("user_properties", "{}");
        vars.put("version_name", version.id());
        vars.put("version_type", json.get("type").getAsString());
        vars.put("game_directory", gameDir.toAbsolutePath().toString());
        vars.put("assets_root", LauncherPaths.ASSETS.toAbsolutePath().toString());
        vars.put("game_assets", gameAssets.toAbsolutePath().toString());
        vars.put("assets_index_name", version.assetIndex());
        vars.put("natives_directory", nativesDir.toAbsolutePath().toString());
        vars.put("library_directory", LauncherPaths.LIBRARIES.toAbsolutePath().toString());
        vars.put("classpath_separator", File.pathSeparator);
        vars.put("classpath", classpath);
        vars.put("launcher_name", LanterneMC.NAME);
        vars.put("launcher_version", LanterneMC.VERSION);

        Map<String, Boolean> features = Map.of();
        JsonObject arguments = json.has("arguments") ? json.getAsJsonObject("arguments") : null;

        List<String> cmd = new ArrayList<>();
        cmd.add(java.toAbsolutePath().toString());
        cmd.add("-Xmx" + ramMb + "M");

        // Arguments JVM : fournis par le JSON (1.13+) ou valeurs par défaut (≤ 1.12)
        if (arguments != null && arguments.has("jvm")) {
            cmd.addAll(resolveArgs(arguments.getAsJsonArray("jvm"), features, vars));
        } else {
            if (OS.current() == OS.OSX) cmd.add("-XstartOnFirstThread");
            cmd.add("-Djava.library.path=" + nativesDir.toAbsolutePath());
            cmd.add("-cp");
            cmd.add(classpath);
        }

        // Config de logs officielle (correctif Log4Shell)
        if (json.has("logging")) {
            JsonObject c = json.getAsJsonObject("logging").getAsJsonObject("client");
            Path config = GameInstaller.logConfigPath(c.getAsJsonObject("file").get("id").getAsString());
            cmd.add(c.get("argument").getAsString().replace("${path}", config.toAbsolutePath().toString()));
        }

        cmd.add(json.get("mainClass").getAsString());

        // Arguments du jeu : liste (1.13+) ou chaîne unique (≤ 1.12)
        if (arguments != null && arguments.has("game")) {
            cmd.addAll(resolveArgs(arguments.getAsJsonArray("game"), features, vars));
        } else if (json.has("minecraftArguments")) {
            for (String arg : json.get("minecraftArguments").getAsString().split(" ")) cmd.add(replace(arg, vars));
        }

        System.out.println("Lancement de Minecraft " + version.id() + " (" + account.username() + ")");
        Process process = new ProcessBuilder(cmd)
                .directory(gameDir.toFile())
                .redirectErrorStream(true)
                .start();
        pipeOutput(process);
        return process;
    }

    /** Affiche les logs du jeu (dans la console, donc dans la fenêtre Logs). */
    private static void pipeOutput(Process process) {
        Thread reader = new Thread(() -> {
            try (BufferedReader in = process.inputReader()) {
                String line;
                while ((line = in.readLine()) != null) System.out.println(line);
            } catch (IOException ignored) {
            }
        }, "game-output");
        reader.setDaemon(true);
        reader.start();
    }

    /** Un argument est une chaîne, ou {"rules": [...], "value": "x" | ["x", "y"]}. */
    private static List<String> resolveArgs(JsonArray args, Map<String, Boolean> features, Map<String, String> vars) {
        List<String> out = new ArrayList<>();
        for (JsonElement e : args) {
            if (e.isJsonPrimitive()) {
                out.add(replace(e.getAsString(), vars));
                continue;
            }
            JsonObject o = e.getAsJsonObject();
            if (!Rules.isAllowed(o.getAsJsonArray("rules"), features)) continue;
            JsonElement value = o.get("value");
            if (value.isJsonArray()) {
                for (JsonElement v : value.getAsJsonArray()) out.add(replace(v.getAsString(), vars));
            } else {
                out.add(replace(value.getAsString(), vars));
            }
        }
        return out;
    }

    /** Remplace chaque ${clé} par sa valeur. */
    private static String replace(String s, Map<String, String> vars) {
        Matcher m = PLACEHOLDER.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(vars.getOrDefault(m.group(1), m.group(0))));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}