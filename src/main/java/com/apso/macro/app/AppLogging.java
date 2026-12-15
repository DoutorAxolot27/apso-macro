package com.apso.macro.app;

import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Logs locais rotativos (3 arquivos de 512 KB) em {@code logs/}. Nunca registram texto
 * digitado nem segredos: o app só registra tipo de ação, controle e resultado.
 */
public final class AppLogging {

    private AppLogging() {
    }

    public static void init(Path logsDir) {
        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tF %1$tT %4$s %3$s - %5$s%6$s%n");
        Logger root = Logger.getLogger("com.apso.macro");
        root.setLevel(Level.INFO);
        try {
            String pattern = logsDir.toAbsolutePath().toString().replace('\\', '/') + "/apso-macro-%g.log";
            FileHandler fh = new FileHandler(pattern, 512 * 1024, 3, true);
            fh.setEncoding("UTF-8");
            fh.setFormatter(new SimpleFormatter());
            root.addHandler(fh);
        } catch (IOException | RuntimeException e) {
            root.warning("Não foi possível abrir o arquivo de log: " + e.getMessage());
        }
    }
}
