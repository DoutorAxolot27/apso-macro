package com.apso.macro.device;

import java.util.EnumSet;
import java.util.Set;

/**
 * O que um dispositivo comprovadamente suporta. Nada aqui deve ser marcado como
 * verdadeiro só pela aparência do produto: cada item precisa de protocolo confirmado.
 *
 * @param controls          controles que o dispositivo envia
 * @param readsInput        o aplicativo consegue receber eventos dele
 * @param writesMapping     o aplicativo consegue gravar mapeamentos na memória do dispositivo
 * @param rgb               controle de iluminação confirmado
 * @param internalProfiles  perfis guardados no próprio hardware
 */
public record DeviceCapabilities(
        Set<ControlId> controls,
        boolean readsInput,
        boolean writesMapping,
        boolean rgb,
        boolean internalProfiles) {

    public DeviceCapabilities {
        controls = controls == null || controls.isEmpty()
                ? Set.of()
                : Set.copyOf(EnumSet.copyOf(controls));
    }

    /** Capacidades do simulador: todos os controles, só leitura de eventos. */
    public static DeviceCapabilities virtualPad() {
        return new DeviceCapabilities(EnumSet.copyOf(ControlId.PHYSICAL), true, false, false, false);
    }

    public boolean has(ControlId control) {
        return controls.contains(control);
    }
}
