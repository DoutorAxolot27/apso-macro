package com.apso.macro.action;

import com.apso.macro.platform.DisplayModes;
import com.apso.macro.platform.PlatformAdapter;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;

/** Troca a resolução da tela principal e, apertando de novo, volta para a normal. */
public final class DisplayExecutor implements ActionExecutor {

    private final PlatformAdapter platform;

    public DisplayExecutor(PlatformAdapter platform) {
        this.platform = platform;
    }

    @Override
    public Set<ActionType> types() {
        return EnumSet.of(ActionType.DISPLAY_RESOLUTION);
    }

    @Override
    public Availability availability(ActionType type) {
        return platform.supportsDisplay() ? Availability.AVAILABLE
                : Availability.unavailable("availability.display.unsupported");
    }

    @Override
    public ActionResult execute(Binding binding) {
        if (!platform.supportsDisplay()) {
            return ActionResult.unsupported("availability.display.unsupported");
        }
        var mode = DisplayModes.parse(binding.display()).orElse(null);
        if (mode == null) {
            return ActionResult.failed("validation.display.invalid");
        }
        try {
            return switch (platform.toggleDisplay(mode.width(), mode.height())) {
                case CHANGED -> ActionResult.ok("result.display.changed", mode.text());
                case RESTORED -> ActionResult.ok("result.display.restored");
                case UNSUPPORTED_MODE -> ActionResult.failed("result.display.unsupportedMode", mode.text());
                case FAILED -> ActionResult.failed("result.display.failed");
            };
        } catch (IOException | RuntimeException | Error e) {
            return ActionResult.failed("result.display.failed");
        }
    }
}
