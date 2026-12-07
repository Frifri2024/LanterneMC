package fr.lanternemc.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import fr.lanternemc.LanterneMC;

/** Requêtes HTTP simples (un seul HttpClient partagé par tout le launcher). */
public final class Http {

    /** Modrinth demande un User-Agent qui identifie le projet. */
    private static final String USER_AGENT =
            "LanterneMC/" + LanterneMC.VERSION + " (github.com/Frifri2024/LanterneMC)";

    public static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private Http() {}

    public static HttpRequest.Builder request(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .timeout(Duration.ofMinutes(5));
    }

    public static <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) throws IOException {
        try {
            return CLIENT.send(request, handler);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Requête interrompue", e);
        }
    }

    /** GET qui doit réussir (code 200), sinon IOException. */
    public static String getString(String url) throws IOException {
        HttpResponse<String> r = send(request(url).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + " : " + url);
        return r.body();
    }

    public static JsonObject getJson(String url) throws IOException {
        return JsonParser.parseString(getString(url)).getAsJsonObject();
    }

    /** GET JSON qui renvoie null si la ressource n'existe pas (code autre que 200). */
    public static JsonObject getJsonOrNull(String url) throws IOException {
        HttpResponse<String> r = send(request(url).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200 || r.body().isBlank()) return null;
        return JsonParser.parseString(r.body()).getAsJsonObject();
    }

    /** POST d'un JSON, renvoie la réponse (doit être 200). */
    public static String postJson(String url, String json) throws IOException {
        HttpResponse<String> r = send(request(url).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + " : " + url);
        return r.body();
    }

    public static byte[] getBytes(String url) throws IOException {
        HttpResponse<byte[]> r = send(request(url).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + " : " + url);
        return r.body();
    }
}