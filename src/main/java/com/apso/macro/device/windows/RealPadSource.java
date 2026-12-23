package com.apso.macro.device.windows;

import com.apso.macro.device.ControlId;
import com.apso.macro.device.hid.LearnedMapping;
import com.apso.macro.input.InputEvent;
import com.apso.macro.input.InputEventSource;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Transforma eventos do MacroPad real em {@link InputEvent}s usando o mapa aprendido no Teste guiado.
 * Só usa controles com sinal próprio e que não são de mídia/mouse (esses já agem no Windows sozinhos).
 * Não bloqueia nada: quem esconde F13–F24 dos outros programas é o {@link PadKeyHider}.
 */
public final class RealPadSource implements InputEventSource, Consumer<RawInputMonitor.RawEvent> {

    public static final String DEVICE_ID = "mini6-1189-8890";

    private final List<Consumer<InputEvent>> listeners = new CopyOnWriteArrayList<>();
    private volatile Map<String, ControlId> bySignal = Map.of();
    /** Controle apertado por tecla de mídia em cada interface (para o "soltou"). */
    private final Map<String, ControlId> hidHeld = new ConcurrentHashMap<>();
    private volatile boolean started;

    public void setMapping(LearnedMapping mapping) {
        bySignal = mapping == null ? Map.of() : Map.copyOf(mapping.usable());
        hidHeld.clear();
    }

    /** Quantos controles estão ligados às ações. */
    public int activeControls() {
        return bySignal.size();
    }

    @Override
    public void addInputListener(Consumer<InputEvent> listener) {
        listeners.add(listener);
    }

    @Override
    public void removeInputListener(Consumer<InputEvent> listener) {
        listeners.remove(listener);
    }

    @Override
    public void start() {
        started = true;
    }

    @Override
    public void close() {
        started = false;
    }

    @Override
    public void accept(RawInputMonitor.RawEvent e) {
        if (!started || bySignal.isEmpty()) {
            return;
        }
        switch (e.kind()) {
            case KEYBOARD -> {
                ControlId c = bySignal.get(RawSignals.keyboard(e));
                if (c != null) {
                    press(c, e.pressed());
                }
            }
            case HID -> {
                String where = e.device().interfaceLabel();
                if (RawSignals.isRelease(e)) {
                    ControlId c = hidHeld.remove(where);
                    if (c != null) {
                        press(c, false);
                    }
                    return;
                }
                ControlId c = bySignal.get(RawSignals.pressed(e));
                if (c != null) {
                    hidHeld.put(where, c);
                    press(c, true);
                }
            }
            case MOUSE -> {
                ControlId c = bySignal.get(RawSignals.pressed(e));
                if (c != null) {
                    press(c, true);
                    press(c, false);
                }
            }
        }
    }

    private void press(ControlId c, boolean down) {
        InputEvent.Type type;
        if (c.kind() == ControlId.Kind.ROTATION) {
            if (!down) {
                return;
            }
            type = InputEvent.Type.ROTATE;
        } else {
            type = down ? InputEvent.Type.PRESS : InputEvent.Type.RELEASE;
        }
        InputEvent ev = InputEvent.of(DEVICE_ID, c, type);
        for (Consumer<InputEvent> l : listeners) {
            l.accept(ev);
        }
    }
}
