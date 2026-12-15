package com.apso.macro.action;

import java.util.List;

/**
 * Ação atribuída a um controle. Campos que não se aplicam ao tipo ficam nulos e não são
 * gravados no JSON.
 *
 * @param type   tipo da ação
 * @param label  nome curto escolhido pelo usuário (opcional)
 * @param path   OPEN_APP / OPEN_PATH: caminho absoluto
 * @param args   OPEN_APP: argumentos, já separados (nunca uma linha de comando)
 * @param url    OPEN_URL: endereço http ou https
 * @param target SWITCH_PROFILE: id do perfil de destino
 * @param keys   SEND_SHORTCUT: atalho no formato "Ctrl+Shift+S"
 * @param text   TYPE_TEXT: texto a digitar
 * @param waitMs WAIT (só dentro de uma sequência): milissegundos
 * @param steps  SEQUENCE: passos, em ordem
 * @param gapMs  SEQUENCE: tempo entre um passo e o próximo (opcional)
 * @param display DISPLAY_RESOLUTION: tamanho da tela, "1920x1080"
 */
public record Binding(ActionType type, String label, String path, List<String> args, String url, String target,
                      String keys, String text, Integer waitMs, List<Binding> steps, Integer gapMs,
                      String display) {

    public Binding {
        args = args == null ? null : List.copyOf(args);
        steps = steps == null ? null : List.copyOf(steps);
    }

    /** Construtor dos tipos que não usam texto, espera nem passos. */
    public Binding(ActionType type, String label, String path, List<String> args, String url, String target,
                   String keys) {
        this(type, label, path, args, url, target, keys, null, null, null, null, null);
    }

    public static Binding none() {
        return new Binding(ActionType.NONE, null, null, null, null, null, null);
    }

    public static Binding simple(ActionType type) {
        return new Binding(type, null, null, null, null, null, null);
    }

    public static Binding openApp(String path, List<String> args) {
        return new Binding(ActionType.OPEN_APP, null, path, args == null ? List.of() : args, null, null, null);
    }

    public static Binding openPath(String path) {
        return new Binding(ActionType.OPEN_PATH, null, path, null, null, null, null);
    }

    public static Binding openUrl(String url) {
        return new Binding(ActionType.OPEN_URL, null, null, null, url, null, null);
    }

    public static Binding sendShortcut(String keys) {
        return new Binding(ActionType.SEND_SHORTCUT, null, null, null, null, null, keys);
    }

    public static Binding switchProfile(String targetId) {
        return new Binding(ActionType.SWITCH_PROFILE, null, null, null, null, targetId, null);
    }

    public static Binding typeText(String text) {
        return new Binding(ActionType.TYPE_TEXT, null, null, null, null, null, null, text, null, null, null, null);
    }

    public static Binding waitMs(int ms) {
        return new Binding(ActionType.WAIT, null, null, null, null, null, null, null, ms, null, null, null);
    }

    public static Binding sequence(List<Binding> steps) {
        return new Binding(ActionType.SEQUENCE, null, null, null, null, null, null, null, null,
                steps == null ? List.of() : steps, null, null);
    }

    public static Binding displayResolution(String size) {
        return new Binding(ActionType.DISPLAY_RESOLUTION, null, null, null, null, null, null, null, null, null, null,
                size);
    }

    public Binding withLabel(String newLabel) {
        String clean = newLabel == null || newLabel.isBlank() ? null : newLabel.strip();
        return new Binding(type, clean, path, args, url, target, keys, text, waitMs, steps, gapMs, display);
    }

    /** Sequência com tempo entre passos (0 ou null = sem tempo extra). */
    public Binding withGap(Integer ms) {
        return new Binding(type, label, path, args, url, target, keys, text, waitMs, steps,
                ms == null || ms <= 0 ? null : ms, display);
    }

    public int gapOrZero() {
        return gapMs == null ? 0 : gapMs;
    }

    public List<Binding> stepsOrEmpty() {
        return steps == null ? List.of() : steps;
    }

    public List<String> argsOrEmpty() {
        return args == null ? List.of() : args;
    }

    public boolean isNone() {
        return type == null || type == ActionType.NONE;
    }
}
