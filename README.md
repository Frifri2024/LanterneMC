<p align="center">
  <img src="docs/banner.png" alt="LanterneMC" width="720">
</p>

<p align="center">
  Un launcher Minecraft Java libre et léger, écrit en Java.
</p>

<p align="center">
  <img src="docs/screenshot.png" alt="Capture d'écran" width="820">
</p>

## Fonctionnalités

- **Toutes les versions** : releases, snapshots, bêta et alpha, de `rd-132211` jusqu'aux dernières.
- **Instances séparées** : chaque instance a ses propres mondes, options, mods et resource packs. Les versions, bibliothèques et assets sont partagés.
- **Java automatique** : le bon runtime Java Mojang est téléchargé pour chaque version (8, 17, 21…). Rien à installer à la main.
- **Skins** : import d'un `.png` ou récupération du skin d'un joueur existant, appliqué en jeu via un resource pack généré.
- **Mode hors-ligne** : on joue avec le pseudo de son choix.
- **Téléchargements rapides** : en parallèle, vérifiés par SHA-1, avec nouvel essai en cas d'erreur.
- **Mémoire réglable** pour chaque instance.
- **Fenêtre de logs** intégrée.

## Compiler

Il faut **JDK 21+** et **Maven**.

```bash
mvn package
java -jar target/app/LanterneMC.jar
```

## Créer un exécutable (Java embarqué)

Windows (génère `dist\LanterneMC\LanterneMC.exe`) :

```powershell
.\packaging\package.ps1
```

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
├── download/              Téléchargements parallèles et vérifiés
├── game/                  Manifest, installation, runtimes Java, lancement
├── instance/              Gestion des instances
├── skin/                  Skins (rendu et resource pack)
├── ui/                    Interface Swing (FlatLaf)
└── util/                  HTTP, OS, fichiers
```

Les données sont stockées dans `~/.lanternemc/`.

## Avertissement

LanterneMC n'est pas affilié à Mojang Studios ni à Microsoft. Minecraft est une marque de Mojang Synergies AB.
Tous les fichiers du jeu sont téléchargés directement depuis les serveurs officiels de Mojang.
Le mode hors-ligne est prévu pour jouer en solo ou sur des serveurs qui l'autorisent : achetez le jeu pour soutenir ses développeurs.

## Licence

[MIT](LICENSE)