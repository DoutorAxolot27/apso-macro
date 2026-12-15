package com.apso.macro.action;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Abre um aplicativo por caminho absoluto. O comando é montado como lista de argumentos
 * (ProcessBuilder), nunca concatenado numa linha de shell. Não espera o processo terminar.
 */
public final class OpenAppExecutor implements ActionExecutor {

    /** Ponto de troca para testes: quem de fato inicia o processo. */
    @FunctionalInterface
    public interface ProcessStarter {
        void start(List<String> command, File workingDir) throws IOException;
    }

    public static final ProcessStarter DEFAULT_STARTER = (command, dir) -> new ProcessBuilder(command)
            .directory(dir)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();

    private final ProcessStarter starter;

    public OpenAppExecutor() {
        this(DEFAULT_STARTER);
    }

    public OpenAppExecutor(ProcessStarter starter) {
        this.starter = starter;
    }

    @Override
    public Set<ActionType> types() {
        return Set.of(ActionType.OPEN_APP);
    }

    @Override
    public ActionResult execute(Binding binding) {
        Path exe = Path.of(binding.path());
        if (!Files.exists(exe)) {
            return ActionResult.failed("result.app.notFound", binding.path());
        }
        if (!Files.isRegularFile(exe)) {
            return ActionResult.failed("result.app.notFile", binding.path());
        }
        List<String> command = new ArrayList<>();
        command.add(exe.toString());
        command.addAll(binding.argsOrEmpty());
        try {
            starter.start(command, exe.getParent() == null ? null : exe.getParent().toFile());
            return ActionResult.ok("result.app.started", exe.getFileName().toString());
        } catch (IOException e) {
            return ActionResult.failed("result.app.failed", exe.getFileName().toString());
        }
    }
}
