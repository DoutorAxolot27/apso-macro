package com.apso.macro.platform;

import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * "Abrir com o Windows": um valor em HKCU\Software\Microsoft\Windows\CurrentVersion\Run (só do
 * usuário, sem administrador). Abre escondido perto do relógio (--tray), com javaw (sem janela preta).
 * Só funciona quando o app roda instalado (de uma pasta lib com o .jar), não pelo Gradle.
 */
public final class Autostart {

    static final String RUN_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    static final String VALUE = "APSO Macro";

    private Autostart() {
    }

    /** Linha de comando para abrir esta instalação escondida, ou vazio se o app não está instalado. */
    public static Optional<String> command() {
        if (!OsInfo.isWindows()) {
            return Optional.empty();
        }
        // Pacote com Java embutido (jpackage): o próprio .exe.
        String appPath = System.getProperty("jpackage.app-path");
        if (appPath != null && !appPath.isBlank() && Files.isRegularFile(Path.of(appPath))) {
            return Optional.of("\"" + Path.of(appPath).toAbsolutePath() + "\" --tray");
        }
        try {
            Path jar = Path.of(Autostart.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (!Files.isRegularFile(jar) || !jar.toString().toLowerCase().endsWith(".jar")) {
                return Optional.empty();
            }
            Path lib = jar.getParent();
            Path javaw = Path.of(System.getProperty("java.home"), "bin", "javaw.exe");
            if (!Files.isRegularFile(javaw)) {
                return Optional.empty();
            }
            return Optional.of(build(javaw, lib));
        } catch (URISyntaxException | RuntimeException e) {
            return Optional.empty();
        }
    }

    static String build(Path javaw, Path lib) {
        return "\"" + javaw + "\" -cp \"" + lib + java.io.File.separator + "*" + "\" com.apso.macro.app.Main --tray";
    }

    public static boolean isEnabled() {
        if (!OsInfo.isWindows()) {
            return false;
        }
        try {
            return Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE);
        } catch (RuntimeException e) {
            return false;
        }
    }

    public static void enable(String command) throws IOException {
        try {
            Advapi32Util.registrySetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE, command);
        } catch (RuntimeException e) {
            throw new IOException(e.getMessage());
        }
    }

    /**
     * Se "abrir com o Windows" estiver ligado mas apontando para outro jeito de abrir (por exemplo,
     * a instalação antiga com javaw), atualiza para a instalação atual. Não liga nada sozinho.
     */
    public static void refreshIfEnabled() {
        if (!isEnabled()) {
            return;
        }
        command().ifPresent(cmd -> {
            try {
                String current = Advapi32Util.registryGetStringValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE);
                if (!cmd.equals(current)) {
                    enable(cmd);
                }
            } catch (IOException | RuntimeException ignored) {
                // fica como estava
            }
        });
    }

    public static void disable() throws IOException {
        try {
            if (isEnabled()) {
                Advapi32Util.registryDeleteValue(WinReg.HKEY_CURRENT_USER, RUN_KEY, VALUE);
            }
        } catch (RuntimeException e) {
            throw new IOException(e.getMessage());
        }
    }
}
