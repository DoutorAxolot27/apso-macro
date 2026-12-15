package com.apso.macro.input;

import com.apso.macro.device.ControlId;

import java.time.Instant;
import java.util.Objects;

/**
 * Evento físico já traduzido para um controle conhecido. Não carrega texto digitado
 * nem códigos de outros teclados.
 */
public record InputEvent(String deviceId, ControlId control, Type type, Instant time) {

    public enum Type {
        /** Tecla pressionada (ou clique do knob). */
        PRESS,
        /** Tecla solta. */
        RELEASE,
        /** Um passo de rotação do knob. */
        ROTATE
    }

    public InputEvent {
        Objects.requireNonNull(deviceId, "deviceId");
        Objects.requireNonNull(control, "control");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(time, "time");
    }

    public static InputEvent of(String deviceId, ControlId control, Type type) {
        return new InputEvent(deviceId, control, type, Instant.now());
    }
}
