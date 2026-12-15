package com.apso.macro.platform;

/** Teclas multimídia padrão. Os códigos são os virtual-key codes documentados do Windows. */
public enum MediaKey {
    VOLUME_UP(0xAF),
    VOLUME_DOWN(0xAE),
    VOLUME_MUTE(0xAD),
    PLAY_PAUSE(0xB3),
    NEXT_TRACK(0xB0),
    PREVIOUS_TRACK(0xB1);

    private final int windowsVirtualKey;

    MediaKey(int windowsVirtualKey) {
        this.windowsVirtualKey = windowsVirtualKey;
    }

    public int windowsVirtualKey() {
        return windowsVirtualKey;
    }
}
