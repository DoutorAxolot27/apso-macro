package com.apso.macro.platform;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;

/**
 * Adaptador básico (Linux/macOS) usando java.awt.Desktop. Teclas de mídia ficam
 * indisponíveis até existir um adaptador próprio para cada sistema (Fase H).
 */
public class GenericPlatformAdapter implements PlatformAdapter {

    @Override
    public String name() {
        return OsInfo.current().name();
    }

    @Override
    public Path defaultDataDir() {
        String home = System.getProperty("user.home");
        if (OsInfo.current() == OsInfo.Os.MAC) {
            return Path.of(home, "Library", "Application Support", "APSO", "Macro");
        }
        String xdg = System.getenv("XDG_DATA_HOME");
        Path base = xdg != null && !xdg.isBlank() ? Path.of(xdg) : Path.of(home, ".local", "share");
        return base.resolve("apso").resolve("macro");
    }

    @Override
    public boolean supportsMediaKeys() {
        return false;
    }

    @Override
    public void openPath(Path path) throws IOException {
        desktop(Desktop.Action.OPEN).open(path.toFile());
    }

    @Override
    public void openUrl(URI uri) throws IOException {
        desktop(Desktop.Action.BROWSE).browse(uri);
    }

    @Override
    public void sendMediaKey(MediaKey key) throws IOException {
        throw new UnsupportedOperationException("media keys");
    }

    @Override
    public boolean supportsShortcuts() {
        return false;
    }

    @Override
    public void sendShortcut(Shortcut shortcut) throws IOException {
        throw new UnsupportedOperationException("shortcuts");
    }

    protected static Desktop desktop(Desktop.Action action) throws IOException {
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(action)) {
            throw new IOException("Desktop action not supported: " + action);
        }
        return Desktop.getDesktop();
    }
}
