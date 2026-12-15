package com.apso.macro.persistence;

import com.apso.macro.TestSupport;
import com.apso.macro.action.ActionType;
import com.apso.macro.action.Binding;
import com.apso.macro.device.ControlId;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistenceTest {

    @TempDir
    Path tmp;
    AppPaths paths;
    JsonProfileRepository repo;

    @BeforeEach
    void setUp() throws Exception {
        paths = new AppPaths(tmp.resolve("Macro")).ensureDirectories();
        repo = new JsonProfileRepository(paths);
    }

    @Test
    void saveAndLoadKeepsBindings() throws Exception {
        Profile p = new Profile("jogo", "Jogo")
                .withBinding(ControlId.K3, Binding.simple(ActionType.MEDIA_PLAY_PAUSE));
        repo.save(p);
        ProfileRepository.LoadResult r = repo.loadAll();
        assertTrue(r.problems().isEmpty());
        assertEquals(1, r.profiles().size());
        assertEquals(ActionType.MEDIA_PLAY_PAUSE, r.profiles().get(0).binding(ControlId.K3).type());
    }

    @Test
    void secondSaveKeepsBackupAndNoTempFiles() throws Exception {
        repo.save(new Profile("jogo", "Jogo"));
        repo.save(new Profile("jogo", "Jogo 2"));
        Path file = paths.profilesDir().resolve("jogo.json");
        Path bak = AtomicFiles.backupOf(file);
        assertTrue(Files.exists(bak));
        assertTrue(Files.readString(bak).contains("\"Jogo\""));
        assertTrue(Files.readString(file).contains("\"Jogo 2\""));
        try (var s = Files.list(paths.profilesDir())) {
            assertFalse(s.anyMatch(f -> f.getFileName().toString().endsWith(".tmp")));
        }
    }

    @Test
    void corruptedFileIsRecoveredFromBackup() throws Exception {
        repo.save(new Profile("jogo", "Jogo"));
        repo.save(new Profile("jogo", "Jogo"));
        Files.writeString(paths.profilesDir().resolve("jogo.json"), "{ quebrado", StandardCharsets.UTF_8);
        ProfileRepository.LoadResult r = repo.loadAll();
        assertEquals(1, r.profiles().size());
        assertEquals("load.recoveredFromBackup", r.problems().get(0).messageKey());
    }

    @Test
    void corruptedFileWithoutBackupIsReportedNotFatal() throws Exception {
        repo.save(new Profile("bom", "Bom"));
        Files.writeString(paths.profilesDir().resolve("ruim.json"), "nada a ver", StandardCharsets.UTF_8);
        ProfileRepository.LoadResult r = repo.loadAll();
        assertEquals(1, r.profiles().size());
        assertEquals(1, r.problems().size());
    }

    @Test
    void fileNameMustMatchId() throws Exception {
        Files.writeString(paths.profilesDir().resolve("outro.json"), TestSupport.SPEC_EXAMPLE, StandardCharsets.UTF_8);
        ProfileRepository.LoadResult r = repo.loadAll();
        assertTrue(r.profiles().isEmpty());
        assertEquals("load.idMismatch", r.problems().get(0).messageKey());
    }

    @Test
    void deleteMovesFileToDeletedFolder() throws Exception {
        repo.save(new Profile("velho", "Velho"));
        repo.delete("velho");
        assertFalse(Files.exists(paths.profilesDir().resolve("velho.json")));
        try (var s = Files.list(paths.deletedDir())) {
            assertTrue(s.anyMatch(f -> f.getFileName().toString().startsWith("velho-")));
        }
    }

    @Test
    void settingsRoundTripAndBadFileFallsBackToDefaults() throws Exception {
        SettingsStore store = new SettingsStore(paths.settingsFile());
        AppSettings s = store.load();
        assertEquals("pt-BR", s.language);
        s.language = "en-US";
        s.theme = "light";
        s.windowWidth = 1400;
        s.lastView = "DIAGNOSTICS";
        store.save(s);
        AppSettings back = store.load();
        assertEquals("en-US", back.language);
        assertEquals("light", back.theme);
        assertEquals(1400, back.windowWidth);
        assertEquals("DIAGNOSTICS", back.lastView);

        Files.writeString(paths.settingsFile(), "{{{", StandardCharsets.UTF_8);
        assertEquals("pt-BR", store.load().language);

        Files.writeString(paths.settingsFile(), "{\"language\":\"xx\",\"theme\":\"neon\",\"windowWidth\":5}",
                StandardCharsets.UTF_8);
        AppSettings fixed = store.load();
        assertEquals("pt-BR", fixed.language);
        assertEquals("dark", fixed.theme);
        assertEquals(1180, fixed.windowWidth);
    }
}
