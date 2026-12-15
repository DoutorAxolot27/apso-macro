package com.apso.macro.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstalledAppsTest {

    @TempDir
    Path tmp;

    /** Monta um .lnk mínimo (cabeçalho + LinkInfo com LocalBasePath em ANSI). */
    static byte[] lnk(String target) {
        byte[] path = (target + "\0").getBytes(StandardCharsets.ISO_8859_1);
        int infoHeader = 0x1C;
        int infoSize = infoHeader + 4 + path.length + 1;
        ByteBuffer b = ByteBuffer.allocate(0x4C + infoSize).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0, 0x4C);
        b.putInt(0x14, 0x02); // HasLinkInfo
        int i = 0x4C;
        b.putInt(i, infoSize);
        b.putInt(i + 4, infoHeader);
        b.putInt(i + 8, 0x01); // VolumeIDAndLocalBasePath
        b.putInt(i + 0x0C, infoHeader);
        b.putInt(i + 0x10, infoHeader + 4);
        b.putInt(i + 0x14, 0);
        b.putInt(i + 0x18, infoHeader + 4 + path.length);
        b.position(i + infoHeader + 4);
        b.put(path);
        b.put((byte) 0);
        return b.array();
    }

    @Test
    void readsTheTargetOfAShortcut() {
        assertEquals("C:\\Jogos\\Peppa.exe", LnkTarget.parse(lnk("C:\\Jogos\\Peppa.exe")).orElseThrow());
        assertTrue(LnkTarget.parse(new byte[10]).isEmpty());
        assertTrue(LnkTarget.parse(new byte[200]).isEmpty());
    }

    @Test
    void listsAppsByNameAndSkipsUninstallers() throws Exception {
        Path exe = Files.createFile(tmp.resolve("app.exe"));
        Path start = Files.createDirectories(tmp.resolve("Start Menu").resolve("Discord Inc"));
        Files.write(start.resolve("Discord.lnk"), lnk(exe.toString()));
        Files.write(start.resolve("Uninstall Discord.lnk"), lnk(exe.toString()));
        Files.write(start.resolve("Jogo da Steam.url"), "[InternetShortcut]\r\nURL=steam://rungameid/1\r\n".getBytes());
        Files.write(start.resolve("Quebrado.lnk"), lnk(tmp.resolve("naoexiste.exe").toString()));

        List<InstalledApps.App> apps = InstalledApps.scan(List.of(tmp.resolve("Start Menu")));
        assertEquals(List.of("Discord", "Jogo da Steam", "Quebrado"), apps.stream().map(InstalledApps.App::name).toList());
        assertEquals(exe, apps.get(0).exe());
        assertNull(apps.get(1).exe());
        assertNull(apps.get(2).exe());
    }
}
