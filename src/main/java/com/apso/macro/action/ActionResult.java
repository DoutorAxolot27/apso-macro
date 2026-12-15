package com.apso.macro.action;

import java.util.Arrays;
import java.util.List;

/**
 * Resultado de uma execução. A mensagem é uma chave de tradução com argumentos, para que
 * a interface mostre o texto no idioma escolhido.
 */
public record ActionResult(Status status, String messageKey, List<String> args) {

    public enum Status { OK, FAILED, UNSUPPORTED, SKIPPED }

    public ActionResult {
        args = args == null ? List.of() : List.copyOf(args);
    }

    public static ActionResult ok(String key, String... args) {
        return new ActionResult(Status.OK, key, Arrays.asList(args));
    }

    public static ActionResult failed(String key, String... args) {
        return new ActionResult(Status.FAILED, key, Arrays.asList(args));
    }

    public static ActionResult unsupported(String key, String... args) {
        return new ActionResult(Status.UNSUPPORTED, key, Arrays.asList(args));
    }

    public static ActionResult skipped(String key, String... args) {
        return new ActionResult(Status.SKIPPED, key, Arrays.asList(args));
    }

    public boolean isOk() {
        return status == Status.OK;
    }
}
