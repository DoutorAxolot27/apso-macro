package com.apso.macro.device.hid;

import com.apso.macro.device.ControlId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MiniKeyboardProtocolTest {

    @Test
    void keyWriteMatchesTheOriginalAppSequence() {
        var combo = MiniKeyboardProtocol.Preset.CTRL_ALT_NUMPAD.combos().get(ControlId.K1);
        assertEquals("Ctrl+Alt+Num 1", combo.label());
        List<byte[]> r = MiniKeyboardProtocol.keyReports(ControlId.K1, combo, 1);
        assertEquals("03 01 11 01 00 05 00 00 00", MiniKeyboardProtocol.hex(r.get(0), 9));
        assertEquals("03 01 11 01 01 05 59 00 00", MiniKeyboardProtocol.hex(r.get(1), 9));
        assertEquals(65, r.get(0).length);
        assertEquals("03 A1 01 00", MiniKeyboardProtocol.hex(MiniKeyboardProtocol.selectLayer(1), 4));
        assertEquals("03 AA AA 00", MiniKeyboardProtocol.hex(MiniKeyboardProtocol.saveToFlash(), 4));
    }

    @Test
    void fullProgramCoversTheNineControlsAndSavesOnce() {
        var combos = MiniKeyboardProtocol.Preset.CTRL_ALT_NUMPAD.combos();
        List<byte[]> all = MiniKeyboardProtocol.program(combos);
        assertEquals(1 + 9 * 2 + 1, all.size());
        // knob: esquerda 13, clique 14, direita 15; Num 7/8/9
        var ccw = MiniKeyboardProtocol.keyReports(ControlId.KNOB_CCW, combos.get(ControlId.KNOB_CCW), 1);
        assertEquals("03 0D 11 01 01 05 5F", MiniKeyboardProtocol.hex(ccw.get(1), 7));
        var cw = MiniKeyboardProtocol.keyReports(ControlId.KNOB_CW, combos.get(ControlId.KNOB_CW), 1);
        assertEquals("03 0F 11 01 01 05 61", MiniKeyboardProtocol.hex(cw.get(1), 7));
        assertEquals("03 AA AA", MiniKeyboardProtocol.hex(all.get(all.size() - 1), 3));
        // conjunto antigo: Ctrl+Shift+Alt (07) + 1 (1E)
        var old = MiniKeyboardProtocol.Preset.CTRL_SHIFT_ALT_DIGITS.combos().get(ControlId.K1);
        assertEquals("03 01 11 01 01 07 1E",
                MiniKeyboardProtocol.hex(MiniKeyboardProtocol.keyReports(ControlId.K1, old, 1).get(1), 7));
    }

    @Test
    void f13PresetHasNoModifiers() {
        var combos = MiniKeyboardProtocol.Preset.F13_F21.combos();
        assertEquals("F13", combos.get(ControlId.K1).label());
        assertEquals("F21", combos.get(ControlId.KNOB_CW).label());
        // K6 = F18 (0x6D), sem Ctrl/Shift/Alt
        assertEquals("03 06 11 01 01 00 6D",
                MiniKeyboardProtocol.hex(MiniKeyboardProtocol.keyReports(ControlId.K6, combos.get(ControlId.K6), 1).get(1), 7));
    }

    @Test
    void rejectsChordsAndBadCodes() {
        var combo = new MiniKeyboardProtocol.KeyCombo(1, 0x59, "x");
        assertThrows(IllegalArgumentException.class, () -> MiniKeyboardProtocol.keyReports(ControlId.K1_K2, combo, 1));
        assertThrows(IllegalArgumentException.class, () -> new MiniKeyboardProtocol.KeyCombo(1, 0x00, "x"));
    }

    @org.junit.jupiter.api.Test
    void customShortcutBecomesHidCodes() {
        var combo = MiniKeyboardProtocol.fromShortcut(
                com.apso.macro.platform.Shortcut.parse("Ctrl+Shift+PageUp").orElseThrow()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(0x03, combo.modifiers());
        org.junit.jupiter.api.Assertions.assertEquals(0x4B, combo.hidKey());
        var reports = MiniKeyboardProtocol.keyReports(com.apso.macro.device.ControlId.K2, combo, 1);
        org.junit.jupiter.api.Assertions.assertEquals("03 02 11 01 01 03 4B", MiniKeyboardProtocol.hex(reports.get(1), 7));
        org.junit.jupiter.api.Assertions.assertEquals(0x04, MiniKeyboardProtocol.hidCode('A'));
        org.junit.jupiter.api.Assertions.assertEquals(0x27, MiniKeyboardProtocol.hidCode('0'));
        org.junit.jupiter.api.Assertions.assertEquals(0x3A, MiniKeyboardProtocol.hidCode(0x70));
        org.junit.jupiter.api.Assertions.assertEquals(0x68, MiniKeyboardProtocol.hidCode(0x7C));
        var win = MiniKeyboardProtocol.fromShortcut(
                com.apso.macro.platform.Shortcut.parse("Win+Shift+S").orElseThrow()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(0x0A, win.modifiers());
        org.junit.jupiter.api.Assertions.assertEquals(0x16, win.hidKey());
    }
}
