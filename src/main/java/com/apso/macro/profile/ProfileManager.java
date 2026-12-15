package com.apso.macro.profile;

import com.apso.macro.action.ActionType;
import com.apso.macro.action.Binding;
import com.apso.macro.action.ValidationIssue;
import com.apso.macro.device.ControlId;

import java.io.IOException;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lista de perfis e perfil ativo. Os perfis guardados aqui são tratados como imutáveis; a
 * leitura ({@link #active()}) é segura a partir de qualquer thread.
 */
public final class ProfileManager {

    public static final int MAX_PROFILES = 100;
    public static final String DEFAULT_ID = "default";

    public interface Listener {
        default void profilesChanged() {
        }

        default void activeChanged(Profile active) {
        }
    }

    /**
     * Perfil importado aguardando revisão. Nada é gravado nem ativado até {@link #commitImport}.
     *
     * @param profile    perfil já validado, com id livre
     * @param originalId id que veio no arquivo
     */
    public record ImportPreview(Profile profile, String originalId) {
        public boolean idChanged() {
            return !profile.id().equals(originalId);
        }
    }

    private final ProfileRepository repository;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private volatile List<Profile> profiles = List.of();
    private volatile Profile active;
    private volatile List<ProfileRepository.LoadProblem> loadProblems = List.of();

    public ProfileManager(ProfileRepository repository) {
        this.repository = repository;
    }

    public void addListener(Listener l) {
        listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    /** Carrega do disco. Se não houver nenhum perfil válido, cria o perfil padrão. */
    public synchronized void load(String preferredActiveId, String defaultProfileName) throws IOException {
        ProfileRepository.LoadResult result = repository.loadAll();
        loadProblems = result.problems();
        List<Profile> loaded = new ArrayList<>(result.profiles());
        if (loaded.isEmpty()) {
            Profile def = defaultProfile(defaultProfileName);
            repository.save(def);
            loaded.add(def);
        }
        setProfiles(loaded);
        active = find(preferredActiveId).orElse(profiles.get(0));
        fireProfilesChanged();
        fireActiveChanged();
    }

    static Profile defaultProfile(String name) {
        return new Profile(DEFAULT_ID, name == null || name.isBlank() ? "Principal" : name)
                .withBinding(ControlId.KNOB_CW, Binding.simple(ActionType.VOLUME_UP))
                .withBinding(ControlId.KNOB_CCW, Binding.simple(ActionType.VOLUME_DOWN))
                .withBinding(ControlId.KNOB_PRESS, Binding.simple(ActionType.MUTE_TOGGLE));
    }

    public List<ProfileRepository.LoadProblem> loadProblems() {
        return loadProblems;
    }

    public List<Profile> profiles() {
        return profiles;
    }

    public Profile active() {
        return active;
    }

    public Optional<Profile> find(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return profiles.stream().filter(p -> p.id().equals(id)).findFirst();
    }

    /** Ativa o perfil e devolve o nome dele. Seguro para chamar da thread de ações. */
    public Optional<String> activate(String id) {
        synchronized (this) {
            Optional<Profile> p = find(id);
            if (p.isEmpty()) {
                return Optional.empty();
            }
            boolean changed = active == null || !active.id().equals(id);
            active = p.get();
            if (!changed) {
                return Optional.of(active.name());
            }
        }
        fireActiveChanged();
        return Optional.of(active.name());
    }

    /** Valida e grava. Substitui o perfil de mesmo id. */
    public synchronized Profile save(Profile profile) throws IOException, ProfileFormatException {
        Profile clean = profile.copy().normalize();
        List<ValidationIssue> issues = ProfileValidator.validate(clean);
        if (!issues.isEmpty()) {
            throw new ProfileFormatException("validation.profile.invalid", issues.get(0).toString(), issues);
        }
        boolean isNew = find(clean.id()).isEmpty();
        if (isNew && profiles.size() >= MAX_PROFILES) {
            throw new IllegalStateException("profiles.limit");
        }
        repository.save(clean);
        List<Profile> next = new ArrayList<>(profiles);
        next.removeIf(p -> p.id().equals(clean.id()));
        next.add(clean);
        setProfiles(next);
        boolean wasActive = active != null && active.id().equals(clean.id());
        if (wasActive) {
            active = clean;
        }
        fireProfilesChanged();
        if (wasActive) {
            fireActiveChanged();
        }
        return clean;
    }

    public synchronized Profile create(String name) throws IOException, ProfileFormatException {
        Profile p = new Profile(uniqueId(slug(name)), name.strip());
        return save(p);
    }

    public synchronized Profile duplicate(String sourceId, String newName) throws IOException, ProfileFormatException {
        Profile source = find(sourceId).orElseThrow(() -> new IllegalStateException("profiles.notFound"));
        Profile copy = source.withId(uniqueId(slug(newName))).withName(newName.strip());
        return save(copy);
    }

    public synchronized Profile rename(String id, String newName) throws IOException, ProfileFormatException {
        Profile source = find(id).orElseThrow(() -> new IllegalStateException("profiles.notFound"));
        return save(source.withName(newName.strip()));
    }

    public synchronized Profile setColor(String id, String color) throws IOException, ProfileFormatException {
        Profile source = find(id).orElseThrow(() -> new IllegalStateException("profiles.notFound"));
        return save(source.withColor(color));
    }

    /** Remove (o arquivo vai para a pasta de excluídos). O último perfil não pode ser apagado. */
    public void delete(String id) throws IOException {
        boolean activeChanged;
        synchronized (this) {
            if (find(id).isEmpty()) {
                return;
            }
            if (profiles.size() <= 1) {
                throw new IllegalStateException("profiles.lastOne");
            }
            repository.delete(id);
            List<Profile> next = new ArrayList<>(profiles);
            next.removeIf(p -> p.id().equals(id));
            setProfiles(next);
            activeChanged = active != null && active.id().equals(id);
            if (activeChanged) {
                active = profiles.get(0);
            }
        }
        fireProfilesChanged();
        if (activeChanged) {
            fireActiveChanged();
        }
    }

    /** Lê e valida um arquivo para revisão. Não grava e não ativa nada. */
    public synchronized ImportPreview prepareImport(Path file) throws IOException, ProfileFormatException {
        Profile imported = repository.readExternal(file);
        String originalId = imported.id();
        Profile adjusted = imported.withId(uniqueId(originalId));
        return new ImportPreview(adjusted, originalId);
    }

    /** Grava o perfil revisado. Ele entra na lista, mas não é ativado. */
    public synchronized Profile commitImport(ImportPreview preview) throws IOException, ProfileFormatException {
        Profile p = preview.profile();
        if (find(p.id()).isPresent()) {
            p = p.withId(uniqueId(p.id()));
        }
        return save(p);
    }

    public void export(String id, Path file) throws IOException {
        Profile p = find(id).orElseThrow(() -> new IllegalStateException("profiles.notFound"));
        repository.writeExternal(p, file);
    }

    /** Transforma um nome em id: "Edição de Vídeo" -> "edicao-de-video". */
    public static String slug(String name) {
        String base = name == null ? "" : Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (base.length() > 40) {
            base = base.substring(0, 40).replaceAll("-+$", "");
        }
        return base.isEmpty() ? "perfil" : base;
    }

    synchronized String uniqueId(String base) {
        String candidate = base;
        int n = 2;
        while (find(candidate).isPresent()) {
            String suffix = "-" + n++;
            String head = base.length() + suffix.length() > 48 ? base.substring(0, 48 - suffix.length()) : base;
            candidate = head + suffix;
        }
        return candidate;
    }

    private void setProfiles(List<Profile> list) {
        list.sort(Comparator.comparing(Profile::name, String.CASE_INSENSITIVE_ORDER));
        profiles = List.copyOf(list);
    }

    private void fireProfilesChanged() {
        for (Listener l : listeners) {
            l.profilesChanged();
        }
    }

    private void fireActiveChanged() {
        Profile a = active;
        for (Listener l : listeners) {
            l.activeChanged(a);
        }
    }
}
