package com.apso.macro.action;

import com.apso.macro.platform.MediaKey;
import com.apso.macro.platform.PlatformAdapter;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Set;

/** Volume, silenciar e controle de reprodução, enviados como teclas multimídia do sistema. */
public final class MediaExecutor implements ActionExecutor {

    private final PlatformAdapter platform;

    public MediaExecutor(PlatformAdapter platform) {
        this.platform = platform;
    }

    @Override
    public Set<ActionType> types() {
        return EnumSet.of(ActionType.VOLUME_UP, ActionType.VOLUME_DOWN, ActionType.MUTE_TOGGLE,
                ActionType.MEDIA_PLAY_PAUSE, ActionType.MEDIA_NEXT, ActionType.MEDIA_PREVIOUS);
    }

    @Override
    public Availability availability(ActionType type) {
        return platform.supportsMediaKeys()
                ? Availability.AVAILABLE
                : Availability.unavailable("availability.media.unsupported");
    }

    @Override
    public ActionResult execute(Binding binding) {
        if (!platform.supportsMediaKeys()) {
            return ActionResult.unsupported("availability.media.unsupported");
        }
        MediaKey key = switch (binding.type()) {
            case VOLUME_UP -> MediaKey.VOLUME_UP;
            case VOLUME_DOWN -> MediaKey.VOLUME_DOWN;
            case MUTE_TOGGLE -> MediaKey.VOLUME_MUTE;
            case MEDIA_PLAY_PAUSE -> MediaKey.PLAY_PAUSE;
            case MEDIA_NEXT -> MediaKey.NEXT_TRACK;
            case MEDIA_PREVIOUS -> MediaKey.PREVIOUS_TRACK;
            default -> throw new IllegalArgumentException(binding.type().name());
        };
        try {
            platform.sendMediaKey(key);
            return ActionResult.ok("result.media.sent", binding.type().name());
        } catch (IOException | RuntimeException e) {
            return ActionResult.failed("result.media.failed", binding.type().name());
        }
    }
}
