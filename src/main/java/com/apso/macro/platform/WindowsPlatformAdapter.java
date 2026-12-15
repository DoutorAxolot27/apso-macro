package com.apso.macro.platform;

import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;

import java.io.IOException;
import java.nio.file.Path;

/** Windows 10/11: pasta em %LOCALAPPDATA% e teclas de mídia via SendInput (sem privilégios de administrador). */
public class WindowsPlatformAdapter extends GenericPlatformAdapter {

    private static final int KEYEVENTF_EXTENDEDKEY = 0x0001;
    private static final int KEYEVENTF_KEYUP = 0x0002;
    private static final int KEYEVENTF_UNICODE = 0x0004;

    @Override
    public String name() {
        return "Windows";
    }

    @Override
    public Path defaultDataDir() {
        String local = System.getenv("LOCALAPPDATA");
        Path base = local != null && !local.isBlank()
                ? Path.of(local)
                : Path.of(System.getProperty("user.home"), "AppData", "Local");
        return base.resolve("APSO").resolve("Macro");
    }

    @Override
    public boolean supportsMediaKeys() {
        return true;
    }

    @Override
    public boolean supportsShortcuts() {
        return true;
    }

    /** Ctrl, Shift, Alt, Win esquerdo e direito. */
    private static final int[] HELD_CHECK = {0x10, 0x11, 0x12, 0x5B, 0x5C};
    private static final long RELEASE_WAIT_MS = 1500;

    @Override
    public void sendShortcut(Shortcut shortcut) throws IOException {
        // O MacroPad manda Ctrl+Shift+Alt+número: a ação roda enquanto esses modificadores ainda
        // estão apertados. Espera soltarem para o atalho sair limpo.
        waitModifiersReleased();
        java.util.List<int[]> seq = new java.util.ArrayList<>(); // {vk, up}
        for (int m : shortcut.modifiers()) {
            seq.add(new int[]{m, 0});
        }
        seq.add(new int[]{shortcut.key(), 0});
        seq.add(new int[]{shortcut.key(), 1});
        for (int i = shortcut.modifiers().size() - 1; i >= 0; i--) {
            seq.add(new int[]{shortcut.modifiers().get(i), 1});
        }
        WinUser.INPUT[] inputs = (WinUser.INPUT[]) new WinUser.INPUT().toArray(seq.size());
        for (int i = 0; i < seq.size(); i++) {
            int vk = seq.get(i)[0];
            WinUser.INPUT in = inputs[i];
            in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
            in.input.setType("ki");
            in.input.ki.wVk = new WinDef.WORD(vk);
            in.input.ki.wScan = new WinDef.WORD(0);
            in.input.ki.time = new WinDef.DWORD(0);
            in.input.ki.dwExtraInfo = new com.sun.jna.platform.win32.BaseTSD.ULONG_PTR(0);
            int flags = (shortcut.isExtended(vk) ? KEYEVENTF_EXTENDEDKEY : 0) | (seq.get(i)[1] == 1 ? KEYEVENTF_KEYUP : 0);
            in.input.ki.dwFlags = new WinDef.DWORD(flags);
        }
        WinDef.DWORD sent = User32.INSTANCE.SendInput(new WinDef.DWORD(seq.size()), inputs, inputs[0].size());
        if (sent.intValue() != seq.size()) {
            throw new IOException("SendInput sent " + sent.intValue() + " of " + seq.size() + " events");
        }
    }

    private static void waitModifiersReleased() throws IOException {
        long deadline = System.currentTimeMillis() + RELEASE_WAIT_MS;
        while (anyModifierHeld()) {
            if (System.currentTimeMillis() > deadline) {
                throw new IOException("modifiers still held");
            }
            try {
                Thread.sleep(15);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted");
            }
        }
    }

    @Override
    public boolean supportsDisplay() {
        return true;
    }

    @Override
    public java.util.List<String> displayModes() {
        return DisplayModes.supported().stream().map(DisplayModes.Mode::text).toList();
    }

    @Override
    public DisplayModes.Result toggleDisplay(int width, int height) {
        return DisplayModes.toggle(width, height);
    }

    @Override
    public boolean supportsTyping() {
        return true;
    }

