package com.apso.macro.platform;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Atalho de teclado: até 4 modificadores (Ctrl, Shift, Alt, Win) e exatamente uma tecla.
 * Texto canônico: "Ctrl+Shift+S". Os códigos são virtual-keys do Windows.
 */
public record Shortcut(List<Integer> modifiers, int key, String text) {

    public static final int MAX_TEXT = 60;

    /** Modificadores na ordem canônica. */
    public static final Map<String, Integer> MODIFIERS = new LinkedHashMap<>();
    /** Teclas aceitas (nome canônico → virtual-key). */
    public static final Map<String, Integer> KEYS = new LinkedHashMap<>();

    static {
        MODIFIERS.put("Ctrl", 0x11);
        MODIFIERS.put("Shift", 0x10);
        MODIFIERS.put("Alt", 0x12);
        MODIFIERS.put("Win", 0x5B);
        for (char c = 'A'; c <= 'Z'; c++) {
            KEYS.put(String.valueOf(c), (int) c);
        }
        for (char c = '0'; c <= '9'; c++) {
            KEYS.put(String.valueOf(c), (int) c);
        }
        for (int i = 1; i <= 24; i++) {
            KEYS.put("F" + i, 0x6F + i);
        }
        KEYS.put("Enter", 0x0D);
        KEYS.put("Tab", 0x09);
        KEYS.put("Esc", 0x1B);
        KEYS.put("Space", 0x20);
        KEYS.put("Backspace", 0x08);
        KEYS.put("Delete", 0x2E);
        KEYS.put("Insert", 0x2D);
        KEYS.put("Home", 0x24);
        KEYS.put("End", 0x23);
        KEYS.put("PageUp", 0x21);
        KEYS.put("PageDown", 0x22);
        KEYS.put("Left", 0x25);
        KEYS.put("Up", 0x26);
        KEYS.put("Right", 0x27);
        KEYS.put("Down", 0x28);
        KEYS.put("PrintScreen", 0x2C);
        KEYS.put("Pause", 0x13);
        KEYS.put("Minus", 0xBD);
        KEYS.put("Equals", 0xBB);
        KEYS.put("Comma", 0xBC);
        KEYS.put("Period", 0xBE);
    }

    private static final Map<String, String> ALIASES = Map.of(
            "control", "Ctrl", "escape", "Esc", "del", "Delete", "ins", "Insert",
            "return", "Enter", "pgup", "PageUp", "pgdn", "PageDown", "prtsc", "PrintScreen",
            "windows", "Win", "meta", "Win");

    /** Teclas que o Windows marca como "estendidas" no SendInput. */
    public boolean isExtended(int vk) {
        return vk == 0x2D || vk == 0x2E || (vk >= 0x21 && vk <= 0x28) || vk == 0x5B || vk == 0x2C;
    }

    /** Interpreta "ctrl + shift + s"; vazio se o texto não for um atalho válido. */
    public static Optional<Shortcut> parse(String raw) {
        if (raw == null || raw.isBlank() || raw.length() > MAX_TEXT) {
            return Optional.empty();
        }
        List<String> mods = new ArrayList<>();
        String key = null;
        for (String part : raw.split("\\+", -1)) {
            String name = canonical(part.strip());
            if (name == null) {
                return Optional.empty();
            }
            if (MODIFIERS.containsKey(name)) {
                if (mods.contains(name)) {
                    return Optional.empty();
                }
                mods.add(name);
            } else {
                if (key != null) {
                    return Optional.empty(); // só uma tecla por atalho
                }
                key = name;
            }
        }
        if (key == null) {
            return Optional.empty();
        }
        List<Integer> vks = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        for (String m : MODIFIERS.keySet()) {
            if (mods.contains(m)) {
                vks.add(MODIFIERS.get(m));
                text.append(m).append('+');
            }
        }
        text.append(key);
        return Optional.of(new Shortcut(List.copyOf(vks), KEYS.get(key), text.toString()));
    }

    private static String canonical(String part) {
        if (part.isEmpty()) {
            return null;
        }
        String lower = part.toLowerCase(Locale.ROOT);
        if (ALIASES.containsKey(lower)) {
            return ALIASES.get(lower);
        }
        for (String m : MODIFIERS.keySet()) {
            if (m.toLowerCase(Locale.ROOT).equals(lower)) {
                return m;
            }
        }
        for (String k : KEYS.keySet()) {
            if (k.toLowerCase(Locale.ROOT).equals(lower)) {
                return k;
            }
        }
        return null;
    }
}
