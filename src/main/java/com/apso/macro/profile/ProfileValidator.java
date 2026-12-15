package com.apso.macro.profile;

import com.apso.macro.action.BindingValidator;
import com.apso.macro.action.ValidationIssue;
import com.apso.macro.device.ControlId;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Valida esquema, limites e tipos de um perfil inteiro. */
public final class ProfileValidator {

    public static final int MAX_NAME = 64;

    private ProfileValidator() {
    }

    public static List<ValidationIssue> validate(Profile profile) {
        List<ValidationIssue> issues = new ArrayList<>();
        if (profile == null) {
            issues.add(ValidationIssue.of("profile", "validation.profile.empty"));
            return issues;
        }
        if (profile.schemaVersion() != Profile.SCHEMA_VERSION) {
            issues.add(ValidationIssue.of("schemaVersion", "validation.schema.unsupported",
                    String.valueOf(profile.schemaVersion())));
        }
        String id = profile.id();
        if (id == null || !BindingValidator.PROFILE_ID.matcher(id).matches()) {
            issues.add(ValidationIssue.of("id", "validation.profile.id"));
        }
        if (profile.color() != null && !Profile.COLOR.matcher(profile.color()).matches()) {
            issues.add(ValidationIssue.of("color", "validation.profile.color"));
        }
        String name = profile.name();
        if (name == null || name.isBlank()) {
            issues.add(ValidationIssue.of("name", "validation.profile.nameMissing"));
        } else if (name.length() > MAX_NAME) {
            issues.add(ValidationIssue.of("name", "validation.profile.nameTooLong", String.valueOf(MAX_NAME)));
        }
        for (Map.Entry<String, ?> e : profile.rawBindings().entrySet()) {
            if (ControlId.parse(e.getKey()).isEmpty()) {
                issues.add(ValidationIssue.of(e.getKey(), "validation.control.unknown", e.getKey()));
            }
        }
        for (ControlId c : ControlId.values()) {
            if (profile.rawBindings().containsKey(c.name())) {
                issues.addAll(BindingValidator.validate(c.name(), profile.rawBindings().get(c.name()), id));
            }
        }
        return issues;
    }
}
