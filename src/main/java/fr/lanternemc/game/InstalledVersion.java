package fr.lanternemc.game;

import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.util.List;

/**
 * Une version prête à être lancée.
 *
 * @param json       le JSON de la version
 * @param classpath  libraries + client.jar
 * @param assetIndex identifiant de l'index des assets
 */
public record InstalledVersion(String id, JsonObject json, List<Path> classpath, String assetIndex) {}