package com.apso.macro.profile;

import com.apso.macro.action.Binding;
import com.apso.macro.device.ControlId;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Perfil: nome e uma ação para cada controle. As chaves de {@code bindings} são nomes de
 * {@link ControlId} ("K1", "KNOB_CW"...). Instâncias guardadas no {@link ProfileManager}
 * não são alteradas: a edição sempre trabalha numa cópia ({@link #copy()}).
 */
public final class Profile {

    public static final int SCHEMA_VERSION = 1;

    private int schemaVersion = SCHEMA_VERSION;
    private String id;
    private String name;
    /** Cor do perfil ("#RRGGBB"), mostrada no ícone perto do relógio e no aviso de troca. Opcional. */
    private String color;
    private LinkedHashMap<String, Binding> bindings = new LinkedHashMap<>();

    /** Cores sugeridas; perfis sem cor ganham uma delas pelo id. */
    public static final java.util.List<String> PALETTE = java.util.List.of(
            "#2ECC71", "#3498DB", "#FF6FB5", "#F39C12", "#9B59B6", "#E74C3C", "#1ABC9C", "#F1C40F");
    public static final java.util.regex.Pattern COLOR = java.util.regex.Pattern.compile("^#[0-9A-Fa-f]{6}$");

    /** Usado pelo Gson. */
    Profile() {
    }

    public Profile(String id, String name) {
        this.id = id;
        this.name = name;
        normalize();
    }

    public int schemaVersion() {
        return schemaVersion;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    /** Cor gravada, ou null. */
    public String color() {
        return color;
    }

    /** Cor para mostrar: a gravada (se válida) ou uma da paleta, sempre a mesma para o mesmo id. */
    public String displayColor() {
        if (color != null && COLOR.matcher(color).matches()) {
            return color.toUpperCase(java.util.Locale.ROOT);
        }
        int i = Math.floorMod(id == null ? 0 : id.hashCode(), PALETTE.size());
        return PALETTE.get(i);
    }

    public Profile withColor(String newColor) {
        Profile p = copy();
        p.color = newColor == null ? null : newColor.toUpperCase(java.util.Locale.ROOT);
        return p;
    }

    public Map<String, Binding> rawBindings() {
        return bindings == null ? Map.of() : bindings;
    }

    public Binding binding(ControlId control) {
        Binding b = bindings == null ? null : bindings.get(control.name());
        return b == null || b.type() == null ? Binding.none() : b;
    }

    public Profile withId(String newId) {
        Profile p = copy();
        p.id = newId;
        return p;
    }

    public Profile withName(String newName) {
        Profile p = copy();
        p.name = newName;
        return p;
    }

    public Profile withBinding(ControlId control, Binding binding) {
        Profile p = copy();
        p.bindings.put(control.name(), binding == null ? Binding.none() : binding);
        return p;
    }

    public Profile copy() {
        Profile p = new Profile();
        p.schemaVersion = schemaVersion;
        p.id = id;
        p.name = name;
        p.color = color;
        p.bindings = new LinkedHashMap<>(rawBindings());
        return p;
    }

    /**
     * Preenche controles ausentes com NONE e coloca as chaves na ordem dos controles.
     * Chaves desconhecidas são mantidas para que o validador possa recusá-las.
     */
    public Profile normalize() {
        LinkedHashMap<String, Binding> ordered = new LinkedHashMap<>();
        Map<String, Binding> source = rawBindings();
        for (ControlId c : ControlId.values()) {
            Binding b = source.get(c.name());
            if (c.isChord()) {
                // Combinações só entram no arquivo quando têm ação.
                if (b != null && b.type() != null && !b.isNone()) {
                    ordered.put(c.name(), b);
                }
                continue;
            }
            ordered.put(c.name(), b == null ? Binding.none() : b);
        }
        for (Map.Entry<String, Binding> e : source.entrySet()) {
            if (ControlId.parse(e.getKey()).map(ControlId::isChord).orElse(false)) {
                continue;
            }
            ordered.putIfAbsent(e.getKey(), e.getValue());
        }
        bindings = ordered;
        schemaVersion = SCHEMA_VERSION;
        return this;
    }

    @Override
    public String toString() {
        return name;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Profile other)) {
            return false;
        }
        return schemaVersion == other.schemaVersion
                && java.util.Objects.equals(id, other.id)
                && java.util.Objects.equals(name, other.name)
                && java.util.Objects.equals(color, other.color)
                && java.util.Objects.equals(rawBindings(), other.rawBindings());
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(schemaVersion, id, name, color, rawBindings());
    }
}
