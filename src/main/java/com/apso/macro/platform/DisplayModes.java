package com.apso.macro.platform;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.win32.StdCallLibrary;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolução do monitor principal pelo Windows (EnumDisplaySettings / ChangeDisplaySettingsEx).
 * A troca é temporária (não grava no registro): reiniciar o PC ou "voltar" restaura a normal.
 * Não precisa de administrador.
 */
public final class DisplayModes {

    public static final Pattern SIZE = Pattern.compile("^(\\d{3,5})x(\\d{3,5})$");

    /** Largura x altura (+ frequência, quando lida do Windows). */
    public record Mode(int width, int height, int frequency) {
        public String text() {
            return width + "x" + height;
        }
    }

    public enum Result { CHANGED, RESTORED, UNSUPPORTED_MODE, FAILED }

    public static Optional<Mode> parse(String s) {
        if (s == null) {
            return Optional.empty();
        }
        Matcher m = SIZE.matcher(s.strip());
        if (!m.matches()) {
            return Optional.empty();
        }
        int w = Integer.parseInt(m.group(1));
        int h = Integer.parseInt(m.group(2));
        if (w < 640 || h < 480 || w > 16384 || h > 16384) {
            return Optional.empty();
        }
        return Optional.of(new Mode(w, h, 0));
    }

    interface Api extends StdCallLibrary {
        Api INSTANCE = Native.load("user32", Api.class);

        boolean EnumDisplaySettingsW(WString device, int modeNum, Pointer devMode);

        int ChangeDisplaySettingsExW(WString device, Pointer devMode, Pointer hwnd, int flags, Pointer lParam);

        int GetDisplayConfigBufferSizes(int flags, com.sun.jna.ptr.IntByReference numPaths,
                                        com.sun.jna.ptr.IntByReference numModes);

        int QueryDisplayConfig(int flags, com.sun.jna.ptr.IntByReference numPaths, Pointer paths,
                               com.sun.jna.ptr.IntByReference numModes, Pointer modes, Pointer topologyId);

        int SetDisplayConfig(int numPaths, Pointer paths, int numModes, Pointer modes, int flags);
    }

    // DISPLAYCONFIG_PATH_INFO (72 bytes) e DISPLAYCONFIG_MODE_INFO (64 bytes)
    private static final int PATH_SIZE = 72;
    private static final int MODE_INFO_SIZE = 64;
    private static final int OFF_PATH_SCALING = 44;
    private static final int QDC_ONLY_ACTIVE_PATHS = 0x2;
    private static final int SDC_APPLY = 0x80;
    private static final int SDC_USE_SUPPLIED_DISPLAY_CONFIG = 0x20;
    private static final int SDC_ALLOW_CHANGES = 0x400;
    /** Aumenta até caber mantendo a proporção: sobra tarja preta em vez de esticar. */
    private static final int SCALING_ASPECT_RATIO_CENTERED_MAX = 4;
    private static final int OFF_FIXED_OUTPUT = 88;
    private static final int DM_DISPLAYFIXEDOUTPUT = 0x20000000;
    private static final int DMDFO_CENTER = 2;

    // DEVMODEW (220 bytes): só os campos usados
    private static final int DEVMODE_SIZE = 220;
    private static final int OFF_SIZE = 68;
    private static final int OFF_FIELDS = 72;
    private static final int OFF_BITS = 168;
    private static final int OFF_WIDTH = 172;
    private static final int OFF_HEIGHT = 176;
    private static final int OFF_FREQ = 184;
    private static final int DM_PELSWIDTH = 0x00080000;
    private static final int DM_PELSHEIGHT = 0x00100000;
    private static final int DM_DISPLAYFREQUENCY = 0x00400000;
    private static final int ENUM_CURRENT_SETTINGS = -1;
    private static final int ENUM_REGISTRY_SETTINGS = -2;
    private static final int CDS_TEST = 0x00000002;
    private static final int DISP_CHANGE_SUCCESSFUL = 0;

    private DisplayModes() {
    }

    private static Memory newDevMode() {
        Memory m = new Memory(DEVMODE_SIZE);
        m.clear();
        m.setShort(OFF_SIZE, (short) DEVMODE_SIZE);
        return m;
    }

    private static Optional<Mode> read(int which) {
        Memory dm = newDevMode();
        if (!Api.INSTANCE.EnumDisplaySettingsW(null, which, dm)) {
            return Optional.empty();
        }
        return Optional.of(new Mode(dm.getInt(OFF_WIDTH), dm.getInt(OFF_HEIGHT), dm.getInt(OFF_FREQ)));
    }

    public static Optional<Mode> current() {
        return read(ENUM_CURRENT_SETTINGS);
    }

    /** A resolução "normal" salva no Windows (a que volta ao reiniciar). */
    public static Optional<Mode> normal() {
        return read(ENUM_REGISTRY_SETTINGS);
    }

    /** Resoluções aceitas pelo monitor principal (32 bits), maior primeiro, com a maior frequência de cada. */
    public static List<Mode> supported() {
        Map<String, Mode> best = new LinkedHashMap<>();
        Memory dm = newDevMode();
        for (int i = 0; i < 2000 && Api.INSTANCE.EnumDisplaySettingsW(null, i, dm); i++) {
            if (dm.getInt(OFF_BITS) < 24) {
                continue;
            }
            Mode m = new Mode(dm.getInt(OFF_WIDTH), dm.getInt(OFF_HEIGHT), dm.getInt(OFF_FREQ));
            best.merge(m.text(), m, (a, b) -> a.frequency() >= b.frequency() ? a : b);
        }
        List<Mode> list = new ArrayList<>(best.values());
        list.sort(Comparator.comparingInt((Mode m) -> m.width() * m.height()).reversed());
        return list;
    }

