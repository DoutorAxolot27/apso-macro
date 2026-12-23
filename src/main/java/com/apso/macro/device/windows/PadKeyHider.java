package com.apso.macro.device.windows;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Esconde dos outros programas as teclas F13–F24 que o MacroPad manda.
 * Sem isso, um programa como o OBS pode gravar "F15" como atalho, e a tecla passa a funcionar
 * em qualquer perfil. Só as teclas do mapa são seguradas; nenhuma outra é guardada nem alterada.
 */
public final class PadKeyHider implements AutoCloseable {

    /** Recebe a tecla escondida. Precisa voltar rápido: roda dentro do gancho do Windows. */
    public interface Listener {
        void key(int virtualKey, int scanCode, boolean pressed);
    }

    private static final Logger LOG = Logger.getLogger(PadKeyHider.class.getName());
    private static final int FIRST = 0x7C; // F13
    private static final int LAST = 0x87;  // F24
    private static final int LLKHF_INJECTED = 0x10;
    private static final int LLKHF_UP = 0x80;
    private static final int WM_QUIT = 0x0012;

    private final Listener listener;
    private final boolean includeInjected;
    private volatile Set<Integer> hidden = Set.of();
    private Thread thread;
    private volatile int threadId;
    private volatile String startError;
    private WinUser.LowLevelKeyboardProc proc; // referência forte: o callback não pode ser coletado

    public PadKeyHider(Listener listener) {
        this(listener, false);
    }

    /** @param includeInjected também segura teclas simuladas por programas (só para testes) */
    PadKeyHider(Listener listener, boolean includeInjected) {
        this.listener = listener;
        this.includeInjected = includeInjected;
    }

    /** Só F13–F24 podem ser escondidas: teclas comuns também existem no teclado principal. */
    public static boolean canHide(int virtualKey) {
        return virtualKey >= FIRST && virtualKey <= LAST;
    }

    /** Troca as teclas escondidas; vazio solta todas. */
    public void setHidden(Set<Integer> virtualKeys) {
        hidden = virtualKeys.stream().filter(PadKeyHider::canHide)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public synchronized boolean isRunning() {
        return thread != null && thread.isAlive();
    }

    /** Se esta tecla está sendo escondida agora. */
    public boolean hides(int virtualKey) {
        return hidden.contains(virtualKey) && isRunning();
    }

    public synchronized void start() throws IOException {
        if (isRunning()) {
            return;
        }
        startError = null;
        CountDownLatch ready = new CountDownLatch(1);
        thread = new Thread(() -> loop(ready), "apso-macro-keyhider");
        thread.setDaemon(true);
        thread.setPriority(Thread.MAX_PRIORITY);
        thread.start();
        try {
            if (!ready.await(3, TimeUnit.SECONDS)) {
                throw new IOException("o gancho de teclado não respondeu");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrompido");
        }
        if (startError != null) {
            throw new IOException(startError);
        }
    }

    public synchronized void stop() {
        if (thread == null) {
            return;
        }
        User32.INSTANCE.PostThreadMessage(threadId, WM_QUIT, null, null);
        try {
            thread.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        thread = null;
    }

    @Override
    public void close() {
        stop();
    }

    private void loop(CountDownLatch ready) {
        WinUser.HHOOK hook = null;
        try {
            threadId = Kernel32.INSTANCE.GetCurrentThreadId();
            proc = this::onKey;
            hook = User32.INSTANCE.SetWindowsHookEx(WinUser.WH_KEYBOARD_LL, proc,
                    Kernel32.INSTANCE.GetModuleHandle(null), 0);
            if (hook == null) {
                startError = "SetWindowsHookEx falhou: " + Native.getLastError();
                return;
            }
            WinUser.MSG msg = new WinUser.MSG();
            // Cria a fila de mensagens antes de avisar que está pronto (o stop() manda WM_QUIT para ela).
            User32.INSTANCE.PeekMessage(msg, null, 0, 0, 0);
            ready.countDown();
            while (User32.INSTANCE.GetMessage(msg, null, 0, 0) > 0) {
                User32.INSTANCE.TranslateMessage(msg);
                User32.INSTANCE.DispatchMessage(msg);
            }
        } catch (RuntimeException | Error e) {
            startError = String.valueOf(e);
            LOG.warning("Gancho de teclado parou: " + e);
        } finally {
            if (hook != null) {
                User32.INSTANCE.UnhookWindowsHookEx(hook);
            }
            ready.countDown();
        }
    }

    private WinDef.LRESULT onKey(int code, WinDef.WPARAM wParam, WinUser.KBDLLHOOKSTRUCT info) {
        if (code >= 0 && hidden.contains(info.vkCode)
                && (includeInjected || (info.flags & LLKHF_INJECTED) == 0)) {
            try {
                listener.key(info.vkCode, info.scanCode, (info.flags & LLKHF_UP) == 0);
            } catch (RuntimeException e) {
                LOG.warning("Falha ao tratar tecla do MacroPad: " + e);
            }
            return new WinDef.LRESULT(1); // não deixa a tecla chegar aos programas
        }
        return User32.INSTANCE.CallNextHookEx(null, code, wParam,
                new WinDef.LPARAM(Pointer.nativeValue(info.getPointer())));
    }
}
