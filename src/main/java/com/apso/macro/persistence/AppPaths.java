package com.apso.macro.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Pastas de dados. Configurações gerais, perfis e dados de dispositivo ficam separados.
 * <pre>
 * &lt;raiz&gt;/settings.json
 * &lt;raiz&gt;/profiles/&lt;id&gt;.json   (+ .bak)
 * &lt;raiz&gt;/devices/
 * &lt;raiz&gt;/deleted/               perfis excluídos (recuperáveis)
 * &lt;raiz&gt;/logs/
 * </pre>
 */
public record AppPaths(Path root) {

    public AppPaths {
        root = root.toAbsolutePath().normalize();
    }

    public Path settingsFile() {
        return root.resolve("settings.json");
    }

    public Path profilesDir() {
        return root.resolve("profiles");
    }

    public Path devicesDir() {
        return root.resolve("devices");
    }

    public Path deletedDir() {
        return root.resolve("deleted");
    }

    public Path logsDir() {
        return root.resolve("logs");
    }

    public AppPaths ensureDirectories() throws IOException {
        Files.createDirectories(profilesDir());
        Files.createDirectories(devicesDir());
        Files.createDirectories(deletedDir());
        Files.createDirectories(logsDir());
        return this;
    }
}
