package com.apso.macro.device.hid;

import com.apso.macro.device.ControlId;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * O que cada controle do MacroPad manda, aprendido pelo Teste guiado (B3, Modo 2).
 * Guarda só o sinal de disparo de cada controle: para teclas, a última tecla que não é modificador
 * (Ctrl+Shift+Alt+1 vira "MI_00 1 (VK 0x31)"); para mídia e mouse, o próprio sinal.
 * Fica em devices/mini6-mapping.json; nunca contém nada de outros teclados.
 */
public final class LearnedMapping {

    public static final int SCHEMA_VERSION = 1;
    private static final Pattern VK = Pattern.compile("\\(VK 0x([0-9A-Fa-f]{2})\\)");

    public int schemaVersion = SCHEMA_VERSION;
    public int vendorId = KnownDevices.MINI6_VID;
    public int productId = KnownDevices.MINI6_PID;
    public String learnedAt;
    /** Nome do controle (K1...) → sinal de disparo. */
    public Map<String, String> controls = new LinkedHashMap<>();

    /** Monta o mapa a partir de um teste guiado; controles sem sinal ficam de fora. */
    public static LearnedMapping fromGuided(GuidedTest test, String learnedAt) {
        LearnedMapping m = new LearnedMapping();
        m.learnedAt = learnedAt;
        for (ControlId c : GuidedTest.STEPS) {
            String trigger = trigger(test.signals(c));
            if (trigger != null) {
                m.controls.put(c.name(), trigger);
            }
        }
        return m;
    }

    /** Último sinal que não é modificador; se só houver modificadores, null. */
    static String trigger(List<String> signals) {
        String last = null;
        for (String s : signals) {
            if (!isModifier(s)) {
                last = s;
            }
        }
        return last;
    }

    /** Ctrl, Shift, Alt e Win (inclusive as versões esquerda/direita). */
    public static boolean isModifier(String signal) {
        Integer vk = vkOf(signal);
        if (vk == null) {
            return false;
        }
        return vk == 0x10 || vk == 0x11 || vk == 0x12 || vk == 0x5B || vk == 0x5C || (vk >= 0xA0 && vk <= 0xA5);
    }

    public static Integer vkOf(String signal) {
        if (signal == null) {
            return null;
        }
        Matcher m = VK.matcher(signal);
        return m.find() ? Integer.parseInt(m.group(1), 16) : null;
    }

    /**
     * Sinais que já fazem algo no Windows sozinhos (mídia e mouse). Uma ação do app nesses controles
     * somaria com o efeito do aparelho, por isso eles ficam com o aparelho.
     */
    public static boolean isNative(String signal) {
        return signal != null && vkOf(signal) == null;
    }

    /** Controles que mandam o mesmo sinal: o app não consegue separar um do outro. */
    public List<List<ControlId>> duplicates() {
        Map<String, List<ControlId>> bySignal = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : controls.entrySet()) {
            ControlId c = ControlId.parse(e.getKey()).orElse(null);
            if (c != null) {
                bySignal.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(c);
            }
        }
        List<List<ControlId>> out = new ArrayList<>();
        bySignal.values().stream().filter(l -> l.size() > 1).forEach(out::add);
        return out;
    }

    /** Sinal de disparo → controle, só com os controles que o app usa (sem nativos nem duplicados). */
    public Map<String, ControlId> usable() {
        Map<String, ControlId> out = new HashMap<>();
        Map<String, Integer> count = new HashMap<>();
        controls.values().forEach(v -> count.merge(v, 1, Integer::sum));
        for (Map.Entry<String, String> e : controls.entrySet()) {
            String sig = e.getValue();
            if (isNative(sig) || count.getOrDefault(sig, 0) > 1) {
                continue;
            }
            ControlId.parse(e.getKey()).ifPresent(c -> out.put(sig, c));
        }
        return out;
    }

    /** Controles que ficam com o efeito do próprio aparelho (mídia/mouse). */
    public List<ControlId> nativeControls() {
        List<ControlId> out = new ArrayList<>();
        controls.forEach((k, v) -> {
            if (isNative(v)) {
                ControlId.parse(k).ifPresent(out::add);
            }
        });
        return out;
    }
}
