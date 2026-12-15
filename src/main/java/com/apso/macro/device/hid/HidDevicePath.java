package com.apso.macro.device.hid;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Caminho de interface HID do Windows, por exemplo
 * {@code \\?\HID#VID_1189&PID_8890&MI_02&Col01#8&ff486bd&0&0003#{...}}.
 *
 * @param raw        caminho completo
 * @param vendorId   VID
 * @param productId  PID
 * @param iface      número da interface USB (MI_xx), ou null se não houver
 * @param collection número da coleção (ColXX), ou null se não houver
 */
public record HidDevicePath(String raw, int vendorId, int productId, Integer iface, Integer collection) {

    private static final Pattern VID = Pattern.compile("VID_([0-9A-F]{4})", Pattern.CASE_INSENSITIVE);
    private static final Pattern PID = Pattern.compile("PID_([0-9A-F]{4})", Pattern.CASE_INSENSITIVE);
    private static final Pattern MI = Pattern.compile("MI_([0-9A-F]{2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern COL = Pattern.compile("COL([0-9A-F]{2})", Pattern.CASE_INSENSITIVE);

    public static Optional<HidDevicePath> parse(String path) {
        if (path == null) {
            return Optional.empty();
        }
        Integer vid = hex(VID, path);
        Integer pid = hex(PID, path);
        if (vid == null || pid == null) {
            return Optional.empty();
        }
        return Optional.of(new HidDevicePath(path, vid, pid, hex(MI, path), hex(COL, path)));
    }

    private static Integer hex(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? Integer.parseInt(m.group(1), 16) : null;
    }

    public boolean matches(int vid, int pid) {
        return vendorId == vid && productId == pid;
    }

    /** "MI_01/Col04", "MI_00" ou "-". */
    public String interfaceLabel() {
        StringBuilder sb = new StringBuilder();
        if (iface != null) {
            sb.append(String.format(Locale.ROOT, "MI_%02X", iface));
        }
        if (collection != null) {
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(String.format(Locale.ROOT, "Col%02X", collection));
        }
        return sb.length() == 0 ? "-" : sb.toString();
    }

    public String usbId() {
        return String.format(Locale.ROOT, "VID_%04X&PID_%04X", vendorId, productId);
    }

    /** Ordem estável para listas: interface, depois coleção. */
    public int sortKey() {
        return (iface == null ? 0 : iface + 1) * 1000 + (collection == null ? 0 : collection);
    }
}
