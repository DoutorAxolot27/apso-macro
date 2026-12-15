package com.apso.macro.ui;

import com.apso.macro.action.ActionType;
import com.apso.macro.device.ControlId;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nTest {

    private static Properties load(String name) throws Exception {
        Properties p = new Properties();
        try (InputStream in = I18nTest.class.getResourceAsStream("/i18n/" + name)) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    @Test
    void portugueseAndEnglishHaveTheSameKeys() throws Exception {
        Set<String> en = new TreeSet<>(load("messages.properties").stringPropertyNames());
        Set<String> pt = new TreeSet<>(load("messages_pt_BR.properties").stringPropertyNames());
        Set<String> missingInPt = new TreeSet<>(en);
        missingInPt.removeAll(pt);
        Set<String> missingInEn = new TreeSet<>(pt);
        missingInEn.removeAll(en);
        assertTrue(missingInPt.isEmpty(), "faltando em pt_BR: " + missingInPt);
        assertTrue(missingInEn.isEmpty(), "faltando em en: " + missingInEn);
    }

    @Test
    void everyActionAndControlIsTranslated() {
        for (String lang : I18n.LANGUAGES) {
            I18n i = new I18n(lang);
            for (ActionType t : ActionType.values()) {
                assertNotEquals(t.i18nKey(), i.action(t), lang + " " + t);
            }
            for (ControlId c : ControlId.PHYSICAL) {
                assertNotEquals("control." + c.name(), i.t("control." + c.name()), lang + " " + c);
            }
        }
    }

    @Test
    void languagesResolveToTheirOwnFiles() {
        assertEquals("Salvar", new I18n("pt-BR").t("editor.save"));
        assertEquals("Save", new I18n("en-US").t("editor.save"));
        assertEquals("Aplicativo aberto: x.exe", new I18n("pt-BR").t("result.app.started", "x.exe"));
    }
}
