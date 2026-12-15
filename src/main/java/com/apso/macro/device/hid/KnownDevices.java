package com.apso.macro.device.hid;

/** Dispositivos identificados por leitura real (ver docs/hardware.md). */
public final class KnownDevices {

    /**
     * MacroPad Mini 6-key: confirmado em 15/12/2026 desconectando o cabo (este ID sumiu da lista).
     * VID_1A2C&PID_2D43 é o teclado principal do usuário e nunca deve ser lido.
     */
    public static final int MINI6_VID = 0x1189;
    public static final int MINI6_PID = 0x8890;

    private KnownDevices() {
    }

    public static boolean isMini6(HidDevicePath p) {
        return p != null && p.matches(MINI6_VID, MINI6_PID);
    }
}
