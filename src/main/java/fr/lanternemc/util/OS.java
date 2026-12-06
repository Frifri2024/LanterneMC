package fr.lanternemc.util;

/** Système d'exploitation courant, avec les noms utilisés par Mojang ("windows", "osx", "linux"). */
public enum OS {
    WINDOWS("windows"), OSX("osx"), LINUX("linux");

    private static final OS CURRENT = detect();

    public final String id;

    OS(String id) {
        this.id = id;
    }

    public static OS current() {
        return CURRENT;
    }

    public static boolean is64Bit() {
        return System.getProperty("os.arch").contains("64");
    }

    public static boolean isArm() {
        String arch = System.getProperty("os.arch").toLowerCase();
        return arch.contains("aarch64") || arch.contains("arm");
    }

    private static OS detect() {
        String name = System.getProperty("os.name").toLowerCase();
        if (name.contains("win")) return WINDOWS;
        if (name.contains("mac")) return OSX;
        return LINUX;
    }
}