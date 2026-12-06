package fr.lanternemc.download;

/** Reçoit l'avancement des téléchargements. */
@FunctionalInterface
public interface ProgressListener {

    void progress(String label, int done, int total);

    /** Affiche la progression dans la console, environ tous les 5 %. */
    ProgressListener CONSOLE = (label, done, total) -> {
        if (done == total || done % Math.max(1, total / 20) == 0) {
            System.out.println(label + " : " + done + "/" + total);
        }
    };
}