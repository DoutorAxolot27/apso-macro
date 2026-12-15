package com.apso.macro.profile;

import com.apso.macro.TestSupport;
import com.apso.macro.action.ActionType;
import com.apso.macro.action.Binding;
import com.apso.macro.device.ControlId;
import com.apso.macro.persistence.AppPaths;
import com.apso.macro.persistence.JsonProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileManagerTest {

    @TempDir
    Path tmp;
    AppPaths paths;
    ProfileManager manager;

    @BeforeEach
    void setUp() throws Exception {
        paths = new AppPaths(tmp.resolve("Macro")).ensureDirectories();
        manager = new ProfileManager(new JsonProfileRepository(paths));
        manager.load("default", "Principal");
    }

    @Test
    void firstRunCreatesDefaultProfileWithKnobVolume() {
        assertEquals(1, manager.profiles().size());
        Profile p = manager.active();
        assertEquals("default", p.id());
        assertEquals(ActionType.VOLUME_UP, p.binding(ControlId.KNOB_CW).type());
        assertEquals(ActionType.NONE, p.binding(ControlId.K1).type());
        assertTrue(Files.exists(paths.profilesDir().resolve("default.json")));
    }

    @Test
    void createDuplicateRenameAndPersist() throws Exception {
        Profile edit = manager.create("Edição de Vídeo");
        assertEquals("edicao-de-video", edit.id());
        manager.save(edit.withBinding(ControlId.K1, Binding.openUrl("https://emgngroup.com/")));

        Profile copy = manager.duplicate(edit.id(), "Edição de Vídeo");
        assertEquals("edicao-de-video-2", copy.id());
        assertEquals(ActionType.OPEN_URL, copy.binding(ControlId.K1).type());

        manager.rename(copy.id(), "Live");
        assertEquals("Live", manager.find(copy.id()).orElseThrow().name());

        // reabrir a partir do disco: o perfil persiste depois de reiniciar
        ProfileManager reopened = new ProfileManager(new JsonProfileRepository(paths));
        reopened.load(edit.id(), "Principal");
        assertEquals(3, reopened.profiles().size());
        assertEquals(edit.id(), reopened.active().id());
        assertEquals(ActionType.OPEN_URL, reopened.active().binding(ControlId.K1).type());
    }

    @Test
    void invalidProfileIsNotSaved() {
        Profile bad = manager.active().withBinding(ControlId.K2, Binding.openUrl("javascript:alert(1)"));
        assertThrows(ProfileFormatException.class, () -> manager.save(bad));
        assertEquals(ActionType.NONE, manager.active().binding(ControlId.K2).type());
    }

    @Test
    void deleteActiveFallsBackAndLastProfileIsProtected() throws Exception {
        Profile other = manager.create("Outro");
        manager.activate(other.id());
        manager.delete(other.id());
        assertEquals("default", manager.active().id());
        assertThrows(IllegalStateException.class, () -> manager.delete("default"));
    }

    @Test
    void importIsPreviewedNotActivatedAndGetsFreeId() throws Exception {
        Path file = tmp.resolve("perfil-externo.json");
        Files.writeString(file, TestSupport.SPEC_EXAMPLE, StandardCharsets.UTF_8);

        ProfileManager.ImportPreview preview = manager.prepareImport(file);
        assertTrue(preview.idChanged(), "id 'default' já existe aqui");
        assertNotEquals("default", preview.profile().id());
        // nada foi gravado antes de confirmar
        assertEquals(1, manager.profiles().size());

        Profile imported = manager.commitImport(preview);
        assertEquals(2, manager.profiles().size());
        assertEquals("default", manager.active().id(), "importar não ativa o perfil");
        assertEquals(ActionType.OPEN_APP, imported.binding(ControlId.K1).type());
    }

    @Test
    void importRejectsMalformedFile() throws Exception {
        Path file = tmp.resolve("ruim.json");
        Files.writeString(file, "{\"schemaVersion\":1,\"id\":\"x\",\"name\":\"X\",\"bindings\":{\"K1\":"
                + "{\"type\":\"OPEN_URL\",\"url\":\"file:///C:/\"}}}", StandardCharsets.UTF_8);
        assertThrows(ProfileFormatException.class, () -> manager.prepareImport(file));
        assertEquals(1, manager.profiles().size());
    }

    @Test
    void exportWritesReadableJson() throws Exception {
        Path out = tmp.resolve("export.json");
        manager.export("default", out);
        assertTrue(Files.readString(out).contains("\"schemaVersion\": 1"));
    }

    @Test
    void slugHandlesAccentsAndSymbols() {
        assertEquals("pvp-1-8-9", ProfileManager.slug("PvP 1.8.9"));
        assertEquals("acao-rapida", ProfileManager.slug("  Ação   Rápida!! "));
        assertEquals("perfil", ProfileManager.slug("***"));
    }
}
