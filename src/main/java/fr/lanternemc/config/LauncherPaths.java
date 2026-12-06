package fr.lanternemc.config;

import java.nio.file.Path;

/**
 * Emplacement des fichiers du launcher (~/.lanternemc).
 *
 *   versions/ libraries/ assets/ runtimes/   partagés par toutes les instances
 *   instances/<nom>/                          une instance (instance.json + minecraft/)
 *   skin/skin.png                             le skin du joueur
 *   settings.json                             les réglages du launcher
 */
public final class LauncherPaths {

    public static final Path ROOT = Path.of(System.getProperty("user.home"), ".lanternemc");
    public static final Path VERSIONS = ROOT.resolve("versions");
    public static final Path LIBRARIES = ROOT.resolve("libraries");
    public static final Path ASSETS = ROOT.resolve("assets");
    public static final Path RUNTIMES = ROOT.resolve("runtimes");
    public static final Path INSTANCES = ROOT.resolve("instances");
    public static final Path SKIN_FILE = ROOT.resolve("skin").resolve("skin.png");
    public static final Path SETTINGS_FILE = ROOT.resolve("settings.json");

    private LauncherPaths() {}
}