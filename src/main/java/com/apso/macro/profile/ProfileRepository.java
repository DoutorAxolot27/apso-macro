package com.apso.macro.profile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Armazenamento de perfis. A implementação padrão grava JSON com escrita atômica e backup. */
public interface ProfileRepository {

    /** Lê todos os perfis. Arquivos com problema não derrubam a leitura: vão para {@link LoadResult#problems()}. */
    LoadResult loadAll() throws IOException;

    void save(Profile profile) throws IOException;

    /** Remove o perfil da lista. A implementação padrão move o arquivo para uma pasta de excluídos. */
    void delete(String profileId) throws IOException;

    /** Lê e valida um arquivo externo (importação). Não grava nada. */
    Profile readExternal(Path file) throws IOException, ProfileFormatException;

    /** Grava o perfil num arquivo escolhido pelo usuário (exportação). */
    void writeExternal(Profile profile, Path file) throws IOException;

    record LoadResult(List<Profile> profiles, List<LoadProblem> problems) {
        public LoadResult {
            profiles = List.copyOf(profiles);
            problems = List.copyOf(problems);
        }
    }

    /**
     * @param file       arquivo com problema
     * @param messageKey chave de tradução
     * @param detail     detalhe técnico (pode ser null)
     */
    record LoadProblem(Path file, String messageKey, String detail) {
    }
}
