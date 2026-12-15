package com.apso.macro.device;

import java.util.Optional;

/**
 * Controles físicos conhecidos de um MacroPad de seis teclas com knob.
 * KNOB_PRESS é opcional: o dispositivo real pode não ter clique no knob.
 */
public enum ControlId {
    K1(Kind.KEY),
    K2(Kind.KEY),
    K3(Kind.KEY),
    K4(Kind.KEY),
    K5(Kind.KEY),
    K6(Kind.KEY),
    KNOB_CW(Kind.ROTATION),
    KNOB_CCW(Kind.ROTATION),
    KNOB_PRESS(Kind.KEY),
    // Duas teclas apertadas juntas (até ~0,25 s de diferença).
    K1_K2(Kind.CHORD),
    K1_K3(Kind.CHORD),
    K1_K4(Kind.CHORD),
    K1_K5(Kind.CHORD),
    K1_K6(Kind.CHORD),
    K2_K3(Kind.CHORD),
    K2_K4(Kind.CHORD),
    K2_K5(Kind.CHORD),
    K2_K6(Kind.CHORD),
    K3_K4(Kind.CHORD),
    K3_K5(Kind.CHORD),
    K3_K6(Kind.CHORD),
    K4_K5(Kind.CHORD),
    K4_K6(Kind.CHORD),
    K5_K6(Kind.CHORD);

    public enum Kind { KEY, ROTATION, CHORD }

    /** Os 9 controles físicos (sem as combinações). */
    public static final java.util.List<ControlId> PHYSICAL = java.util.List.of(K1, K2, K3, K4, K5, K6,
            KNOB_CW, KNOB_CCW, KNOB_PRESS);
    /** As 6 teclas que podem formar combinações. */
    public static final java.util.List<ControlId> KEYS = java.util.List.of(K1, K2, K3, K4, K5, K6);

    private final Kind kind;

    ControlId(Kind kind) {
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public boolean isKnob() {
        return this == KNOB_CW || this == KNOB_CCW || this == KNOB_PRESS;
    }

    public boolean isChord() {
        return kind == Kind.CHORD;
    }

    /** As duas teclas de uma combinação, ou lista vazia. */
    public java.util.List<ControlId> chordKeys() {
        if (!isChord()) {
            return java.util.List.of();
        }
        String[] parts = name().split("_");
        return java.util.List.of(valueOf(parts[0]), valueOf(parts[1]));
    }

    /** A combinação de duas teclas diferentes (em qualquer ordem). */
    public static Optional<ControlId> chord(ControlId a, ControlId b) {
        if (a == b || !KEYS.contains(a) || !KEYS.contains(b)) {
            return Optional.empty();
        }
        ControlId lo = a.ordinal() < b.ordinal() ? a : b;
        ControlId hi = lo == a ? b : a;
        return parse(lo.name() + "_" + hi.name());
    }

    public static Optional<ControlId> parse(String name) {
        if (name == null) {
            return Optional.empty();
        }
        for (ControlId id : values()) {
            if (id.name().equals(name)) {
                return Optional.of(id);
            }
        }
        return Optional.empty();
    }
}
