package com.apso.macro.device.windows;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;

/** Funções de Raw Input da user32 que o jna-platform não expõe. Só leitura. */
interface RawInputApi extends StdCallLibrary {

    RawInputApi INSTANCE = Native.load("user32", RawInputApi.class);

    int WM_INPUT = 0x00FF;
    int RID_INPUT = 0x10000003;
    int RIDI_DEVICENAME = 0x20000007;
    int RIDI_DEVICEINFO = 0x2000000B;
    int RIM_TYPEMOUSE = 0;
    int RIM_TYPEKEYBOARD = 1;
    int RIM_TYPEHID = 2;
    int RIDEV_REMOVE = 0x00000001;
    int RIDEV_INPUTSINK = 0x00000100;
    int RI_KEY_BREAK = 0x0001;

    /** Tamanho do RAWINPUTHEADER: dwType, dwSize, hDevice, wParam. */
    int HEADER_SIZE = 8 + 2 * Native.POINTER_SIZE;

    @Structure.FieldOrder({"usUsagePage", "usUsage", "dwFlags", "hwndTarget"})
    class RAWINPUTDEVICE extends Structure {
        public short usUsagePage;
        public short usUsage;
        public int dwFlags;
        public WinDef.HWND hwndTarget;
    }

    boolean RegisterRawInputDevices(RAWINPUTDEVICE[] devices, int count, int size);

    int GetRawInputData(Pointer hRawInput, int command, Pointer data, IntByReference size, int headerSize);

    int GetRawInputDeviceInfoW(Pointer device, int command, Pointer data, IntByReference size);

    int GetRawInputDeviceList(Pointer list, IntByReference count, int entrySize);
}
