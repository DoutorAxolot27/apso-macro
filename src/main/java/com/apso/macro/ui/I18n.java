package com.apso.macro.ui;

import com.apso.macro.action.ActionResult;
import com.apso.macro.action.ActionType;
import com.apso.macro.action.ValidationIssue;

import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Traduções em {@code i18n/messages*.properties} (UTF-8). Inglês é o arquivo base;
 * português fica em {@code messages_pt_BR}. Chave sem tradução aparece como a própria chave.
 */
public final class I18n {

    public static final List<String> LANGUAGES = List.of("pt-BR", "en-US");

    private final Locale locale;
    private final ResourceBundle bundle;

    public I18n(String languageTag) {
        this.locale = Locale.forLanguageTag(languageTag == null ? "pt-BR" : languageTag);
        this.bundle = ResourceBundle.getBundle("i18n.messages", locale,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES));
    }

    public Locale locale() {
        return locale;
    }

    public String t(String key, Object... args) {
        String pattern;
        try {
            pattern = bundle.getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
        if (args == null || args.length == 0) {
            return pattern;
        }
        return new MessageFormat(pattern, locale).format(args);
    }

    public String action(ActionType type) {
        return type == null ? t("action.unknown") : t(type.i18nKey());
    }

    public String result(ActionResult result) {
        return t(result.messageKey(), result.args().toArray());
    }

    public String issue(ValidationIssue issue) {
        return t(issue.messageKey(), issue.args().toArray());
    }
}
