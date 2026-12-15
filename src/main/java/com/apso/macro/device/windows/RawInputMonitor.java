package com.apso.macro.device.windows;

import com.apso.macro.device.hid.HidDevicePath;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * Leitura somente-leitura via Windows Raw Input (Fase B).
 * <ul>
 *   <li>Registra teclado, consumer control e system control com RIDEV_INPUTSINK, sem RIDEV_NOLEGACY:
 *       as teclas continuam chegando normalmente ao Windows (nada é bloqueado).</li>
 *   <li>Cada evento vem com o aparelho de origem. Eventos de aparelhos que não passam no filtro
 *       (ex.: o teclado principal) são descartados na hora, sem guardar nada.</li>
 *   <li>Nenhum relatório é enviado ao dispositivo.</li>
 * </ul>
 */
public final class RawInputMonitor implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(RawInputMonitor.class.getName());
    private static final int WM_CLOSE = 0x0010;
    private static final int WM_DESTROY = 0x0002;

    /** Evento lido de um aparelho que passou no filtro. */
    public record RawEvent(Instant time, HidDevicePath device, Kind kind,
                           int virtualKey, int makeCode, boolean pressed, byte[] hidReport) {
        public enum Kind { KEYBOARD, HID, MOUSE }
    }

    /** Uma coleção HID (interface) vista pelo Raw Input. */
    public record InterfaceInfo(HidDevicePath path, int type, int usagePage, int usage) {
    }

    private final Predicate<HidDevicePath> filter;
    private final Consumer<RawEvent> listener;
    private final Map<Long, HidDevicePath> pathCache = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> rejected = new ConcurrentHashMap<>();

    private Thread thread;
    private volatile WinDef.HWND hwnd;
    private volatile String startError;
    private WinUser.WindowProc proc; // referência forte: o callback não pode ser coletado

    public RawInputMonitor(Predicate<HidDevicePath> filter, Consumer<RawEvent> listener) {
        this.filter = filter;
        this.listener = listener;
    }

    public synchronized boolean isRunning() {
        return thread != null && thread.isAlive();
    }

    public synchronized void start() throws IOException {
        if (isRunning()) {
            return;
        }
        startError = null;
        CountDownLatch ready = new CountDownLatch(1);
        thread = new Thread(() -> loop(ready), "apso-macro-rawinput");
        thread.setDaemon(true);
        thread.start();
        try {
            if (!ready.await(3, TimeUnit.SECONDS)) {
                throw new IOException("Raw Input não respondeu");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrompido");
        }
        if (startError != null) {
            throw new IOException(startError);
        }
        LOG.info("Raw Input iniciado (somente leitura)");
    }

    public synchronized void stop() {
        WinDef.HWND h = hwnd;
        if (h != null) {
            User32.INSTANCE.PostMessage(h, WM_CLOSE, null, null);
        }
        if (thread != null) {
            try {
                thread.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            thread = null;
        }
    }

    @Override
    public void close() {
        stop();
    }

    private void loop(CountDownLatch ready) {
        String className = "APSOMacroRawInput" + System.nanoTime();
        WinDef.HMODULE hInst = Kernel32.INSTANCE.GetModuleHandle(null);
        proc = this::windowProc;
        WinUser.WNDCLASSEX wc = new WinUser.WNDCLASSEX();
        wc.hInstance = hInst;
        wc.lpfnWndProc = proc;
        wc.lpszClassName = className;
        boolean registered = false;
        try {
            if (User32.INSTANCE.RegisterClassEx(wc).intValue() == 0) {
                startError = "RegisterClassEx falhou: " + Native.getLastError();
                return;
            }
            registered = true;
            // Janela comum, nunca mostrada (sem WS_VISIBLE). HWND_MESSAGE via JNA dava erro 1400.
            hwnd = User32.INSTANCE.CreateWindowEx(0, className, "APSO Macro Raw Input", 0,
                    0, 0, 0, 0, null, null, hInst, null);
            if (hwnd == null) {
                startError = "CreateWindowEx falhou: " + Native.getLastError();
                return;
            }
            if (!register(hwnd, RawInputApi.RIDEV_INPUTSINK)) {
                startError = "RegisterRawInputDevices falhou: " + Native.getLastError();
                User32.INSTANCE.DestroyWindow(hwnd);
                hwnd = null;
                return;
            }
            ready.countDown();
            WinUser.MSG msg = new WinUser.MSG();
            while (User32.INSTANCE.GetMessage(msg, null, 0, 0) > 0) {
                User32.INSTANCE.TranslateMessage(msg);
                User32.INSTANCE.DispatchMessage(msg);
            }
        } catch (RuntimeException | Error e) {
            startError = String.valueOf(e);
        } finally {
            register(null, RawInputApi.RIDEV_REMOVE);
            hwnd = null;
            if (registered) {
                User32.INSTANCE.UnregisterClass(className, hInst);
            }
            ready.countDown();
            LOG.info("Raw Input parado");
        }
    }

    /** Teclado (0x01/0x06), consumer control (0x0C/0x01), system control (0x01/0x80) e mouse (0x01/0x02). */
    private static boolean register(WinDef.HWND target, int flags) {
        RawInputApi.RAWINPUTDEVICE[] devs =
                (RawInputApi.RAWINPUTDEVICE[]) new RawInputApi.RAWINPUTDEVICE().toArray(4);
        int[][] usages = {{0x01, 0x06}, {0x0C, 0x01}, {0x01, 0x80}, {0x01, 0x02}};
        for (int i = 0; i < 4; i++) {
            devs[i].usUsagePage = (short) usages[i][0];
            devs[i].usUsage = (short) usages[i][1];
            devs[i].dwFlags = flags;
            devs[i].hwndTarget = target;
            devs[i].write();
        }
        return RawInputApi.INSTANCE.RegisterRawInputDevices(devs, 4, devs[0].size());
    }

    private WinDef.LRESULT windowProc(WinDef.HWND h, int msg, WinDef.WPARAM wParam, WinDef.LPARAM lParam) {
        switch (msg) {
            case RawInputApi.WM_INPUT -> {
                try {
                    handleInput(new Pointer(lParam.longValue()));
                } catch (RuntimeException e) {
                    LOG.warning("Falha lendo Raw Input: " + e);
                }
            }
            case WM_CLOSE -> {
                User32.INSTANCE.DestroyWindow(h);
                return new WinDef.LRESULT(0);
            }
            case WM_DESTROY -> {
                User32.INSTANCE.PostQuitMessage(0);
                return new WinDef.LRESULT(0);
            }
            default -> {
            }
        }
        return User32.INSTANCE.DefWindowProc(h, msg, wParam, lParam);
    }

    /** Contadores de diagnóstico (só números, nada do conteúdo). */
    public final java.util.concurrent.atomic.AtomicLong received = new java.util.concurrent.atomic.AtomicLong();
    public final java.util.concurrent.atomic.AtomicLong noDevice = new java.util.concurrent.atomic.AtomicLong();
    public final java.util.concurrent.atomic.AtomicLong otherDevice = new java.util.concurrent.atomic.AtomicLong();
    public final java.util.concurrent.atomic.AtomicLong readErrors = new java.util.concurrent.atomic.AtomicLong();

    public String stats() {
        return "WM_INPUT=" + received.get() + " semAparelho=" + noDevice.get() + " outrosAparelhos="
                + otherDevice.get() + " errosLeitura=" + readErrors.get();
    }

    private void handleInput(Pointer hRawInput) {
        received.incrementAndGet();
        int header = RawInputApi.HEADER_SIZE;
        IntByReference size = new IntByReference();
        RawInputApi.INSTANCE.GetRawInputData(hRawInput, RawInputApi.RID_INPUT, null, size, header);
        if (size.getValue() <= 0) {
            readErrors.incrementAndGet();
            return;
        }
        Memory buf = new Memory(size.getValue());
        int read = RawInputApi.INSTANCE.GetRawInputData(hRawInput, RawInputApi.RID_INPUT, buf, size, header);
        if (read <= 0) {
            readErrors.incrementAndGet();
            return;
        }
        int type = buf.getInt(0);
        Pointer hDevice = buf.getPointer(8);
        if (hDevice == null) {
            noDevice.incrementAndGet();
            return;
        }
        // Filtro de privacidade: tudo que não é do aparelho escolhido é descartado aqui.
        HidDevicePath path = accepted(hDevice);
        if (path == null) {
            otherDevice.incrementAndGet();
            return;
        }
        RawEvent event;
        if (type == RawInputApi.RIM_TYPEKEYBOARD) {
            int makeCode = buf.getShort(header) & 0xFFFF;
            int flags = buf.getShort(header + 2) & 0xFFFF;
            int vkey = buf.getShort(header + 6) & 0xFFFF;
            boolean pressed = (flags & RawInputApi.RI_KEY_BREAK) == 0;
            event = new RawEvent(Instant.now(), path, RawEvent.Kind.KEYBOARD, vkey, makeCode, pressed, new byte[0]);
        } else if (type == RawInputApi.RIM_TYPEHID) {
            int sizeHid = buf.getInt(header);
            int count = buf.getInt(header + 4);
            int len = (int) Math.min((long) sizeHid * count, 64);
            byte[] report = len <= 0 ? new byte[0] : buf.getByteArray(header + 8, len);
            event = new RawEvent(Instant.now(), path, RawEvent.Kind.HID, 0, 0, true, report);
        } else if (type == RawInputApi.RIM_TYPEMOUSE) {
            // RAWMOUSE: usFlags(2) pad(2) usButtonFlags(2) usButtonData(2) ulRawButtons(4) lLastX(4) lLastY(4)
            int buttonFlags = buf.getShort(header + 4) & 0xFFFF;
            int buttonData = buf.getShort(header + 6);
            int dx = buf.getInt(header + 12);
            int dy = buf.getInt(header + 16);
            if (buttonFlags == 0 && dx == 0 && dy == 0) {
                return;
            }
            byte[] move = java.nio.ByteBuffer.allocate(8).putInt(dx).putInt(dy).array();
            event = new RawEvent(Instant.now(), path, RawEvent.Kind.MOUSE, buttonFlags, buttonData, true, move);
        } else {
            return;
        }
        listener.accept(event);
    }

    private HidDevicePath accepted(Pointer hDevice) {
        if (hDevice == null) {
            return null; // entrada injetada (ex.: SendInput), sem aparelho
        }
        long key = Pointer.nativeValue(hDevice);
        if (rejected.containsKey(key)) {
            return null;
        }
        HidDevicePath p = pathCache.get(key);
        if (p == null) {
            p = pathOf(hDevice);
            if (p == null || !filter.test(p)) {
                rejected.put(key, Boolean.TRUE);
                return null;
            }
            pathCache.put(key, p);
        }
        return p;
    }

    static HidDevicePath pathOf(Pointer hDevice) {
        IntByReference chars = new IntByReference();
        RawInputApi.INSTANCE.GetRawInputDeviceInfoW(hDevice, RawInputApi.RIDI_DEVICENAME, null, chars);
        if (chars.getValue() <= 0) {
            return null;
        }
        Memory name = new Memory((chars.getValue() + 1L) * 2);
        name.clear();
        if (RawInputApi.INSTANCE.GetRawInputDeviceInfoW(hDevice, RawInputApi.RIDI_DEVICENAME, name, chars) < 0) {
            return null;
        }
        return HidDevicePath.parse(name.getWideString(0)).orElse(null);
    }

    /** Lista as interfaces que passam no filtro. Não abre nem envia nada ao dispositivo. */
    public static List<InterfaceInfo> listInterfaces(Predicate<HidDevicePath> filter) {
        int entry = 2 * Native.POINTER_SIZE;
        IntByReference count = new IntByReference();
        RawInputApi.INSTANCE.GetRawInputDeviceList(null, count, entry);
        List<InterfaceInfo> out = new ArrayList<>();
        if (count.getValue() <= 0) {
            return out;
        }
        Memory list = new Memory((long) count.getValue() * entry);
        int got = RawInputApi.INSTANCE.GetRawInputDeviceList(list, count, entry);
        for (int i = 0; i < got; i++) {
            Pointer h = list.getPointer((long) i * entry);
            int type = list.getInt((long) i * entry + Native.POINTER_SIZE);
            HidDevicePath path = pathOf(h);
            if (path == null || !filter.test(path)) {
                continue;
            }
            int page = 0;
            int usage = 0;
            if (type == RawInputApi.RIM_TYPEKEYBOARD) {
                page = 0x01;
                usage = 0x06;
            } else if (type == RawInputApi.RIM_TYPEMOUSE) {
                page = 0x01;
                usage = 0x02;
            } else {
                Memory info = new Memory(32);
                info.clear();
                info.setInt(0, 32);
                IntByReference sz = new IntByReference(32);
                if (RawInputApi.INSTANCE.GetRawInputDeviceInfoW(h, RawInputApi.RIDI_DEVICEINFO, info, sz) > 0) {
                    page = info.getShort(8 + 12) & 0xFFFF;
                    usage = info.getShort(8 + 14) & 0xFFFF;
                }
            }
            out.add(new InterfaceInfo(path, type, page, usage));
        }
        out.sort(Comparator.comparingInt(a -> a.path().sortKey()));
        return out;
    }
}
