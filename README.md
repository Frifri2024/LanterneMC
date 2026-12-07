<p align="center">
  <img src="docs/banner.png" alt="LanterneMC" width="760">
</p>

<p align="center">
  Un launcher Minecraft Java libre, moderne et léger, écrit en Java.
</p>

<p align="center">
  <a href="https://github.com/Frifri2024/LanterneMC/releases/latest"><b>⬇ Télécharger pour Windows</b></a>
</p>

<p align="center">
  <img src="docs/screenshot.png" alt="Fenêtre principale de LanterneMC" width="860">
</p>

## Fonctionnalités

- **Interface moderne** : barre latérale avec toutes tes instances, grande bannière colorée pour l'instance choisie, fenêtres avec fond flouté et animations.
- **Toutes les versions** : releases, snapshots, bêta et alpha, de `rd-132211` jusqu'aux dernières. Tape la version directement dans la liste pour la trouver.
- **Fabric** en un clic : choisis « Fabric » à la création d'une instance, le reste est installé automatiquement.
- **Mods Modrinth** intégrés : recherche, pagination, installation en un clic avec les dépendances.
- **Instances séparées** : chaque instance a ses propres mondes, options, mods et resource packs. Versions, bibliothèques et assets sont partagés.
- **Java automatique** : le bon Java est téléchargé pour chaque version (8, 17, 21…). Rien à installer à la main.
- **Skins** : importe un `.png` ou récupère le skin d'un joueur existant. Il s'applique en jeu via un resource pack généré.
- **Discord Rich Presence** : tes amis voient le launcher et l'instance à laquelle tu joues.
- **Mode hors-ligne** : on joue avec le pseudo de son choix.
- **Téléchargements rapides** : en parallèle, vérifiés par SHA-1, avec reprise en cas d'erreur.
- **Mémoire réglable** pour chaque instance, et **fenêtre de logs** intégrée.

<p align="center">
  <img src="docs/new-instance.png" alt="Création d'une instance" width="860">
</p>

## Installation

1. Télécharge **`LanterneMC-Setup-x.y.z.exe`** dans les [Releases](https://github.com/Frifri2024/LanterneMC/releases/latest).
2. Lance-le et suis l'assistant. Pas besoin d'être administrateur.

Si Windows affiche « Windows a protégé votre ordinateur », clique sur **Informations complémentaires → Exécuter quand même** (l'installateur n'est pas signé).

Tes instances, mondes et skins sont rangés dans `%USERPROFILE%\.lanternemc` et sont conservés si tu désinstalles l'application.

## Compiler

Il faut **JDK 21+** et **Maven**.

```bash
mvn package
java -jar target/app/LanterneMC.jar
```

## Créer l'application et l'installateur (Windows)

```powershell
.\packaging\package.ps1      # dist\LanterneMC\LanterneMC.exe (Java embarqué)
.\packaging\installer.ps1    # dist\LanterneMC-Setup-x.y.z.exe (nécessite Inno Setup 6)
```

Inno Setup s'installe avec `winget install JRSoftware.InnoSetup`.

macOS / Linux :

```bash
./packaging/package.sh
```

## Structure

```
src/main/java/fr/lanternemc/
├── LanterneMC.java        Point d'entrée
├── auth/                  Comptes (hors-ligne)
├── config/                Chemins et paramètres
├── discord/               Discord Rich Presence
├── download/              Téléchargements parallèles et vérifiés
├── game/                  Manifest, installation, runtimes Java, lancement
├── instance/              Gestion des instances
├── loader/                Fabric
├── mods/                  Modrinth (recherche, installation, dépendances)
├── skin/                  Skins (rendu et resource pack)
├── ui/                    Interface Swing (FlatLaf) : fenêtres, composants, icônes
└── util/                  HTTP, Maven, OS, fichiers
packaging/                 Scripts de création de l'exe et de l'installateur
```

## Avertissement

LanterneMC n'est pas affilié à Mojang Studios ni à Microsoft. Minecraft est une marque de Mojang Synergies AB.
Tous les fichiers du jeu sont téléchargés directement depuis les serveurs officiels de Mojang, Fabric et Modrinth.
Le mode hors-ligne est prévu pour jouer en solo ou sur des serveurs qui l'autorisent : achetez le jeu pour soutenir ses développeurs.

## Licence

[MIT](LICENSE)