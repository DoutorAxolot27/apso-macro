package com.apso.macro.action;

import com.apso.macro.platform.OsInfo;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Validação de formato de uma ação. Não verifica se o arquivo existe: isso é feito na hora de
 * executar (e como aviso na interface), para que perfis vindos de outro PC possam ser importados.
 */
public final class BindingValidator {

    public static final int MAX_LABEL = 40;
    public static final int MAX_PATH = 1024;
    public static final int MAX_ARGS = 32;
    public static final int MAX_ARG_LENGTH = 1024;
    public static final int MAX_URL = 2048;
    public static final int MAX_TEXT = 1000;
    public static final int MAX_STEPS = 20;
    public static final int MIN_WAIT_MS = 50;
    public static final int MAX_WAIT_MS = 10_000;
    /** Soma das esperas de uma sequência: a fila de ações fica ocupada enquanto ela roda. */
    public static final int MAX_TOTAL_WAIT_MS = 60_000;

    /** Mesmo formato de id usado pelos perfis. */
    public static final Pattern PROFILE_ID = Pattern.compile("^[a-z0-9][a-z0-9_-]{0,47}$");

    private BindingValidator() {
    }

    /**
     * @param field         prefixo do campo para as mensagens (ex.: "K1")
     * @param binding       ação a validar
     * @param ownProfileId  id do perfil que contém a ação (para impedir trocar para si mesmo); pode ser null
     */
    public static List<ValidationIssue> validate(String field, Binding binding, String ownProfileId) {
        return validate(field, binding, ownProfileId, false);
    }

    /** Valida um passo de sequência isolado (aceita WAIT). */
    public static List<ValidationIssue> validateStep(String field, Binding step) {
        List<ValidationIssue> issues = new ArrayList<>();
        if (step == null || step.type() == null || !step.type().allowedInSequence()) {
            issues.add(ValidationIssue.of(field + ".type", "validation.steps.typeNotAllowed"));
            return issues;
        }
        return validate(field, step, null, true);
    }

    private static List<ValidationIssue> validate(String field, Binding binding, String ownProfileId, boolean inSequence) {
        List<ValidationIssue> issues = new ArrayList<>();
        if (binding == null || binding.type() == null) {
            issues.add(ValidationIssue.of(field + ".type", "validation.type.unknown"));
            return issues;
        }
        if (binding.label() != null && binding.label().length() > MAX_LABEL) {
            issues.add(ValidationIssue.of(field + ".label", "validation.label.tooLong", String.valueOf(MAX_LABEL)));
        }
        switch (binding.type()) {
            case OPEN_APP -> {
                validatePath(field, binding.path(), issues);
                if (binding.path() != null && issues.isEmpty() && OsInfo.isWindows()) {
                    String lower = binding.path().toLowerCase(Locale.ROOT);
                    if (!lower.endsWith(".exe") && !lower.endsWith(".com")) {
                        issues.add(ValidationIssue.of(field + ".path", "validation.app.notExecutable"));
                    }
                }
                validateArgs(field, binding.argsOrEmpty(), issues);
            }
            case OPEN_PATH -> {
                validatePath(field, binding.path(), issues);
                if (binding.args() != null && !binding.args().isEmpty()) {
                    issues.add(ValidationIssue.of(field + ".args", "validation.args.notAllowed"));
                }
            }
            case OPEN_URL -> validateUrl(field, binding.url(), issues);
            case SWITCH_PROFILE -> {
                String target = binding.target();
                if (target == null || target.isBlank()) {
                    issues.add(ValidationIssue.of(field + ".target", "validation.target.missing"));
                } else if (!PROFILE_ID.matcher(target).matches()) {
                    issues.add(ValidationIssue.of(field + ".target", "validation.target.invalid"));
                } else if (target.equals(ownProfileId)) {
                    issues.add(ValidationIssue.of(field + ".target", "validation.target.self"));
                }
            }
            case SEND_SHORTCUT -> {
                String keys = binding.keys();
                if (keys == null || keys.isBlank()) {
                    issues.add(ValidationIssue.of(field + ".keys", "validation.keys.missing"));
                } else if (com.apso.macro.platform.Shortcut.parse(keys).isEmpty()) {
                    issues.add(ValidationIssue.of(field + ".keys", "validation.keys.invalid"));
                }
            }
            case TYPE_TEXT -> {
                String text = binding.text();
                if (text == null || text.isEmpty()) {
                    issues.add(ValidationIssue.of(field + ".text", "validation.text.missing"));
                } else if (text.length() > MAX_TEXT) {
                    issues.add(ValidationIssue.of(field + ".text", "validation.text.tooLong", String.valueOf(MAX_TEXT)));
                } else if (hasControlChars(text.replace("\n", "").replace("\r", "").replace("\t", ""))) {
                    issues.add(ValidationIssue.of(field + ".text", "validation.text.invalid"));
                }
            }
            case DISPLAY_RESOLUTION -> {
                if (binding.display() == null || binding.display().isBlank()) {
                    issues.add(ValidationIssue.of(field + ".display", "validation.display.missing"));
                } else if (com.apso.macro.platform.DisplayModes.parse(binding.display()).isEmpty()) {
                    issues.add(ValidationIssue.of(field + ".display", "validation.display.invalid"));
                }
            }
            case WAIT -> {
                if (!inSequence) {
                    issues.add(ValidationIssue.of(field + ".type", "validation.wait.onlyInSequence"));
                } else if (binding.waitMs() == null || binding.waitMs() < MIN_WAIT_MS || binding.waitMs() > MAX_WAIT_MS) {
                    issues.add(ValidationIssue.of(field + ".waitMs", "validation.wait.range",
                            String.valueOf(MIN_WAIT_MS), String.valueOf(MAX_WAIT_MS)));
                }
            }
            case SEQUENCE -> {
                if (inSequence) {
                    issues.add(ValidationIssue.of(field + ".type", "validation.steps.typeNotAllowed"));
                    break;
                }
                List<Binding> steps = binding.stepsOrEmpty();
                if (steps.isEmpty()) {
                    issues.add(ValidationIssue.of(field + ".steps", "validation.steps.missing"));
                } else if (steps.size() > MAX_STEPS) {
                    issues.add(ValidationIssue.of(field + ".steps", "validation.steps.tooMany", String.valueOf(MAX_STEPS)));
                } else {
                    long totalWait = (long) binding.gapOrZero() * (steps.size() - 1);
                    if (binding.gapMs() != null && (binding.gapMs() < 0 || binding.gapMs() > MAX_WAIT_MS)) {
                        issues.add(ValidationIssue.of(field + ".gapMs", "validation.gap.range",
                                String.valueOf(MAX_WAIT_MS / 1000)));
                    }
                    for (int i = 0; i < steps.size(); i++) {
                        Binding step = steps.get(i);
                        String f = field + ".step" + (i + 1);
                        issues.addAll(validateStep(f, step));
                        if (step != null && step.type() == ActionType.WAIT && step.waitMs() != null) {
                            totalWait += step.waitMs();
                        }
                    }
                    if (totalWait > MAX_TOTAL_WAIT_MS) {
                        issues.add(ValidationIssue.of(field + ".steps", "validation.steps.tooLong",
                                String.valueOf(MAX_TOTAL_WAIT_MS / 1000)));
                    }
                }
            }
            default -> {
                // NONE, mídia e rolar não têm parâmetros
            }
        }
        return issues;
    }

