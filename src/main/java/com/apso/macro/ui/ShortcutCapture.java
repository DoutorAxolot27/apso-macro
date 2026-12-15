package com.apso.macro.ui;

import com.apso.macro.platform.Shortcut;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.util.Map;

/** Converte uma tecla apertada no campo de atalho em texto canônico ("Ctrl+Shift+S"). */
final class ShortcutCapture {

    private static final Map<KeyCode, String> SPECIAL = Map.ofEntries(
            Map.entry(KeyCode.ENTER, "Enter"), Map.entry(KeyCode.TAB, "Tab"), Map.entry(KeyCode.ESCAPE, "Esc"),
            Map.entry(KeyCode.SPACE, "Space"), Map.entry(KeyCode.BACK_SPACE, "Backspace"),
            Map.entry(KeyCode.DELETE, "Delete"), Map.entry(KeyCode.INSERT, "Insert"),
            Map.entry(KeyCode.HOME, "Home"), Map.entry(KeyCode.END, "End"),
            Map.entry(KeyCode.PAGE_UP, "PageUp"), Map.entry(KeyCode.PAGE_DOWN, "PageDown"),
            Map.entry(KeyCode.LEFT, "Left"), Map.entry(KeyCode.UP, "Up"), Map.entry(KeyCode.RIGHT, "Right"),
            Map.entry(KeyCode.DOWN, "Down"), Map.entry(KeyCode.PRINTSCREEN, "PrintScreen"),
            Map.entry(KeyCode.PAUSE, "Pause"), Map.entry(KeyCode.MINUS, "Minus"),
            Map.entry(KeyCode.EQUALS, "Equals"), Map.entry(KeyCode.COMMA, "Comma"),
            Map.entry(KeyCode.PERIOD, "Period"));

    private ShortcutCapture() {
    }

    /** Texto do atalho, ou null se só um modificador foi apertado ou a tecla não é suportada. */
    static String fromEvent(KeyEvent e) {
        String key = keyName(e.getCode());
        if (key == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        if (e.isControlDown()) {
            sb.append("Ctrl+");
        }
        if (e.isShiftDown()) {
            sb.append("Shift+");
        }
        if (e.isAltDown()) {
            sb.append("Alt+");
        }
        if (e.isMetaDown()) {
            sb.append("Win+");
        }
        sb.append(key);
        return Shortcut.parse(sb.toString()).map(Shortcut::text).orElse(null);
    }

    static String keyName(KeyCode c) {
        if (c == null || c.isModifierKey()) {
            return null;
        }
        if (c.isLetterKey()) {
            return c.getName().toUpperCase(java.util.Locale.ROOT);
        }
        if (c.isDigitKey()) {
            String n = c.getName();
            return n.substring(n.length() - 1);
        }
        if (c.isFunctionKey()) {
            return c.getName();
        }
        return SPECIAL.get(c);
    }
}
