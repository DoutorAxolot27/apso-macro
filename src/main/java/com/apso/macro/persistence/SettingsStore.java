package com.apso.macro.persistence;

import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

/** Lê e grava {@code settings.json}. Arquivo ausente ou inválido volta aos padrões sem travar. */
public final class SettingsStore {

    private static final Logger LOG = Logger.getLogger(SettingsStore.class.getName());

    private final Path file;

    public SettingsStore(Path file) {
        this.file = file;
    }

    public AppSettings load() {
        if (!Files.exists(file)) {
            return new AppSettings();
        }
        try {
            AppSettings s = Json.GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), AppSettings.class);
            return s == null ? new AppSettings() : s.sanitize();
        } catch (IOException | JsonParseException e) {
            LOG.warning("settings.json inválido, usando padrões: " + e.getMessage());
            return new AppSettings();
        }
    }

    public void save(AppSettings settings) throws IOException {
        AtomicFiles.writeString(file, Json.GSON.toJson(settings.sanitize()) + System.lineSeparator(), true);
    }
}
