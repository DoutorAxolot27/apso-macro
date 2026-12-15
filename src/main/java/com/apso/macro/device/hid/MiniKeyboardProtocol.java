package com.apso.macro.device.hid;

import com.apso.macro.device.ControlId;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Comandos de gravação de teclas do MacroPad 1189:8890, tirados da leitura estática do
 * MINI KeyBoard V02.1.1 (docs/hardware.md, Fase F). Só monta os bytes: não envia nada.
 *
 * <p>A interface do fabricante (MI_01, page 0xFF00) tem relatório de saída com <b>report ID 3</b>
 * e 64 bytes (65 com o ID), confirmado por HidP_GetCaps. Com report ID diferente de 0, o app
 * original faz, para uma tecla simples na camada 1:
 * <pre>
 *   A1 01                      escolhe a camada 1
 *   NN 11 01 00 MM 00          tecla NN, tipo 1 na camada 1, 1 caractere, parte 0: modificadores
 *   NN 11 01 01 MM KK          parte 1: modificadores + código HID da tecla
 *   AA AA                      grava na memória
 * </pre>
 */
public final class MiniKeyboardProtocol {

    public static final int REPORT_ID = 3;
    public static final int REPORT_LENGTH = 65;

    /** Bits de modificador (padrão HID). */
    public static final int CTRL = 0x01;
    public static final int SHIFT = 0x02;
    public static final int ALT = 0x04;

    /** Número de cada controle no aparelho (KEY1–KEY6, K1 Left/Centre/Right). */
    public static final Map<ControlId, Integer> KEY_NUMBER = Map.of(
            ControlId.K1, 1, ControlId.K2, 2, ControlId.K3, 3,
            ControlId.K4, 4, ControlId.K5, 5, ControlId.K6, 6,
            ControlId.KNOB_CCW, 13, ControlId.KNOB_PRESS, 14, ControlId.KNOB_CW, 15);

    /** Uma tecla a gravar: modificadores + código HID (página de teclado 0x07). */
    public record KeyCombo(int modifiers, int hidKey, String label) {
        public KeyCombo {
            if (modifiers < 0 || modifiers > 0xFF || hidKey < 0x04 || hidKey > 0xE7) {
                throw new IllegalArgumentException("combinação inválida");
            }
        }
    }

    /** Conjunto pronto para gravar. */
    public enum Preset {
        /**
         * F13–F21 sem modificadores: teclas que existem no Windows mas que nenhum teclado comum
         * tem, então jogos e programas ignoram (nada de Ctrl fazendo correr no Minecraft).
         */
        F13_F21,
        /** Ctrl+Alt+teclado numérico 1–9: não troca slot nem agacha no Minecraft. */
        CTRL_ALT_NUMPAD,
        /** Ctrl+Shift+Alt+1–9 (o que já estava gravado). */
        CTRL_SHIFT_ALT_DIGITS;

        public Map<ControlId, KeyCombo> combos() {
            List<ControlId> order = List.of(ControlId.K1, ControlId.K2, ControlId.K3, ControlId.K4,
                    ControlId.K5, ControlId.K6, ControlId.KNOB_CCW, ControlId.KNOB_PRESS, ControlId.KNOB_CW);
            java.util.LinkedHashMap<ControlId, KeyCombo> m = new java.util.LinkedHashMap<>();
            for (int i = 0; i < order.size(); i++) {
                int n = i + 1;
                m.put(order.get(i), switch (this) {
                    case F13_F21 -> new KeyCombo(0, 0x67 + n, "F" + (12 + n));            // 0x68 = F13
                    case CTRL_ALT_NUMPAD -> new KeyCombo(CTRL | ALT, 0x58 + n, "Ctrl+Alt+Num " + n); // 0x59 = Num 1
                    case CTRL_SHIFT_ALT_DIGITS -> new KeyCombo(CTRL | SHIFT | ALT, 0x1D + n, "Ctrl+Shift+Alt+" + n);
                });
            }
            return m;
        }
    }

    private MiniKeyboardProtocol() {
    }

    public static byte[] selectLayer(int layer) {
        return report(0xA1, layer);
    }

    public static byte[] saveToFlash() {
        return report(0xAA, 0xAA);
    }

    /** Relatórios para gravar uma combinação num controle (sem o "gravar na memória"). */
    public static List<byte[]> keyReports(ControlId control, KeyCombo combo, int layer) {
        Integer number = KEY_NUMBER.get(control);
        if (number == null) {
            throw new IllegalArgumentException("controle sem número no aparelho: " + control);
        }
        if (layer < 1 || layer > 3) {
            throw new IllegalArgumentException("camada inválida");
        }
        int type = (layer << 4) | 0x01;
        List<byte[]> out = new ArrayList<>();
        out.add(report(number, type, 1, 0, combo.modifiers(), 0));
        out.add(report(number, type, 1, 1, combo.modifiers(), combo.hidKey()));
        return out;
    }

    /** Sequência completa: camada 1, cada controle, gravar. */
    public static List<byte[]> program(Map<ControlId, KeyCombo> combos) {
        List<byte[]> out = new ArrayList<>();
        out.add(selectLayer(1));
        for (Map.Entry<ControlId, KeyCombo> e : combos.entrySet()) {
            out.addAll(keyReports(e.getKey(), e.getValue(), 1));
        }
        out.add(saveToFlash());
        return out;
    }

    static byte[] report(int... data) {
        byte[] r = new byte[REPORT_LENGTH];
        r[0] = (byte) REPORT_ID;
        for (int i = 0; i < data.length; i++) {
            r[i + 1] = (byte) data[i];
        }
        return r;
    }

    public static String hex(byte[] r, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(count, r.length); i++) {
            sb.append(String.format("%02X", r[i] & 0xFF)).append(i + 1 < count ? " " : "");
        }
        return sb.toString();
    }
}
