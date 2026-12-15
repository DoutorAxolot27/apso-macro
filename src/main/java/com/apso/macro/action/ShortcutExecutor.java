package com.apso.macro.action;

import com.apso.macro.platform.PlatformAdapter;
import com.apso.macro.platform.Shortcut;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/** Envia um atalho de teclado (ex.: Ctrl+Shift+S) para a janela que estiver em foco. */
public final class ShortcutExecutor implements ActionExecutor {

    private final PlatformAdapter platform;

    public ShortcutExecutor(PlatformAdapter platform) {
        this.platform = platform;
    }

    @Override
    public Set<ActionType> types() {
        return EnumSet.of(ActionType.SEND_SHORTCUT);
    }

    @Override
    public Availability availability(ActionType type) {
        return platform.supportsShortcuts()
                ? Availability.AVAILABLE
                : Availability.unavailable("availability.shortcut.unsupported");
    }

    @Override
    public ActionResult execute(Binding binding) {
        if (!platform.supportsShortcuts()) {
            return ActionResult.unsupported("availability.shortcut.unsupported");
        }
        Optional<Shortcut> s = Shortcut.parse(binding.keys());
        if (s.isEmpty()) {
            return ActionResult.failed("validation.keys.invalid");
        }
        try {
            platform.sendShortcut(s.get());
            return ActionResult.ok("result.shortcut.sent", s.get().text());
        } catch (IOException | RuntimeException e) {
            return ActionResult.failed("result.shortcut.failed", s.get().text());
        }
    }
}
