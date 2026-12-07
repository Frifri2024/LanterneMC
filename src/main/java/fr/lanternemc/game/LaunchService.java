package fr.lanternemc.game;

import fr.lanternemc.auth.Account;
import fr.lanternemc.download.Downloader;
import fr.lanternemc.download.ProgressListener;
import fr.lanternemc.instance.Instance;
import fr.lanternemc.instance.InstanceManager;
import fr.lanternemc.loader.Loaders;
import fr.lanternemc.loader.ModLoader;
import fr.lanternemc.skin.SkinManager;

import java.io.IOException;
import java.nio.file.Path;

/** Enchaîne tout le lancement d'une instance : installation, Java, skin, démarrage. */
public class LaunchService {

    private final Downloader downloader;

    public LaunchService(ProgressListener listener) {
        this.downloader = new Downloader(listener);
    }

    public Process launch(Instance instance, Version version, Account account) throws IOException {
        Path gameDir = instance.gameDir();
        InstalledVersion installed = new GameInstaller(downloader).install(version, gameDir);

        // Java du jeu (Forge en a aussi besoin pour son installateur)
        Path java = new JavaRuntimeManager(downloader).getJava(installed.json());

        ModLoader loader = instance.loader == null ? ModLoader.VANILLA : instance.loader;
        if (loader != ModLoader.VANILLA) {
            if (instance.loaderVersion == null) {   // on fixe la version du loader au premier lancement
                instance.loaderVersion = Loaders.latestVersion(loader, version.id());
                InstanceManager.save(instance);
            }
            installed = Loaders.install(loader, instance.loaderVersion, installed, java, downloader);
        }

        SkinManager.applyToGame(installed, gameDir);
        return GameLauncher.launch(installed, account, instance.ramMb, java, gameDir);
    }
}