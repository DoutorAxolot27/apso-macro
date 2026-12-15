package com.apso.macro.persistence;

import com.apso.macro.device.hid.LearnedMapping;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;

/** Lê e grava devices/mini6-mapping.json (escrita atômica, com .bak). */
public final class MappingStore {

    private static final Logger LOG = Logger.getLogger(MappingStore.class.getName());
    private static final long MAX_BYTES = 64 * 1024;

    private final Path file;

    public MappingStore(AppPaths paths) {
        this.file = paths.devicesDir().resolve("mini6-mapping.json");
    }

    public Path file() {
        return file;
    }

    /** O mapa salvo, ou null se não existir ou estiver inválido. */
    public LearnedMapping load() {
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            if (Files.size(file) > MAX_BYTES) {
                LOG.warning("Mapa do MacroPad grande demais; ignorado.");
                return null;
            }
            LearnedMapping m = parse(Files.readString(file, StandardCharsets.UTF_8));
            if (m == null) {
                LOG.warning("Mapa do MacroPad com formato desconhecido; ignorado.");
            }
            return m;
        } catch (IOException | JsonParseException e) {
            LOG.warning("Não foi possível ler o mapa do MacroPad: " + e.getMessage());
            return null;
        }
    }

    /** Converte e confere o texto de um mapa; null se o formato não for o conhecido. */
    public static LearnedMapping parse(String text) {
        if (text == null || text.length() > MAX_BYTES) {
            return null;
        }
        try {
            LearnedMapping m = Json.GSON.fromJson(text, LearnedMapping.class);
            if (m == null || m.schemaVersion != LearnedMapping.SCHEMA_VERSION || m.controls == null) {
                return null;
            }
            m.controls.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null
                    || e.getValue().length() > 200);
            return m;
        } catch (JsonParseException | IllegalStateException e) {
            return null;
        }
    }

    public void save(LearnedMapping mapping) throws IOException {
        AtomicFiles.writeString(file, Json.GSON.toJson(mapping), true);
    }
}
