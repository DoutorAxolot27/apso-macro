package com.apso.macro.persistence;

import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileFormatException;
import com.apso.macro.profile.ProfileRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Um arquivo JSON por perfil em {@code profiles/}. Se um arquivo estiver corrompido e houver um
 * {@code .bak} válido, o backup é usado e o problema é informado.
 */
public final class JsonProfileRepository implements ProfileRepository {

    private static final Logger LOG = Logger.getLogger(JsonProfileRepository.class.getName());
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final AppPaths paths;

    public JsonProfileRepository(AppPaths paths) {
        this.paths = paths;
    }

    private Path fileFor(String id) {
        return paths.profilesDir().resolve(id + ".json");
    }

    @Override
    public LoadResult loadAll() throws IOException {
        Files.createDirectories(paths.profilesDir());
        List<Profile> profiles = new ArrayList<>();
        List<LoadProblem> problems = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(paths.profilesDir(), "*.json")) {
            for (Path file : files) {
                Profile p = readWithBackup(file, problems);
                if (p == null) {
                    continue;
                }
                String expected = file.getFileName().toString().replaceFirst("\\.json$", "");
                if (!p.id().equals(expected)) {
                    problems.add(new LoadProblem(file, "load.idMismatch", p.id()));
                    continue;
                }
                if (seen.add(p.id())) {
                    profiles.add(p);
                }
            }
        }
        profiles.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return new LoadResult(profiles, problems);
    }

    private Profile readWithBackup(Path file, List<LoadProblem> problems) {
        try {
            return ProfileCodec.decode(read(file));
        } catch (ProfileFormatException | IOException e) {
            String key = e instanceof ProfileFormatException pfe ? pfe.messageKey() : "load.ioError";
            LOG.warning("Perfil com problema: " + file.getFileName() + " (" + e.getMessage() + ")");
            Path bak = AtomicFiles.backupOf(file);
            if (Files.exists(bak)) {
                try {
                    Profile recovered = ProfileCodec.decode(read(bak));
                    problems.add(new LoadProblem(file, "load.recoveredFromBackup", key));
                    return recovered;
                } catch (ProfileFormatException | IOException ignored) {
                    // backup também inválido
                }
            }
            problems.add(new LoadProblem(file, key, e.getMessage()));
            return null;
        }
    }

    private static String read(Path file) throws IOException {
        if (Files.size(file) > ProfileCodec.MAX_BYTES) {
            throw new IOException("file too large");
        }
        return Files.readString(file, StandardCharsets.UTF_8);
    }

    @Override
    public void save(Profile profile) throws IOException {
        AtomicFiles.writeString(fileFor(profile.id()), ProfileCodec.encode(profile), true);
    }

    @Override
    public void delete(String profileId) throws IOException {
        Path file = fileFor(profileId);
        if (!Files.exists(file)) {
            return;
        }
        Files.createDirectories(paths.deletedDir());
        Path dest = paths.deletedDir().resolve(profileId + "-" + LocalDateTime.now().format(STAMP) + ".json");
        Files.move(file, dest, StandardCopyOption.REPLACE_EXISTING);
        Files.deleteIfExists(AtomicFiles.backupOf(file));
    }

    @Override
    public Profile readExternal(Path file) throws IOException, ProfileFormatException {
        return ProfileCodec.decode(read(file));
    }

    @Override
    public void writeExternal(Profile profile, Path file) throws IOException {
        AtomicFiles.writeString(file, ProfileCodec.encode(profile), false);
    }
}
