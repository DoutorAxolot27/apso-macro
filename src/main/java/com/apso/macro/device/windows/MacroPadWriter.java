package com.apso.macro.device.windows;

import com.apso.macro.device.hid.HidDevicePath;
import com.apso.macro.device.hid.KnownDevices;
import com.apso.macro.device.hid.MiniKeyboardProtocol;
import com.sun.jna.Library;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;

import java.io.IOException;
import java.util.List;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * Envia relatórios de configuração para a interface do fabricante (MI_01) do MacroPad 1189:8890.
 * Só abre esse caminho, confere o formato do relatório (report ID 3, 65 bytes) antes de mandar
 * qualquer coisa e só manda relatórios montados por {@link MiniKeyboardProtocol}.
 */
public final class MacroPadWriter {

    private static final Logger LOG = Logger.getLogger(MacroPadWriter.class.getName());

    interface Hid extends Library {
        Hid INSTANCE = Native.load("hid", Hid.class);

        boolean HidD_GetPreparsedData(WinNT.HANDLE device, PointerByReference data);

        boolean HidD_FreePreparsedData(Pointer data);

        int HidP_GetCaps(Pointer data, Pointer caps);
    }

    private MacroPadWriter() {
    }

    /** O caminho da interface do fabricante do MacroPad conectado, se houver. */
    public static java.util.Optional<String> vendorInterface() {
        Predicate<HidDevicePath> mini = KnownDevices::isMini6;
        return RawInputMonitor.listInterfaces(mini).stream()
                .filter(i -> i.usagePage() == 0xFF00 && Integer.valueOf(1).equals(i.path().iface()))
                .map(i -> i.path().raw())
                .findFirst();
    }

    /** Envia a sequência inteira. Para no primeiro erro. */
    public static void send(List<byte[]> reports) throws IOException {
        for (byte[] r : reports) {
            if (r.length != MiniKeyboardProtocol.REPORT_LENGTH || (r[0] & 0xFF) != MiniKeyboardProtocol.REPORT_ID) {
                throw new IOException("relatório fora do formato");
            }
        }
        String path = vendorInterface().orElseThrow(() -> new IOException("MacroPad não encontrado"));
        String lower = path.toLowerCase(java.util.Locale.ROOT);
        if (!lower.contains("vid_1189&pid_8890&mi_01")) {
            throw new IOException("interface inesperada");
        }
        WinNT.HANDLE h = Kernel32.INSTANCE.CreateFile(path, WinNT.GENERIC_READ | WinNT.GENERIC_WRITE,
                WinNT.FILE_SHARE_READ | WinNT.FILE_SHARE_WRITE, null, WinNT.OPEN_EXISTING, 0, null);
        if (WinNT.INVALID_HANDLE_VALUE.equals(h)) {
            throw new IOException("não foi possível abrir o MacroPad (erro " + Kernel32.INSTANCE.GetLastError()
                    + "). Feche o MINI KeyBoard e tente de novo.");
        }
        try {
            checkCaps(h);
            for (byte[] r : reports) {
                IntByReference written = new IntByReference();
                boolean ok = Kernel32.INSTANCE.WriteFile(h, r, r.length, written, null);
                if (!ok || written.getValue() != r.length) {
                    throw new IOException("falha ao enviar (erro " + Kernel32.INSTANCE.GetLastError() + ")");
                }
                LOG.info("MacroPad <- " + MiniKeyboardProtocol.hex(r, 9));
                sleep(30);
            }
        } finally {
            Kernel32.INSTANCE.CloseHandle(h);
        }
    }

    /** Confere que a saída da interface é de 65 bytes (report ID + 64), como no protocolo lido. */
    private static void checkCaps(WinNT.HANDLE h) throws IOException {
        PointerByReference pp = new PointerByReference();
        if (!Hid.INSTANCE.HidD_GetPreparsedData(h, pp)) {
            throw new IOException("não foi possível ler o formato do MacroPad");
        }
        try {
            Memory caps = new Memory(64);
            caps.clear();
            Hid.INSTANCE.HidP_GetCaps(pp.getValue(), caps);
            int usage = caps.getShort(0) & 0xFFFF;
            int page = caps.getShort(2) & 0xFFFF;
            int out = caps.getShort(6) & 0xFFFF;
            if (page != 0xFF00 || usage != 0x0001 || out != MiniKeyboardProtocol.REPORT_LENGTH) {
                throw new IOException(String.format("formato inesperado (page %04X, usage %04X, saída %d)", page, usage, out));
            }
        } finally {
            Hid.INSTANCE.HidD_FreePreparsedData(pp.getValue());
        }
    }

    private static void sleep(long ms) throws IOException {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrompido");
        }
    }
}