    /**
     * Liga/desliga: se a tela já está nessa resolução, volta para a normal; senão troca para ela
     * (temporariamente). Testa antes com CDS_TEST, então um tamanho que o monitor não aceita não
     * chega a ser aplicado.
     */
    public static Result toggle(int width, int height) {
        Optional<Mode> now = current();
        if (now.isPresent() && now.get().width() == width && now.get().height() == height) {
            Optional<Mode> normal = normal();
            if (normal.isPresent() && normal.get().width() == width && normal.get().height() == height) {
                return Result.RESTORED; // já é a normal: nada a desfazer
            }
            int r = Api.INSTANCE.ChangeDisplaySettingsExW(null, null, null, 0, null);
            return r == DISP_CHANGE_SUCCESSFUL ? Result.RESTORED : Result.FAILED;
        }
        // Mantém a frequência atual (ex.: 60 Hz) se o monitor aceitar nesse tamanho; senão a maior.
        int nowFreq = now.map(Mode::frequency).orElse(0);
        List<Mode> sizes = new ArrayList<>();
        Memory e = newDevMode();
        for (int i = 0; i < 2000 && Api.INSTANCE.EnumDisplaySettingsW(null, i, e); i++) {
            if (e.getInt(OFF_BITS) >= 24 && e.getInt(OFF_WIDTH) == width && e.getInt(OFF_HEIGHT) == height) {
                sizes.add(new Mode(width, height, e.getInt(OFF_FREQ)));
            }
        }
        if (sizes.isEmpty()) {
            return Result.UNSUPPORTED_MODE;
        }
        Mode target = sizes.stream().filter(m -> m.frequency() == nowFreq).findFirst()
                .orElse(sizes.stream().max(Comparator.comparingInt(Mode::frequency)).get());
        Memory dm = newDevMode();
        if (!Api.INSTANCE.EnumDisplaySettingsW(null, ENUM_CURRENT_SETTINGS, dm)) {
            return Result.FAILED;
        }
        dm.setInt(OFF_WIDTH, width);
        dm.setInt(OFF_HEIGHT, height);
        dm.setInt(OFF_FREQ, target.frequency());
        dm.setInt(OFF_FIELDS, DM_PELSWIDTH | DM_PELSHEIGHT | DM_DISPLAYFREQUENCY);
        if (Api.INSTANCE.ChangeDisplaySettingsExW(null, dm, null, CDS_TEST, null) != DISP_CHANGE_SUCCESSFUL) {
            return Result.UNSUPPORTED_MODE;
        }
        int r = Api.INSTANCE.ChangeDisplaySettingsExW(null, dm, null, 0, null);
        if (r != DISP_CHANGE_SUCCESSFUL) {
            return Result.FAILED;
        }
        // Como as Configurações do Windows: manter a proporção (tarjas pretas) em vez de esticar.
        if (!keepAspectRatio() && now.isPresent() && now.get().height() == height) {
            // Plano B: mesma altura que a tela normal -> centralizar dá o mesmo resultado.
            dm.setInt(OFF_FIXED_OUTPUT, DMDFO_CENTER);
            dm.setInt(OFF_FIELDS, DM_PELSWIDTH | DM_PELSHEIGHT | DM_DISPLAYFREQUENCY | DM_DISPLAYFIXEDOUTPUT);
            Api.INSTANCE.ChangeDisplaySettingsExW(null, dm, null, 0, null);
        }
        return Result.CHANGED;
    }

    /** Pede "manter proporção" nas telas ativas (sem gravar no Windows). */
    static boolean keepAspectRatio() {
        try {
            com.sun.jna.ptr.IntByReference np = new com.sun.jna.ptr.IntByReference();
            com.sun.jna.ptr.IntByReference nm = new com.sun.jna.ptr.IntByReference();
            if (Api.INSTANCE.GetDisplayConfigBufferSizes(QDC_ONLY_ACTIVE_PATHS, np, nm) != 0
                    || np.getValue() <= 0 || np.getValue() > 64 || nm.getValue() <= 0 || nm.getValue() > 128) {
                return false;
            }
            Memory paths = new Memory((long) PATH_SIZE * np.getValue());
            Memory modes = new Memory((long) MODE_INFO_SIZE * nm.getValue());
            paths.clear();
            modes.clear();
            if (Api.INSTANCE.QueryDisplayConfig(QDC_ONLY_ACTIVE_PATHS, np, paths, nm, modes, null) != 0) {
                return false;
            }
            for (int i = 0; i < np.getValue(); i++) {
                paths.setInt((long) i * PATH_SIZE + OFF_PATH_SCALING, SCALING_ASPECT_RATIO_CENTERED_MAX);
            }
            return Api.INSTANCE.SetDisplayConfig(np.getValue(), paths, nm.getValue(), modes,
                    SDC_APPLY | SDC_USE_SUPPLIED_DISPLAY_CONFIG | SDC_ALLOW_CHANGES) == 0;
        } catch (RuntimeException | Error e) {
            return false;
        }
    }
}
