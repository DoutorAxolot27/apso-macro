package com.apso.macro.platform;

import java.util.Locale;

/** Detecção simples do sistema operacional. */
public final class OsInfo {

    public enum Os { WINDOWS, MAC, LINUX, OTHER }

    private static final Os CURRENT = detect(System.getProperty("os.name", ""));

    private OsInfo() {
    }

    static Os detect(String osName) {
        String n = osName.toLowerCase(Locale.ROOT);
        if (n.contains("win")) {
            return Os.WINDOWS;
        }
        if (n.contains("mac") || n.contains("darwin")) {
            return Os.MAC;
        }
        if (n.contains("nux") || n.contains("nix")) {
            return Os.LINUX;
        }
        return Os.OTHER;
    }

    public static Os current() {
        return CURRENT;
    }

    public static boolean isWindows() {
        return CURRENT == Os.WINDOWS;
    }
}
