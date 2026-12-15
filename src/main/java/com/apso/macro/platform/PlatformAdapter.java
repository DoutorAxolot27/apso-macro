package com.apso.macro.platform;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;

/** Tudo que depende do sistema operacional fica atrás desta interface. */
public interface PlatformAdapter {

    String name();

    /** Pasta padrão de dados do aplicativo (ex.: %LOCALAPPDATA%/APSO/Macro). */
    Path defaultDataDir();

    boolean supportsMediaKeys();

    /** Abre arquivo ou pasta com o aplicativo padrão do sistema. */
    void openPath(Path path) throws IOException;

    /** Abre um endereço http/https no navegador padrão. */
    void openUrl(URI uri) throws IOException;

    /** Envia uma tecla multimídia. Lança {@link UnsupportedOperationException} se não houver suporte. */
    void sendMediaKey(MediaKey key) throws IOException;

    boolean supportsShortcuts();

    /**
     * Aperta o atalho (modificadores, tecla, solta tudo). Antes espera o usuário/MacroPad soltar
     * Ctrl, Shift, Alt e Win, para não misturar com teclas que ainda estão seguradas.
     */
    void sendShortcut(Shortcut shortcut) throws IOException;

    default boolean supportsScroll() {
        return false;
    }

    /** Gira a "rodinha do mouse": positivo para cima, negativo para baixo (em passos). */
    default void scroll(int notches) throws IOException {
        throw new IOException("scroll unsupported");
    }

    default boolean supportsTyping() {
        return false;
    }

    /** Digita o texto na janela em foco (Enter para nova linha, Tab para tabulação). */
    default void typeText(String text) throws IOException {
        throw new IOException("typing unsupported");
    }

    default boolean supportsDisplay() {
        return false;
    }

    /** Resoluções aceitas pelo monitor principal, "1920x1080", maior primeiro. */
    default java.util.List<String> displayModes() {
        return java.util.List.of();
    }

    /** Liga/desliga a resolução (volta à normal se já estiver nela). */
    default DisplayModes.Result toggleDisplay(int width, int height) throws IOException {
        throw new IOException("display unsupported");
    }

    static PlatformAdapter detect() {
        return OsInfo.isWindows() ? new WindowsPlatformAdapter() : new GenericPlatformAdapter();
    }
}
