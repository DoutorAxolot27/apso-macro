package com.apso.macro.platform;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Lê o caminho de destino de um atalho do Windows (.lnk, formato MS-SHLLINK), só pela parte
 * LinkInfo/LocalBasePath. Não executa nada e não usa COM. Atalhos sem caminho local (apps da
 * Microsoft Store, atalhos "anunciados" de instaladores) retornam vazio.
 */
public final class LnkTarget {

    public static final int MAX_BYTES = 1 << 20;
    private static final int HEADER_SIZE = 0x4C;
    private static final int HAS_ID_LIST = 0x01;
    private static final int HAS_LINK_INFO = 0x02;

    private LnkTarget() {
    }

    public static Optional<String> parse(byte[] data) {
        try {
            if (data == null || data.length < HEADER_SIZE || data.length > MAX_BYTES) {
                return Optional.empty();
            }
            ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            if (b.getInt(0) != HEADER_SIZE) {
                return Optional.empty();
            }
            int flags = b.getInt(0x14);
            int pos = HEADER_SIZE;
            if ((flags & HAS_ID_LIST) != 0) {
                pos += 2 + (b.getShort(pos) & 0xFFFF);
            }
            if ((flags & HAS_LINK_INFO) == 0 || pos + 0x1C > data.length) {
                return Optional.empty();
            }
            int info = pos;
            int infoSize = b.getInt(info);
            int headerSize = b.getInt(info + 4);
            int infoFlags = b.getInt(info + 8);
            if (infoSize < 0x1C || info + infoSize > data.length || (infoFlags & 0x01) == 0) {
                return Optional.empty();
            }
            int baseOff = b.getInt(info + 0x10);
            int suffixOff = b.getInt(info + 0x18);
            String base;
            String suffix;
            if (headerSize >= 0x24 && info + 0x24 <= data.length) {
                base = utf16(data, info, infoSize, b.getInt(info + 0x1C));
                suffix = utf16(data, info, infoSize, b.getInt(info + 0x20));
            } else {
                Charset ansi = Charset.defaultCharset();
                base = ansi(data, info, infoSize, baseOff, ansi);
                suffix = ansi(data, info, infoSize, suffixOff, ansi);
            }
            if (base == null || base.isEmpty()) {
                return Optional.empty();
            }
            String path = suffix == null || suffix.isEmpty() ? base
                    : (base.endsWith("\\") ? base : base + "\\") + suffix;
            return Optional.of(path);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private static String ansi(byte[] d, int info, int size, int off, Charset cs) {
        if (off <= 0 || off >= size) {
            return null;
        }
        int start = info + off;
        int end = start;
        while (end < info + size && d[end] != 0) {
            end++;
        }
        return new String(d, start, end - start, cs);
    }

    private static String utf16(byte[] d, int info, int size, int off) {
        if (off <= 0 || off >= size) {
            return null;
        }
        int start = info + off;
        int end = start;
        while (end + 1 < info + size && (d[end] != 0 || d[end + 1] != 0)) {
            end += 2;
        }
        return new String(d, start, end - start, StandardCharsets.UTF_16LE);
    }
}
