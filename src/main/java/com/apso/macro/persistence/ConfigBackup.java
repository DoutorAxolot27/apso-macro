package com.apso.macro.persistence;

import com.apso.macro.device.hid.LearnedMapping;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileFormatException;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Backup da configuração num .zip: todos os perfis, o mapa das teclas do MacroPad e qual perfil
 * estava ativo. Configurações da máquina (janela, tema, abrir com o Windows) não entram.
 *
 * <p>A leitura é feita só na memória (nada é extraído para o disco), com limites de tamanho, e
 * cada perfil passa pela mesma validação da importação de perfil.
 */
public final class ConfigBackup {

    public static final String FORMAT = "apso-macro-backup";
    public static final int SCHEMA_VERSION = 1;
    static final String MANIFEST = "apso-macro-backup.json";
    static final String MAPPING = "devices/mini6-mapping.json";
    static final long MAX_ZIP_BYTES = 8L * 1024 * 1024;
    static final int MAX_ENTRY_BYTES = ProfileCodec.MAX_BYTES;
    static final int MAX_ENTRIES = 300;

    /** O que um backup contém. mapping pode ser null. */
    public record Contents(List<Profile> profiles, LearnedMapping mapping, String activeProfileId,
                           String appVersion, List<String> problems) {
    }

    private ConfigBackup() {
    }

    public static void write(Path zip, List<Profile> profiles, LearnedMapping mapping, String activeProfileId,
                             String appVersion) throws IOException {
        Path tmp = zip.resolveSibling(zip.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(tmp); ZipOutputStream z = new ZipOutputStream(out)) {
            JsonObject manifest = new JsonObject();
            manifest.addProperty("format", FORMAT);
            manifest.addProperty("schemaVersion", SCHEMA_VERSION);
            manifest.addProperty("appVersion", appVersion);
            manifest.addProperty("activeProfileId", activeProfileId);
            put(z, MANIFEST, Json.GSON.toJson(manifest));
            for (Profile p : profiles) {
                put(z, "profiles/" + p.id() + ".json", ProfileCodec.encode(p));
            }
            if (mapping != null) {
                put(z, MAPPING, Json.GSON.toJson(mapping));
            }
        }
        Files.move(tmp, zip, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    private static void put(ZipOutputStream z, String name, String text) throws IOException {
        z.putNextEntry(new ZipEntry(name));
        z.write(text.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }

    /** Lê e valida. Não grava nada. Perfis inválidos ficam de fora e entram em problems. */
    public static Contents read(Path zip) throws IOException, ProfileFormatException {
        if (Files.size(zip) > MAX_ZIP_BYTES) {
            throw new ProfileFormatException("backup.tooLarge", null);
        }
        JsonObject manifest = null;
        LearnedMapping mapping = null;
        List<Profile> profiles = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        int entries = 0;
        try (InputStream in = Files.newInputStream(zip); ZipInputStream z = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (++entries > MAX_ENTRIES) {
                    throw new ProfileFormatException("backup.tooLarge", null);
                }
                String name = e.getName();
                if (e.isDirectory()) {
                    continue;
                }
                String text = readLimited(z);
                if (text == null) {
                    problems.add(name);
                    continue;
                }
                if (name.equals(MANIFEST)) {
                    try {
                        manifest = JsonParser.parseString(text).getAsJsonObject();
                    } catch (RuntimeException ex) {
                        throw new ProfileFormatException("backup.invalid", ex.getMessage());
                    }
                } else if (name.equals(MAPPING)) {
                    mapping = MappingStore.parse(text);
                    if (mapping == null) {
                        problems.add(name);
                    }
                } else if (name.startsWith("profiles/") && name.endsWith(".json") && name.indexOf('/', 9) < 0) {
                    try {
                        profiles.add(ProfileCodec.decode(text));
                    } catch (ProfileFormatException ex) {
                        problems.add(name);
                    }
                }
                // Qualquer outro arquivo é ignorado.
            }
        } catch (java.util.zip.ZipException ex) {
            throw new ProfileFormatException("backup.invalid", ex.getMessage());
        }
        if (manifest == null || !manifest.has("format") || !FORMAT.equals(str(manifest, "format"))) {
            throw new ProfileFormatException("backup.invalid", "manifest");
        }
        if (manifest.has("schemaVersion") && manifest.get("schemaVersion").getAsInt() > SCHEMA_VERSION) {
            throw new ProfileFormatException("backup.newer", null);
        }
        // Ids repetidos: fica o primeiro.
        List<Profile> unique = new ArrayList<>();
        for (Profile p : profiles) {
            if (unique.stream().noneMatch(u -> u.id().equals(p.id()))) {
                unique.add(p);
            }
        }
        if (unique.isEmpty() && mapping == null) {
            throw new ProfileFormatException("backup.empty", null);
        }
        return new Contents(List.copyOf(unique), mapping, str(manifest, "activeProfileId"),
                str(manifest, "appVersion"), List.copyOf(problems));
    }

    private static String str(JsonObject o, String key) {
        try {
            return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Lê a entrada atual; null se passar do limite. */
    private static String readLimited(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int n;
        while ((n = in.read(chunk)) > 0) {
            if (buf.size() + n > MAX_ENTRY_BYTES) {
                return null;
            }
            buf.write(chunk, 0, n);
        }
        return buf.toString(StandardCharsets.UTF_8);
    }
}
