package com.apso.macro.action;

import com.apso.macro.platform.Shortcut;
import com.apso.macro.persistence.Json;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShortcutTest {

    @Test
    void parsesAndNormalizes() {
        Shortcut s = Shortcut.parse(" shift + ctrl + s ").orElseThrow();
        assertEquals("Ctrl+Shift+S", s.text());
        assertEquals(List.of(0x11, 0x10), s.modifiers());
        assertEquals((int) 'S', s.key());
        assertEquals("Alt+F4", Shortcut.parse("alt+f4").orElseThrow().text());
        assertEquals(0x26, Shortcut.parse("Up").orElseThrow().key());
        assertEquals("Ctrl+Esc", Shortcut.parse("control+escape").orElseThrow().text());
    }

    @Test
    void rejectsBadShortcuts() {
        assertTrue(Shortcut.parse("Ctrl+Shift").isEmpty());      // sem tecla
        assertTrue(Shortcut.parse("Ctrl+A+B").isEmpty());         // duas teclas
        assertTrue(Shortcut.parse("Ctrl+Ctrl+A").isEmpty());      // modificador repetido
        assertTrue(Shortcut.parse("Ctrl+Banana").isEmpty());
        assertTrue(Shortcut.parse("Ctrl++").isEmpty());
        assertTrue(Shortcut.parse("").isEmpty());
        assertTrue(Shortcut.parse("A".repeat(80)).isEmpty());
    }

    @Test
    void validatorAndJson() {
        assertTrue(BindingValidator.validate("K2", Binding.sendShortcut("Ctrl+Shift+S"), "p").isEmpty());
        assertEquals("validation.keys.missing",
                BindingValidator.validate("K2", Binding.sendShortcut(null), "p").get(0).messageKey());
        assertEquals("validation.keys.invalid",
                BindingValidator.validate("K2", Binding.sendShortcut("Ctrl"), "p").get(0).messageKey());

        String json = Json.GSON.toJson(Binding.sendShortcut("Alt+F4"));
        assertTrue(json.contains("\"keys\": \"Alt+F4\""), json);
        Binding back = Json.GSON.fromJson(json, Binding.class);
        assertEquals(Binding.sendShortcut("Alt+F4"), back);
        // perfis antigos (sem "keys") continuam abrindo
        Binding old = Json.GSON.fromJson("{\"type\":\"OPEN_URL\",\"url\":\"https://a.b\"}", Binding.class);
        assertEquals(null, old.keys());
    }
}
