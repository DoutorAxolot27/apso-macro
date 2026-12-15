package com.apso.macro.device.hid;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Nomes legíveis para virtual-key codes do Windows, usages HID e relatórios de mídia. */
public final class HidNames {

    private static final Map<Integer, String> VK = new HashMap<>();
    private static final Map<Integer, String> CONSUMER = new HashMap<>();

    static {
        VK.put(0x08, "Backspace");
        VK.put(0x09, "Tab");
        VK.put(0x0D, "Enter");
        VK.put(0x10, "Shift");
        VK.put(0x11, "Ctrl");
        VK.put(0x12, "Alt");
        VK.put(0x13, "Pause");
        VK.put(0x14, "CapsLock");
        VK.put(0x1B, "Esc");
        VK.put(0x20, "Space");
        VK.put(0x21, "PageUp");
        VK.put(0x22, "PageDown");
        VK.put(0x23, "End");
        VK.put(0x24, "Home");
        VK.put(0x25, "Left");
        VK.put(0x26, "Up");
        VK.put(0x27, "Right");
        VK.put(0x28, "Down");
        VK.put(0x2C, "PrintScreen");
        VK.put(0x2D, "Insert");
        VK.put(0x2E, "Delete");
        VK.put(0x5B, "Win (esq.)");
        VK.put(0x5C, "Win (dir.)");
        VK.put(0x5D, "Menu");
        VK.put(0x90, "NumLock");
        VK.put(0x91, "ScrollLock");
        VK.put(0xA0, "Shift (esq.)");
        VK.put(0xA1, "Shift (dir.)");
        VK.put(0xA2, "Ctrl (esq.)");
        VK.put(0xA3, "Ctrl (dir.)");
        VK.put(0xA4, "Alt (esq.)");
        VK.put(0xA5, "Alt (dir.)");
        VK.put(0xAD, "VolumeMute");
        VK.put(0xAE, "VolumeDown");
        VK.put(0xAF, "VolumeUp");
        VK.put(0xB0, "MediaNext");
        VK.put(0xB1, "MediaPrev");
        VK.put(0xB2, "MediaStop");
        VK.put(0xB3, "MediaPlayPause");
        for (int i = 0; i < 24; i++) {
            VK.put(0x70 + i, "F" + (i + 1));
        }
        for (int i = 0; i < 10; i++) {
            VK.put(0x30 + i, String.valueOf(i));
            VK.put(0x60 + i, "Num" + i);
        }
        for (char c = 'A'; c <= 'Z'; c++) {
            VK.put((int) c, String.valueOf(c));
        }

        CONSUMER.put(0x00E9, "Volume+");
        CONSUMER.put(0x00EA, "Volume-");
        CONSUMER.put(0x00E2, "Mute");
        CONSUMER.put(0x00CD, "Play/Pause");
        CONSUMER.put(0x00B5, "Next");
        CONSUMER.put(0x00B6, "Previous");
        CONSUMER.put(0x00B7, "Stop");
        CONSUMER.put(0x0183, "Media player");
        CONSUMER.put(0x018A, "Email");
        CONSUMER.put(0x0192, "Calculator");
        CONSUMER.put(0x0194, "My Computer");
        CONSUMER.put(0x0221, "Search");
        CONSUMER.put(0x0223, "Browser home");
        CONSUMER.put(0x0224, "Back");
        CONSUMER.put(0x0225, "Forward");
        CONSUMER.put(0x0227, "Refresh");
    }

    private HidNames() {
    }

    public static String virtualKey(int vk) {
        String n = VK.get(vk);
        return (n == null ? "?" : n) + String.format(Locale.ROOT, " (VK 0x%02X)", vk);
    }

    public static String usage(int page, int usage) {
        if (page == 0x01 && usage == 0x06) {
            return "keyboard";
        }
        if (page == 0x01 && usage == 0x02) {
            return "mouse";
        }
        if (page == 0x01 && usage == 0x80) {
            return "system control";
        }
        if (page == 0x0C && usage == 0x01) {
            return "consumer control";
        }
        if (page >= 0xFF00) {
            return "vendor";
        }
        return "?";
    }

    public static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(String.format(Locale.ROOT, "%02X", b & 0xFF));
        }
        return sb.toString();
    }

    /**
     * Tentativa de decodificar um relatório de mídia no formato comum [id, uso-lo, uso-hi].
     * É uma hipótese: o formato real depende do descritor do aparelho.
     */
    public static String guessConsumer(byte[] report) {
        if (report.length < 3) {
            return null;
        }
        int usage = (report[1] & 0xFF) | ((report[2] & 0xFF) << 8);
        if (usage == 0) {
            return "(solta)";
        }
        String n = CONSUMER.get(usage);
        return n == null ? null : n;
    }

    /** Nomes das flags de botão do RAWMOUSE (usButtonFlags). */
    public static String mouseButtons(int flags) {
        if (flags == 0) {
            return "(move)";
        }
        String[] names = {"LeftDown", "LeftUp", "RightDown", "RightUp", "MiddleDown", "MiddleUp",
                "X1Down", "X1Up", "X2Down", "X2Up", "Wheel", "HWheel"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            if ((flags & (1 << i)) != 0) {
                sb.append(sb.length() == 0 ? "" : "+").append(names[i]);
            }
        }
        return sb.length() == 0 ? String.format(java.util.Locale.ROOT, "0x%04X", flags) : sb.toString();
    }
}
