package com.apso.macro.device;

import java.util.List;

/**
 * Fonte de dispositivos (simulador, HID, Raw Input...). Implementações avisam
 * conexão e desconexão; quem escuta nunca deve executar ações por causa de uma reconexão.
 */
public interface DeviceProvider {

    /** Nome técnico do provedor, por exemplo "virtual". */
    String providerId();

    /** Dispositivos conhecidos neste momento. */
    List<DeviceDescriptor> devices();

    boolean isConnected(String deviceId);

    void addDeviceListener(DeviceListener listener);

    void removeDeviceListener(DeviceListener listener);

    interface DeviceListener {
        void connected(DeviceDescriptor device);

        void disconnected(DeviceDescriptor device);
    }
}
