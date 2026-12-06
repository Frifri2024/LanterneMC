package fr.lanternemc.game;

/** Une version de Minecraft listée dans le manifest de Mojang. */
public record Version(String id, String type, String url, String sha1) {

    public boolean isRelease() {
        return type.equals("release");
    }

    public boolean isSnapshot() {
        return type.equals("snapshot");
    }

    /** old_alpha ou old_beta. */
    public boolean isOld() {
        return type.startsWith("old_");
    }

    @Override
    public String toString() {
        return isRelease() ? id : id + "  (" + type + ")";
    }
}