    @Override
    public void typeText(String text) throws IOException {
        // Mesmo cuidado do atalho: com Ctrl/Alt ainda apertados, as letras virariam atalhos.
        waitModifiersReleased();
        java.util.List<int[]> seq = new java.util.ArrayList<>(); // {vk, unicode, up}
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r') {
                continue;
            }
            if (c == '\n' || c == '\t') {
                int vk = c == '\n' ? 0x0D : 0x09;
                seq.add(new int[]{vk, 0, 0});
                seq.add(new int[]{vk, 0, 1});
            } else {
                seq.add(new int[]{0, c, 0});
                seq.add(new int[]{0, c, 1});
            }
        }
        // Em blocos pequenos, para programas que perdem letras quando elas chegam todas de uma vez.
        final int chunk = 40;
        for (int start = 0; start < seq.size(); start += chunk) {
            int n = Math.min(chunk, seq.size() - start);
            WinUser.INPUT[] inputs = (WinUser.INPUT[]) new WinUser.INPUT().toArray(n);
            for (int i = 0; i < n; i++) {
                int[] k = seq.get(start + i);
                WinUser.INPUT in = inputs[i];
                in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
                in.input.setType("ki");
                in.input.ki.wVk = new WinDef.WORD(k[0]);
                in.input.ki.wScan = new WinDef.WORD(k[1]);
                in.input.ki.time = new WinDef.DWORD(0);
                in.input.ki.dwExtraInfo = new com.sun.jna.platform.win32.BaseTSD.ULONG_PTR(0);
                int flags = (k[0] == 0 ? KEYEVENTF_UNICODE : 0) | (k[2] == 1 ? KEYEVENTF_KEYUP : 0);
                in.input.ki.dwFlags = new WinDef.DWORD(flags);
            }
            WinDef.DWORD sent = User32.INSTANCE.SendInput(new WinDef.DWORD(n), inputs, inputs[0].size());
            if (sent.intValue() != n) {
                throw new IOException("SendInput sent " + sent.intValue() + " of " + n + " events");
            }
            try {
                Thread.sleep(8);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("interrupted");
            }
        }
    }

    @Override
    public boolean supportsScroll() {
        return true;
    }

    @Override
    public void scroll(int notches) throws IOException {
        // Com Ctrl ainda apertado pelo MacroPad, a rodinha viraria zoom: espera soltar.
        waitModifiersReleased();
        WinUser.INPUT in = new WinUser.INPUT();
        in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_MOUSE);
        in.input.setType("mi");
        in.input.mi.dx = new WinDef.LONG(0);
        in.input.mi.dy = new WinDef.LONG(0);
        in.input.mi.mouseData = new WinDef.DWORD(120L * notches);
        in.input.mi.dwFlags = new WinDef.DWORD(0x0800); // MOUSEEVENTF_WHEEL
        in.input.mi.time = new WinDef.DWORD(0);
        in.input.mi.dwExtraInfo = new com.sun.jna.platform.win32.BaseTSD.ULONG_PTR(0);
        WinDef.DWORD sent = User32.INSTANCE.SendInput(new WinDef.DWORD(1), new WinUser.INPUT[]{in}, in.size());
        if (sent.intValue() != 1) {
            throw new IOException("SendInput sent " + sent.intValue() + " of 1 events");
        }
    }

    private static boolean anyModifierHeld() {
        for (int vk : HELD_CHECK) {
            if ((User32.INSTANCE.GetAsyncKeyState(vk) & 0x8000) != 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void sendMediaKey(MediaKey key) throws IOException {
        WinUser.INPUT[] inputs = (WinUser.INPUT[]) new WinUser.INPUT().toArray(2);
        for (int i = 0; i < 2; i++) {
            WinUser.INPUT in = inputs[i];
            in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
            in.input.setType("ki");
            in.input.ki.wVk = new WinDef.WORD(key.windowsVirtualKey());
            in.input.ki.wScan = new WinDef.WORD(0);
            in.input.ki.time = new WinDef.DWORD(0);
            in.input.ki.dwExtraInfo = new com.sun.jna.platform.win32.BaseTSD.ULONG_PTR(0);
            int flags = KEYEVENTF_EXTENDEDKEY | (i == 1 ? KEYEVENTF_KEYUP : 0);
            in.input.ki.dwFlags = new WinDef.DWORD(flags);
        }
        WinDef.DWORD sent = User32.INSTANCE.SendInput(new WinDef.DWORD(2), inputs, inputs[0].size());
        if (sent.intValue() != 2) {
            throw new IOException("SendInput sent " + sent.intValue() + " of 2 events");
        }
    }
}
