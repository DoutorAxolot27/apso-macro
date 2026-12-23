package com.apso.macro.device.windows;

import com.sun.jna.platform.win32.BaseTSD;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

/** Usa só a F24 simulada, que não faz nada no Windows e não está no MacroPad. */
@EnabledOnOs(OS.WINDOWS)
class PadKeyHiderTest {

    private static final int F24 = 0x87;

    @Test
    void onlyExtraFunctionKeysCanBeHidden() {
        assertTrue(PadKeyHider.canHide(0x7C));  // F13
        assertTrue(PadKeyHider.canHide(F24));
        assertFalse(PadKeyHider.canHide(0x7B)); // F12
        assertFalse(PadKeyHider.canHide(0x41)); // A
        assertFalse(PadKeyHider.canHide(0x11)); // Ctrl
    }

    @Test
    void hiddenKeyReachesListenerButNotOtherPrograms() throws Exception {
        List<Boolean> seen = new CopyOnWriteArrayList<>();
        try (PadKeyHider hider = new PadKeyHider((vk, scan, down) -> seen.add(down), true)) {
            hider.start();
            hider.setHidden(Set.of(F24));
            send(F24, false);
            Thread.sleep(80);
            boolean visible = isDown(F24);
            send(F24, true);
            Thread.sleep(80);
            assertEquals(List.of(true, false), seen);
            assertFalse(visible, "a tecla escondida apareceu como apertada no Windows");

            hider.setHidden(Set.of());
            send(F24, false);
            Thread.sleep(80);
            boolean visibleAgain = isDown(F24);
            send(F24, true);
            assertEquals(2, seen.size());
            assertTrue(visibleAgain, "sem esconder, a tecla deve aparecer normalmente");
        }
    }

    private static boolean isDown(int vk) {
        return (User32.INSTANCE.GetAsyncKeyState(vk) & 0x8000) != 0;
    }

    private static void send(int vk, boolean up) {
        WinUser.INPUT in = new WinUser.INPUT();
        in.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);
        in.input.setType("ki");
        in.input.ki.wVk = new WinDef.WORD(vk);
        in.input.ki.wScan = new WinDef.WORD(0);
        in.input.ki.time = new WinDef.DWORD(0);
        in.input.ki.dwExtraInfo = new BaseTSD.ULONG_PTR(0);
        in.input.ki.dwFlags = new WinDef.DWORD(up ? 2 : 0);
        assertEquals(1, User32.INSTANCE.SendInput(new WinDef.DWORD(1), new WinUser.INPUT[]{in}, in.size()).intValue());
    }
}
