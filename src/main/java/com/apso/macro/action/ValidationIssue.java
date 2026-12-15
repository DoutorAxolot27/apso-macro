package com.apso.macro.action;

import java.util.Arrays;
import java.util.List;

/**
 * Problema encontrado ao validar um perfil ou uma ação.
 *
 * @param field      onde está o problema (ex.: "K1.url", "name")
 * @param messageKey chave de tradução
 * @param args       argumentos da mensagem
 */
public record ValidationIssue(String field, String messageKey, List<String> args) {

    public ValidationIssue {
        args = args == null ? List.of() : List.copyOf(args);
    }

    public static ValidationIssue of(String field, String key, String... args) {
        return new ValidationIssue(field, key, Arrays.asList(args));
    }

    @Override
    public String toString() {
        return field + ": " + messageKey + (args.isEmpty() ? "" : " " + args);
    }
}
