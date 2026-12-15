package com.apso.macro.action;

import com.apso.macro.platform.PlatformAdapter;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;

/** Digita um texto pronto na janela em foco. O texto nunca vai para o log. */
public final class TypeTextExecutor implements ActionExecutor {

    private final PlatformAdapter platform;

    public TypeTextExecutor(PlatformAdapter platform) {
        this.platform = platform;
    }

    @Override
    public Set<ActionType> types() {
        return EnumSet.of(ActionType.TYPE_TEXT);
    }

    @Override
    public Availability availability(ActionType type) {
        return platform.supportsTyping()
                ? Availability.AVAILABLE
                : Availability.unavailable("availability.text.unsupported");
    }

    @Override
    public ActionResult execute(Binding binding) {
        if (!platform.supportsTyping()) {
            return ActionResult.unsupported("availability.text.unsupported");
        }
        try {
            platform.typeText(binding.text());
            return ActionResult.ok("result.text.typed", String.valueOf(binding.text().length()));
        } catch (IOException | RuntimeException e) {
            return ActionResult.failed("result.text.failed");
        }
    }
}
