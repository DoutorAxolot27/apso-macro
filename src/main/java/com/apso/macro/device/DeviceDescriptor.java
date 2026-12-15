package com.apso.macro.device;

import java.util.Objects;

/**
 * Identificação de um dispositivo. VID e PID ficam nulos enquanto forem desconhecidos;
 * nunca preencher com valores presumidos.
 *
 * @param id           identificador estável dentro do aplicativo
 * @param name         nome para exibir
 * @param kind         origem do dispositivo
 * @param vendorId     VID USB, ou null se desconhecido
 * @param productId    PID USB, ou null se desconhecido
 * @param capabilities capacidades confirmadas
 */
public record DeviceDescriptor(
        String id,
        String name,
        Kind kind,
        Integer vendorId,
        Integer productId,
        DeviceCapabilities capabilities) {

    public enum Kind { VIRTUAL, HID }

    public DeviceDescriptor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(capabilities, "capabilities");
    }

    public String usbIdText() {
        if (vendorId == null || productId == null) {
            return null;
        }
        return String.format("VID_%04X&PID_%04X", vendorId, productId);
    }
}
