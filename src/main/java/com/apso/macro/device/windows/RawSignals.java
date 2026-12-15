package com.apso.macro.device.windows;

import com.apso.macro.device.hid.HidNames;

/**
 * Resumo de um evento do MacroPad em texto curto ("MI_00 1 (VK 0x31)", "MI_02/Col02 Volume+").
 * É o mesmo texto que o Teste guiado anota e que o mapa aprendido compara.
 */
public final class RawSignals {

    private RawSignals() {
    }

    /** Sinal de "apertou"; null para eventos de soltar. */
    public static String pressed(RawInputMonitor.RawEvent e) {
        String where = e.device().interfaceLabel() + " ";
        switch (e.kind()) {
            case KEYBOARD:
                return e.pressed() ? keyboard(e) : null;
            case HID: {
                String g = HidNames.guessConsumer(e.hidReport());
                if (isRelease(e)) {
                    return null;
                }
                return where + (g != null ? g : "[" + HidNames.hex(e.hidReport()) + "]");
            }
            case MOUSE: {
                int f = e.virtualKey();
                int downs = f & (0x0001 | 0x0004 | 0x0010 | 0x0040 | 0x0100);
                if ((f & 0x0400) != 0) {
                    return where + "Wheel " + (e.makeCode() > 0 ? "up" : "down");
                }
                if ((f & 0x0800) != 0) {
                    return where + "HWheel " + (e.makeCode() > 0 ? "right" : "left");
                }
                if (downs != 0) {
                    return where + HidNames.mouseButtons(downs);
                }
                return f == 0 ? where + "mouse move" : null;
            }
            default:
                return null;
        }
    }

    /** Sinal da tecla, apertada ou solta (para achar o controle ao soltar). */
    public static String keyboard(RawInputMonitor.RawEvent e) {
        return e.device().interfaceLabel() + " " + HidNames.virtualKey(e.virtualKey());
    }

    /** Relatório de mídia "soltou tudo" (só o id e zeros). */
    public static boolean isRelease(RawInputMonitor.RawEvent e) {
        return "(solta)".equals(HidNames.guessConsumer(e.hidReport()));
    }
}
