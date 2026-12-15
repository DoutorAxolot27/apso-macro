package com.apso.macro.profile;

import com.apso.macro.action.ValidationIssue;

import java.util.List;

/** Perfil malformado, de esquema não suportado ou com valores inválidos. */
public class ProfileFormatException extends Exception {

    private final String messageKey;
    private final List<ValidationIssue> issues;

    public ProfileFormatException(String messageKey, String detail) {
        this(messageKey, detail, List.of());
    }

    public ProfileFormatException(String messageKey, String detail, List<ValidationIssue> issues) {
        super(messageKey + (detail == null ? "" : ": " + detail));
        this.messageKey = messageKey;
        this.issues = List.copyOf(issues);
    }

    public String messageKey() {
        return messageKey;
    }

    public List<ValidationIssue> issues() {
        return issues;
    }
}
