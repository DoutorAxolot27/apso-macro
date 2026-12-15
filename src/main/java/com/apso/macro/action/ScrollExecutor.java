package com.apso.macro.action;

import com.apso.macro.platform.PlatformAdapter;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;

/** Rolar para cima/baixo, como a rodinha do mouse (bom para o knob). */
public final class ScrollExecutor implements ActionExecutor {

    /** Passos de rodinha por evento (3 linhas cada, no padrão do Windows). */
    static final int NOTCHES = 1;

    private final PlatformAdapter platform;

    public ScrollExecutor(PlatformAdapter platform) {
        this.platform = platform;
    }

    @Override
    public Set<ActionType> types() {
        return EnumSet.of(ActionType.SCROLL_UP, ActionType.SCROLL_DOWN);
    }

    @Override
    public Availability availability(ActionType type) {
        return platform.supportsScroll()
                ? Availability.AVAILABLE
                : Availability.unavailable("availability.scroll.unsupported");
    }

    @Override
    public ActionResult execute(Binding binding) {
        if (!platform.supportsScroll()) {
            return ActionResult.unsupported("availability.scroll.unsupported");
        }
        try {
            platform.scroll(binding.type() == ActionType.SCROLL_UP ? NOTCHES : -NOTCHES);
            return ActionResult.ok("result.scroll.sent", binding.type().name());
        } catch (IOException | RuntimeException e) {
            return ActionResult.failed("result.scroll.failed", binding.type().name());
        }
    }
}