    private static void validatePath(String field, String path, List<ValidationIssue> issues) {
        if (path == null || path.isBlank()) {
            issues.add(ValidationIssue.of(field + ".path", "validation.path.missing"));
            return;
        }
        if (path.length() > MAX_PATH || hasControlChars(path)) {
            issues.add(ValidationIssue.of(field + ".path", "validation.path.invalid"));
            return;
        }
        try {
            if (!Path.of(path).isAbsolute()) {
                issues.add(ValidationIssue.of(field + ".path", "validation.path.notAbsolute"));
            }
        } catch (InvalidPathException e) {
            issues.add(ValidationIssue.of(field + ".path", "validation.path.invalid"));
        }
    }

    private static void validateArgs(String field, List<String> args, List<ValidationIssue> issues) {
        if (args.size() > MAX_ARGS) {
            issues.add(ValidationIssue.of(field + ".args", "validation.args.tooMany", String.valueOf(MAX_ARGS)));
            return;
        }
        for (String arg : args) {
            if (arg == null || arg.length() > MAX_ARG_LENGTH || hasControlChars(arg)) {
                issues.add(ValidationIssue.of(field + ".args", "validation.args.invalid"));
                return;
            }
        }
    }

    private static void validateUrl(String field, String url, List<ValidationIssue> issues) {
        if (url == null || url.isBlank()) {
            issues.add(ValidationIssue.of(field + ".url", "validation.url.missing"));
            return;
        }
        if (url.length() > MAX_URL || hasControlChars(url) || url.strip().contains(" ")) {
            issues.add(ValidationIssue.of(field + ".url", "validation.url.invalid"));
            return;
        }
        try {
            URI uri = new URI(url.strip());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) {
                issues.add(ValidationIssue.of(field + ".url", "validation.url.scheme"));
            } else if (uri.getHost() == null || uri.getHost().isBlank()) {
                issues.add(ValidationIssue.of(field + ".url", "validation.url.invalid"));
            }
        } catch (URISyntaxException e) {
            issues.add(ValidationIssue.of(field + ".url", "validation.url.invalid"));
        }
    }

    static boolean hasControlChars(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (Character.isISOControl(s.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}
