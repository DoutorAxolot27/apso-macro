package com.apso.macro.action;

import com.apso.macro.platform.MediaKey;
import com.apso.macro.platform.PlatformAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActionEngineTest {

    @TempDir
    Path tmp;

    /** Plataforma falsa: registra chamadas em vez de abrir coisas. */
    static final class FakePlatform implements PlatformAdapter {
        final List<String> calls = new CopyOnWriteArrayList<>();
        boolean media = true;

        @Override
        public String name() {
            return "fake";
        }

        @Override
        public Path defaultDataDir() {
            return Path.of("unused");
        }

        @Override
        public boolean supportsMediaKeys() {
            return media;
        }

        @Override
        public void openPath(Path path) {
            calls.add("path:" + path.getFileName());
        }

        @Override
        public void openUrl(URI uri) {
            calls.add("url:" + uri);
        }

        @Override
        public void sendMediaKey(MediaKey key) {
            calls.add("media:" + key);
        }

        @Override
        public boolean supportsShortcuts() {
            return media;
        }

        @Override
        public void sendShortcut(com.apso.macro.platform.Shortcut shortcut) {
            calls.add("keys:" + shortcut.text());
        }
    }

    @Test
    void shortcutActionSendsTheNormalizedShortcut() {
        FakePlatform fake = new FakePlatform();
        ActionRegistry reg = new ActionRegistry().register(new ShortcutExecutor(fake));
        ActionResult r = reg.execute(Binding.sendShortcut("shift+ctrl+s"), "p");
        assertTrue(r.isOk(), r.toString());
        assertEquals(List.of("keys:Ctrl+Shift+S"), fake.calls);
        fake.media = false;
        assertEquals(ActionResult.Status.UNSUPPORTED, reg.execute(Binding.sendShortcut("Ctrl+S"), "p").status());
    }

    @Test
    void openAppPassesArgumentsSeparatelyWithoutShell() throws Exception {
        Path exe = Files.createFile(tmp.resolve("Meu App.exe"));
        List<List<String>> started = new ArrayList<>();
        List<File> dirs = new ArrayList<>();
        OpenAppExecutor ex = new OpenAppExecutor((cmd, dir) -> {
            started.add(cmd);
            dirs.add(dir);
        });
        ActionRegistry reg = new ActionRegistry().register(ex);
        ActionResult r = reg.execute(Binding.openApp(exe.toString(), List.of("--perfil", "a b & c", "\"x\"")), "p");
        assertTrue(r.isOk(), r.toString());
        assertEquals(List.of(exe.toString(), "--perfil", "a b & c", "\"x\""), started.get(0));
        assertEquals(tmp.toFile(), dirs.get(0));
    }

    @Test
    void missingAppGivesClearErrorInsteadOfException() {
        OpenAppExecutor ex = new OpenAppExecutor((cmd, dir) -> {
            throw new AssertionError("não deveria iniciar");
        });
        ActionRegistry reg = new ActionRegistry().register(ex);
        ActionResult r = reg.execute(Binding.openApp(tmp.resolve("naoexiste.exe").toString(), List.of()), "p");
        assertEquals(ActionResult.Status.FAILED, r.status());
        assertEquals("result.app.notFound", r.messageKey());

        ActionResult relative = reg.execute(Binding.openApp("notepad.exe", List.of()), "p");
        assertEquals("validation.path.notAbsolute", relative.messageKey());
    }

    @Test
    void processStartFailureIsReported() throws Exception {
        Path exe = Files.createFile(tmp.resolve("quebrado.exe"));
        OpenAppExecutor ex = new OpenAppExecutor((cmd, dir) -> {
            throw new IOException("CreateProcess error=193");
        });
        ActionResult r = new ActionRegistry().register(ex).execute(Binding.openApp(exe.toString(), List.of()), "p");
        assertEquals("result.app.failed", r.messageKey());
    }

    @Test
    void openPathAndUrlUsePlatform() throws Exception {
        FakePlatform fake = new FakePlatform();
        ActionRegistry reg = new ActionRegistry().register(new OpenTargetExecutor(fake));
        Path folder = Files.createDirectory(tmp.resolve("Projetos"));
        assertTrue(reg.execute(Binding.openPath(folder.toString()), "p").isOk());
        assertTrue(reg.execute(Binding.openUrl("https://emgngroup.com/"), "p").isOk());
        assertEquals(List.of("path:Projetos", "url:https://emgngroup.com/"), fake.calls);

        assertEquals("result.path.notFound",
                reg.execute(Binding.openPath(tmp.resolve("sumiu").toString()), "p").messageKey());
        assertEquals("validation.url.scheme",
                reg.execute(Binding.openUrl("javascript:alert(1)"), "p").messageKey());
        assertEquals(2, fake.calls.size(), "nada inválido chegou à plataforma");
    }

    @Test
    void mediaKeysAreMappedAndUnavailableWhenUnsupported() {
        FakePlatform fake = new FakePlatform();
        ActionRegistry reg = new ActionRegistry().register(new MediaExecutor(fake));
        assertTrue(reg.execute(Binding.simple(ActionType.MUTE_TOGGLE), "p").isOk());
        assertEquals("media:VOLUME_MUTE", fake.calls.get(0));

        fake.media = false;
        assertFalse(reg.availability(ActionType.VOLUME_UP).available());
        assertEquals(ActionResult.Status.UNSUPPORTED, reg.execute(Binding.simple(ActionType.VOLUME_UP), "p").status());
        assertEquals(1, fake.calls.size());
    }

    @Test
    void unexpectedExceptionIsContained() {
        ActionExecutor boom = new ActionExecutor() {
            @Override
            public java.util.Set<ActionType> types() {
                return java.util.Set.of(ActionType.MEDIA_NEXT);
            }

            @Override
            public ActionResult execute(Binding binding) {
                throw new IllegalStateException("boom");
            }
        };
        ActionResult r = new ActionRegistry().register(boom).execute(Binding.simple(ActionType.MEDIA_NEXT), "p");
        assertEquals("result.unexpected", r.messageKey());
    }

    @Test
    void boundedQueueDropsBurstInsteadOfPilingUp() throws Exception {
        CountDownLatch gate = new CountDownLatch(1);
        ActionExecutor slow = new ActionExecutor() {
            @Override
            public java.util.Set<ActionType> types() {
                return java.util.Set.of(ActionType.VOLUME_UP);
            }

            @Override
            public ActionResult execute(Binding binding) {
                try {
                    gate.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return ActionResult.ok("ok");
            }
        };
        List<ActionResult> results = new CopyOnWriteArrayList<>();
        try (ActionDispatcher d = new ActionDispatcher(new ActionRegistry().register(slow), 2)) {
            d.addListener(e -> results.add(e.result()));
            int accepted = 0;
            for (int i = 0; i < 10; i++) {
                if (d.submit("test", null, Binding.simple(ActionType.VOLUME_UP), "p")) {
                    accepted++;
                }
            }
            assertTrue(accepted <= 3, "1 em execução + 2 na fila, aceitos: " + accepted);
            gate.countDown();
            assertTrue(d.awaitIdle(5, TimeUnit.SECONDS));
        }
        assertTrue(results.stream().anyMatch(r -> r.messageKey().equals("result.queueFull")));
    }
}
