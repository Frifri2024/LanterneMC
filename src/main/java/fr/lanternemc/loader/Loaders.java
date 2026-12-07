package fr.lanternemc.loader;

import fr.lanternemc.download.Downloader;
import fr.lanternemc.game.InstalledVersion;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Set;

/** Point d'entrée commun à tous les chargeurs de mods (Fabric, Forge, NeoForge). */
public final class Loaders {

    private Loaders() {}

    /** Versions de Minecraft compatibles avec ce loader. */
    public static Set<String> supportedGameVersions(ModLoader loader) throws IOException {
        return switch (loader) {
            case FABRIC -> FabricInstaller.supportedGameVersions();
            case FORGE, NEOFORGE -> ForgeInstaller.supportedGameVersions(loader);
            case VANILLA -> throw new IllegalArgumentException("Vanilla n'a pas de loader");
        };
    }

    /** Version du loader à utiliser pour cette version de Minecraft (stable/recommandée si possible). */
    public static String latestVersion(ModLoader loader, String gameVersion) throws IOException {
        return switch (loader) {
            case FABRIC -> FabricInstaller.latestLoader(gameVersion);
            case FORGE, NEOFORGE -> ForgeInstaller.latestVersion(loader, gameVersion);
            case VANILLA -> throw new IllegalArgumentException("Vanilla n'a pas de loader");
        };
    }

    /** Installe le loader et renvoie la version prête à lancer. java = Java du jeu (utilisé par Forge). */
    public static InstalledVersion install(ModLoader loader, String loaderVersion, InstalledVersion vanilla,
                                           Path java, Downloader downloader) throws IOException {
        return switch (loader) {
            case FABRIC -> new FabricInstaller(downloader).install(vanilla, loaderVersion);
            case FORGE, NEOFORGE -> new ForgeInstaller(downloader, loader).install(vanilla, loaderVersion, java);
            case VANILLA -> vanilla;
        };
    }
}