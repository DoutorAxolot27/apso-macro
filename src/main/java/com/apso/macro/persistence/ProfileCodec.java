package com.apso.macro.persistence;

import com.apso.macro.action.ValidationIssue;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileFormatException;
import com.apso.macro.profile.ProfileValidator;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.util.List;

/** Texto JSON &lt;-&gt; {@link Profile}, com migração e validação completa. */
public final class ProfileCodec {

    /** Limite para arquivos de perfil (importação). */
    public static final int MAX_BYTES = 256 * 1024;

    private ProfileCodec() {
    }

    public static Profile decode(String text) throws ProfileFormatException {
        if (text == null || text.isBlank()) {
            throw new ProfileFormatException("validation.json.empty", null);
        }
        if (text.length() > MAX_BYTES) {
            throw new ProfileFormatException("validation.json.tooLarge", null);
        }
        JsonObject obj;
        try {
            JsonElement el = JsonParser.parseString(text);
            if (!el.isJsonObject()) {
                throw new ProfileFormatException("validation.json.malformed", "not an object");
            }
            obj = el.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new ProfileFormatException("validation.json.malformed", e.getMessage());
        }
        obj = SchemaMigrator.migrateProfile(obj);
        JsonElement bindings = obj.get("bindings");
        if (bindings != null && !bindings.isJsonObject()) {
            throw new ProfileFormatException("validation.json.malformed", "bindings");
        }
        Profile profile;
        try {
            profile = Json.GSON.fromJson(obj, Profile.class);
        } catch (RuntimeException e) {
            throw new ProfileFormatException("validation.json.malformed", e.getMessage());
        }
        if (profile == null) {
            throw new ProfileFormatException("validation.json.malformed", null);
        }
        profile.normalize();
        List<ValidationIssue> issues = ProfileValidator.validate(profile);
        if (!issues.isEmpty()) {
            throw new ProfileFormatException("validation.profile.invalid", issues.get(0).toString(), issues);
        }
        return profile;
    }

    public static String encode(Profile profile) {
        return Json.GSON.toJson(profile.copy().normalize()) + System.lineSeparator();
    }
}
