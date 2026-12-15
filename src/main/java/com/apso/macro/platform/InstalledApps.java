package com.apso.macro.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Lista os apps do PC a partir dos atalhos do menu Iniciar e da Área de Trabalho, como o próprio
 * Windows faz. Só lê arquivos: nada é aberto nem executado.
 */
public final class InstalledApps {

    public static final int MAX_APPS = 3000;
    private static final int MAX_DEPTH = 5;

    /**
     * @param name     nome do atalho (o que aparece no menu Iniciar)
     * @param shortcut caminho do atalho (.lnk ou .url)
     * @param exe      programa de destino, quando é um .exe que existe; senão null
     * @param source   "start" ou "desktop"
     */
    public record App(String name, Path shortcut, Path exe, String source) {
        public boolean hasExe() {
            return exe != null;
        }
    }

    private InstalledApps() {
    }

    /** Pastas lidas no Windows. */
    public static List<Path> defaultFolders() {
        List<Path> out = new ArrayList<>();
        addEnv(out, "ProgramData", "Microsoft\\Windows\\Start Menu\\Programs");
        addEnv(out, "APPDATA", "Microsoft\\Windows\\Start Menu\\Programs");
        addEnv(out, "USERPROFILE", "Desktop");
        addEnv(out, "USERPROFILE", "OneDrive\\Desktop");
        addEnv(out, "USERPROFILE", "OneDrive\\Área de Trabalho");
        addEnv(out, "PUBLIC", "Desktop");
        return out;
    }

    private static void addEnv(List<Path> out, String env, String sub) {
        String base = System.getenv(env);
        if (base != null && !base.isBlank()) {
            out.add(Path.of(base, sub));
        }
    }

    public static List<App> scan() {
        return scan(defaultFolders());
    }

    public static List<App> scan(List<Path> folders) {
        Map<String, App> byName = new LinkedHashMap<>();
        for (Path folder : folders) {
            if (!Files.isDirectory(folder)) {
                continue;
            }
            String source = folder.toString().toLowerCase(Locale.ROOT).contains("desktop")
                    || folder.toString().toLowerCase(Locale.ROOT).contains("área de trabalho") ? "desktop" : "start";
            try (Stream<Path> files = Files.walk(folder, MAX_DEPTH)) {
                files.filter(Files::isRegularFile)
                        .filter(InstalledApps::isShortcut)
                        .limit(MAX_APPS)
                        .forEach(p -> {
                            App app = read(p, source);
                            if (app == null || skip(app.name())) {
                                return;
                            }
                            String key = app.name().toLowerCase(Locale.ROOT);
                            App old = byName.get(key);
                            if (old == null || (!old.hasExe() && app.hasExe())) {
                                byName.put(key, app);
                            }
                        });
            } catch (IOException | RuntimeException e) {
                // pasta sem permissão ou que sumiu: segue com as outras
            }
        }
        List<App> list = new ArrayList<>(byName.values());
        list.sort(Comparator.comparing(a -> a.name().toLowerCase(Locale.ROOT)));
        return list;
    }

    private static boolean isShortcut(Path p) {
        String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.endsWith(".lnk") || n.endsWith(".url");
    }

    /** Desinstaladores, leia-me e ajuda não são "apps". */
    static boolean skip(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.contains("uninstall") || n.contains("desinstalar") || n.contains("readme")
                || n.contains("leia-me") || n.contains("leiame") || n.equals("help") || n.equals("ajuda");
    }

    static App read(Path shortcut, String source) {
        String file = shortcut.getFileName().toString();
        String name = file.substring(0, file.lastIndexOf('.')).strip();
        if (name.isEmpty()) {
            return null;
        }
        Path exe = null;
        if (file.toLowerCase(Locale.ROOT).endsWith(".lnk")) {
            try {
                if (Files.size(shortcut) <= LnkTarget.MAX_BYTES) {
                    exe = LnkTarget.parse(Files.readAllBytes(shortcut))
                            .filter(t -> t.toLowerCase(Locale.ROOT).endsWith(".exe"))
                            .map(t -> {
                                try {
                                    return Path.of(t);
                                } catch (RuntimeException e) {
                                    return null;
                                }
                            })
                            .filter(Files::isRegularFile)
                            .orElse(null);
                }
            } catch (IOException | RuntimeException e) {
                exe = null;
            }
        }
        return new App(name, shortcut, exe, source);
    }
}
