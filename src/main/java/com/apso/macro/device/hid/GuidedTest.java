package com.apso.macro.device.hid;

import com.apso.macro.device.ControlId;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Teste guiado do mapeamento (B2): pede um controle por vez e anota o que o aparelho mandou.
 * Só guarda sinais já filtrados (deste MacroPad); não sabe nada de Raw Input nem de JavaFX.
 */
public final class GuidedTest {

    public static final List<ControlId> STEPS = List.of(
            ControlId.K1, ControlId.K2, ControlId.K3, ControlId.K4, ControlId.K5, ControlId.K6,
            ControlId.KNOB_CW, ControlId.KNOB_CCW, ControlId.KNOB_PRESS);

    private final Map<ControlId, Set<String>> results = new EnumMap<>(ControlId.class);
    private int index = -1;

    /** Começa (ou recomeça) do primeiro controle, apagando o que foi anotado. */
    public void start() {
        results.clear();
        index = 0;
    }

    public boolean isRunning() {
        return index >= 0 && index < STEPS.size();
    }

    public boolean isDone() {
        return index >= STEPS.size();
    }

    /** Controle pedido agora, ou null se o teste não está rodando. */
    public ControlId current() {
        return isRunning() ? STEPS.get(index) : null;
    }

    /** Posição atual, começando em 1. */
    public int position() {
        return index + 1;
    }

    /**
     * Anota um sinal no controle atual. Repetições do mesmo sinal (tecla segurada, knob girado
     * mais de um passo) contam uma vez só.
     *
     * @return true se era um sinal novo para este controle
     */
    public boolean record(String signal) {
        if (!isRunning() || signal == null || signal.isBlank()) {
            return false;
        }
        return results.computeIfAbsent(current(), c -> new LinkedHashSet<>()).add(signal);
    }

    /** Fecha o controle atual (com ou sem sinais) e vai para o próximo. */
    public void next() {
        if (isRunning()) {
            results.computeIfAbsent(current(), c -> new LinkedHashSet<>());
            index++;
        }
    }

    /** Volta um controle e apaga o que foi anotado nele, para refazer. */
    public void back() {
        if (index > 0) {
            index = Math.min(index, STEPS.size()) - 1;
            results.remove(STEPS.get(index));
        }
    }

    /** Sinais anotados para o controle; vazio se ele não mandou nada ou ainda não foi testado. */
    public List<String> signals(ControlId control) {
        Set<String> s = results.get(control);
        return s == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(s));
    }

    /** Se o controle já foi testado (mesmo que não tenha mandado nada). */
    public boolean tested(ControlId control) {
        return results.containsKey(control);
    }

    /** Tabela em Markdown para colar no docs/hardware.md. */
    public String markdown(Map<ControlId, String> names, String nothing) {
        StringBuilder sb = new StringBuilder("| Controle | Envia |\n| --- | --- |\n");
        for (ControlId c : STEPS) {
            if (!tested(c)) {
                continue;
            }
            List<String> s = signals(c);
            sb.append("| ").append(names.getOrDefault(c, c.name())).append(" | ")
                    .append(s.isEmpty() ? nothing : String.join(" + ", s)).append(" |\n");
        }
        return sb.toString();
    }
}
