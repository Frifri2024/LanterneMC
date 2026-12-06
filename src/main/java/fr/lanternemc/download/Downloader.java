package fr.lanternemc.download;

import fr.lanternemc.util.FileUtil;
import fr.lanternemc.util.Http;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Téléchargement parallèle (16 threads), vérification SHA-1 et 3 essais par fichier.
 * Un fichier déjà présent avec la bonne taille n'est pas retéléchargé.
 */
public class Downloader {

    private static final int THREADS = 16;
    private static final int RETRIES = 3;

    private final ProgressListener listener;

    public Downloader(ProgressListener listener) {
        this.listener = listener;
    }

    public static boolean isValid(DownloadTask task) {
        try {
            if (!Files.isRegularFile(task.target())) return false;
            if (task.size() > 0) return Files.size(task.target()) == task.size();
            if (task.sha1() != null) return FileUtil.sha1(task.target()).equalsIgnoreCase(task.sha1());
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Télécharge un fichier (s'il n'est pas déjà présent et valide). */
    public void download(DownloadTask task) throws IOException {
        if (isValid(task)) return;
        Files.createDirectories(task.target().getParent());
        Path tmp = task.target().resolveSibling(task.target().getFileName() + ".part");

        IOException last = null;
        for (int attempt = 1; attempt <= RETRIES; attempt++) {
            try {
                HttpResponse<Path> r = Http.send(Http.request(task.url()).GET().build(),
                        HttpResponse.BodyHandlers.ofFile(tmp));
                if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + " : " + task.url());
                if (task.sha1() != null && !FileUtil.sha1(tmp).equalsIgnoreCase(task.sha1())) {
                    throw new IOException("Fichier corrompu (SHA-1) : " + task.url());
                }
                Files.move(tmp, task.target(), StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (IOException e) {
                last = e;
                Files.deleteIfExists(tmp);
            }
        }
        throw last;
    }

    /** Télécharge une liste de fichiers en parallèle. */
    public void downloadAll(Collection<DownloadTask> tasks, String label) throws IOException {
        Map<Path, DownloadTask> unique = new LinkedHashMap<>();
        for (DownloadTask t : tasks) unique.putIfAbsent(t.target(), t);
        List<DownloadTask> todo = unique.values().stream().filter(t -> !isValid(t)).toList();

        if (todo.isEmpty()) {
            listener.progress(label + " (à jour)", 1, 1);
            return;
        }

        int total = todo.size();
        AtomicInteger done = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (DownloadTask t : todo) {
                futures.add(pool.submit(() -> {
                    download(t);
                    listener.progress(label, done.incrementAndGet(), total);
                    return null;
                }));
            }
            for (Future<?> f : futures) f.get();
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            throw cause instanceof IOException io ? io : new IOException(cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Téléchargement interrompu", e);
        } finally {
            pool.shutdownNow();
        }
    }
}