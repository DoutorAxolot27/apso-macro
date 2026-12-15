package com.apso.macro.action;

import com.apso.macro.platform.PlatformAdapter;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/** OPEN_PATH (arquivo/pasta com o app padrão) e OPEN_URL (navegador padrão). */
public final class OpenTargetExecutor implements ActionExecutor {

    private final PlatformAdapter platform;

    public OpenTargetExecutor(PlatformAdapter platform) {
        this.platform = platform;
    }

    @Override
    public Set<ActionType> types() {
        return Set.of(ActionType.OPEN_PATH, ActionType.OPEN_URL);
    }

    @Override
    public ActionResult execute(Binding binding) {
        return binding.type() == ActionType.OPEN_URL ? openUrl(binding.url()) : openPath(binding.path());
    }

    private ActionResult openPath(String rawPath) {
        Path path = Path.of(rawPath);
        if (!Files.exists(path)) {
            return ActionResult.failed("result.path.notFound", rawPath);
        }
        try {
            platform.openPath(path);
            return ActionResult.ok("result.path.opened", nameOf(path));
        } catch (IOException | RuntimeException e) {
            return ActionResult.failed("result.path.failed", nameOf(path));
        }
    }

    private ActionResult openUrl(String rawUrl) {
        URI uri = URI.create(rawUrl.strip());
        try {
            platform.openUrl(uri);
            return ActionResult.ok("result.url.opened", uri.getHost());
        } catch (IOException | RuntimeException e) {
            return ActionResult.failed("result.url.failed", uri.getHost());
        }
    }

    private static String nameOf(Path path) {
        Path name = path.getFileName();
        return name == null ? path.toString() : name.toString();
    }
}
