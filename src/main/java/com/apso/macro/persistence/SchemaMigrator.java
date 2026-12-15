package com.apso.macro.persistence;

import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileFormatException;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * Converte perfis antigos para o esquema atual. Hoje só existe a versão 1; quando surgir a 2,
 * adicione um passo {@code if (version == 1) { ...; version = 2; }} aqui.
 */
public final class SchemaMigrator {

    private SchemaMigrator() {
    }

    public static JsonObject migrateProfile(JsonObject json) throws ProfileFormatException {
        JsonElement v = json.get("schemaVersion");
        if (v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isNumber()) {
            throw new ProfileFormatException("validation.schema.missing", null);
        }
        int version;
        try {
            version = v.getAsInt();
        } catch (NumberFormatException e) {
            throw new ProfileFormatException("validation.schema.missing", null);
        }
        if (version > Profile.SCHEMA_VERSION) {
            throw new ProfileFormatException("validation.schema.newer", String.valueOf(version));
        }
        if (version < 1) {
            throw new ProfileFormatException("validation.schema.unsupported", String.valueOf(version));
        }
        // Passos de migração futuros entram aqui.
        json.add("schemaVersion", new JsonPrimitive(Profile.SCHEMA_VERSION));
        return json;
    }
}
