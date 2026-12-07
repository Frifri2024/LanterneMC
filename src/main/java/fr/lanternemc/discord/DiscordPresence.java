package fr.lanternemc.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.lanternemc.util.OS;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Statut Discord ("Rich Presence") sans bibliothèque externe :
 * on parle directement au client Discord via son canal local (IPC).
 * Si Discord n'est pas lancé, rien ne se passe.
 */
public final class DiscordPresence {

    /** Application ID copié depuis https://discord.com/developers/applications */
    private static final String CLIENT_ID = "1579283583389007988";
    private static final String LOGO = "https://raw.githubusercontent.com/Frifri2024/LanterneMC/main/docs/logo.png";
    private static final String GITHUB = "https://github.com/Frifri2024/LanterneMC";
    /** Signature affichée dans le statut. */
    private static final String AUTHOR = "By Frifri";

    private static final int OP_HANDSHAKE = 0;
    private static final int OP_FRAME = 1;

    /** Un seul thread : les appels à Discord ne bloquent jamais l'interface. */
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "discord-presence");
        t.setDaemon(true);
        return t;
    });

    private static Pipe pipe;

    private DiscordPresence() {}

    /** Statut affiché quand on est dans le launcher. */
    public static void showLauncher() {
        update("Dans le launcher", AUTHOR, null);
    }

    /** Statut affiché pendant une partie. */
    public static void showPlaying(String instanceName, String versionId) {
        update("Joue à " + instanceName, "Minecraft " + versionId + " · " + AUTHOR, System.currentTimeMillis() / 1000);
    }

    private static void update(String details, String state, Long startSeconds) {
        System.out.println("Discord : envoi du statut \"" + details + "\"");
        EXECUTOR.execute(() -> {
            JsonObject activity = new JsonObject();
            activity.addProperty("details", details);
            if (state != null) activity.addProperty("state", state);
            if (startSeconds != null) {
                JsonObject timestamps = new JsonObject();
                timestamps.addProperty("start", startSeconds);
                activity.add("timestamps", timestamps);
            }
            JsonObject assets = new JsonObject();
            assets.addProperty("large_image", LOGO);
            assets.addProperty("large_text", "LanterneMC · " + AUTHOR);
            activity.add("assets", assets);
            JsonObject button = new JsonObject();
            button.addProperty("label", "LanterneMC sur GitHub");
            button.addProperty("url", GITHUB);
            JsonArray buttons = new JsonArray();
            buttons.add(button);
            activity.add("buttons", buttons);

            JsonObject args = new JsonObject();
            args.addProperty("pid", ProcessHandle.current().pid());
            args.add("activity", activity);
            JsonObject payload = new JsonObject();
            payload.addProperty("cmd", "SET_ACTIVITY");
            payload.add("args", args);
            payload.addProperty("nonce", UUID.randomUUID().toString());

            // Un essai, puis une reconnexion si Discord a été relancé entre-temps
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    if (pipe == null) pipe = connect();
                    if (pipe == null) {
                        System.out.println("Discord : application Discord introuvable (pas lancée ?)");
                        return;
                    }
                    pipe.send(OP_FRAME, payload.toString());
                    String response = pipe.receive();
                    System.out.println(response.contains("\"ERROR\"")
                            ? "Discord : erreur " + response
                            : "Discord : statut mis à jour (" + details + ")");
                    return;
                } catch (IOException e) {
                    System.out.println("Discord : connexion perdue (" + e.getMessage() + ")");
                    close();
                }
            }
        });
    }

    // ------------------------------------------------------------ Connexion

    private static Pipe connect() {
        for (int i = 0; i < 10; i++) {
            try {
                Pipe p = OS.current() == OS.WINDOWS ? new WindowsPipe(i) : UnixPipe.open(i);
                if (p == null) continue;
                JsonObject hello = new JsonObject();
                hello.addProperty("v", 1);
                hello.addProperty("client_id", CLIENT_ID);
                p.send(OP_HANDSHAKE, hello.toString());
                p.receive();   // READY
                System.out.println("Discord : connecté (discord-ipc-" + i + ")");
                return p;
            } catch (IOException e) {
                if (i == 0) System.out.println("Discord : discord-ipc-0 indisponible (" + e.getMessage() + ")");
            }
        }
        return null;
    }

    private static void close() {
        if (pipe != null) {
            try {
                pipe.close();
            } catch (IOException ignored) {
            }
        }
        pipe = null;
    }

    /** Trame IPC : opcode (int32 little-endian) + longueur (int32 LE) + JSON UTF-8. */
    private abstract static class Pipe {

        abstract void write(byte[] data) throws IOException;

        abstract void readFully(byte[] data) throws IOException;

        abstract void close() throws IOException;

        void send(int op, String json) throws IOException {
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            ByteBuffer frame = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
            frame.putInt(op).putInt(body.length).put(body);
            write(frame.array());
        }

        String receive() throws IOException {
            byte[] header = new byte[8];
            readFully(header);
            int length = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).getInt(4);
            byte[] body = new byte[length];
            readFully(body);
            return new String(body, StandardCharsets.UTF_8);
        }
    }

    /** Windows : tube nommé \\.\pipe\discord-ipc-N */
    private static final class WindowsPipe extends Pipe {

        private final RandomAccessFile file;

        WindowsPipe(int index) throws IOException {
            file = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + index, "rw");
        }

        @Override
        void write(byte[] data) throws IOException {
            file.write(data);
        }

        @Override
        void readFully(byte[] data) throws IOException {
            file.readFully(data);
        }

        @Override
        void close() throws IOException {
            file.close();
        }
    }

    /** macOS / Linux : socket Unix discord-ipc-N dans le dossier temporaire. */
    private static final class UnixPipe extends Pipe {

        private final SocketChannel channel;

        private UnixPipe(SocketChannel channel) {
            this.channel = channel;
        }

        static UnixPipe open(int index) throws IOException {
            List<Path> dirs = new ArrayList<>();
            for (String env : new String[]{"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
                String value = System.getenv(env);
                if (value != null) dirs.add(Path.of(value));
            }
            dirs.add(Path.of("/tmp"));

            for (Path dir : dirs) {
                // Discord classique, Flatpak et Snap
                for (String sub : new String[]{"", "app/com.discordapp.Discord/", "snap.discord/"}) {
                    Path socket = dir.resolve(sub + "discord-ipc-" + index);
                    if (!Files.exists(socket)) continue;
                    SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
                    try {
                        channel.connect(UnixDomainSocketAddress.of(socket));
                        return new UnixPipe(channel);
                    } catch (IOException e) {
                        channel.close();
                    }
                }
            }
            return null;
        }

        @Override
        void write(byte[] data) throws IOException {
            ByteBuffer buffer = ByteBuffer.wrap(data);
            while (buffer.hasRemaining()) channel.write(buffer);
        }

        @Override
        void readFully(byte[] data) throws IOException {
            ByteBuffer buffer = ByteBuffer.wrap(data);
            while (buffer.hasRemaining()) {
                if (channel.read(buffer) < 0) throw new IOException("Discord a fermé la connexion");
            }
        }

        @Override
        void close() throws IOException {
            channel.close();
        }
    }
}