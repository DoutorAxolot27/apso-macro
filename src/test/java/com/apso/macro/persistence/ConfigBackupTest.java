package com.apso.macro.persistence;

import com.apso.macro.action.Binding;
import com.apso.macro.device.ControlId;
import com.apso.macro.device.hid.LearnedMapping;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileFormatException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConfigBackupTest {

    @TempDir
    Path dir;

    @Test
    void exportThenImportKeepsProfilesMappingAndActive() throws Exception {
        Profile a = new Profile("default", "Principal").withColor("#2ECC71")
                .withBinding(ControlId.K1, Binding.sendShortcut("Ctrl+Shift+S"));
        Profile b = new Profile("jogo", "Jogo");
        LearnedMapping m = new LearnedMapping();
        m.controls.put("K1", "kb:MI_00:0x31");
        Path zip = dir.resolve("cfg.zip");

        ConfigBackup.write(zip, List.of(a, b), m, "jogo", "0.2.0");
        ConfigBackup.Contents c = ConfigBackup.read(zip);

        assertEquals(List.of(a, b), c.profiles());
        assertNotNull(c.mapping());
        assertEquals("kb:MI_00:0x31", c.mapping().controls.get("K1"));
        assertEquals("jogo", c.activeProfileId());
        assertEquals(List.of(), c.problems());
    }

    @Test
    void rejectsFilesThatAreNotBackupsAndSkipsBadProfiles() throws Exception {
        Path notZip = dir.resolve("x.zip");
        Files.writeString(notZip, "oi");
        assertThrows(ProfileFormatException.class, () -> ConfigBackup.read(notZip));

        Path noManifest = zip("y.zip", "profiles/a.json", "{\"schemaVersion\":1,\"id\":\"a\",\"name\":\"A\",\"bindings\":{}}");
        assertThrows(ProfileFormatException.class, () -> ConfigBackup.read(noManifest));

        Path mixed = zip("z.zip",
                ConfigBackup.MANIFEST, "{\"format\":\"apso-macro-backup\",\"schemaVersion\":1}",
                "profiles/a.json", "{\"schemaVersion\":1,\"id\":\"a\",\"name\":\"A\",\"bindings\":{}}",
                "profiles/ruim.json", "{ isso não é json",
                "../../fora.json", "{}");
        ConfigBackup.Contents c = ConfigBackup.read(mixed);
        assertEquals(1, c.profiles().size());
        assertEquals(List.of("profiles/ruim.json"), c.problems());
    }

    private Path zip(String name, String... entries) throws Exception {
        Path p = dir.resolve(name);
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(p))) {
            for (int i = 0; i < entries.length; i += 2) {
                z.putNextEntry(new ZipEntry(entries[i]));
                z.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
            }
        }
        return p;
    }
}
