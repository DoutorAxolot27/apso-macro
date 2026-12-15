package com.apso.macro.input;

import com.apso.macro.action.ActionDispatcher;
import com.apso.macro.action.ActionType;
import com.apso.macro.action.Binding;
import com.apso.macro.device.ControlId;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileManager;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Recebe eventos, resolve a ação no perfil ativo e manda para a fila de execução.
 * <ul>
 *   <li>Tecla segurada: só o primeiro PRESS conta; repetições até o RELEASE são ignoradas.</li>
 *   <li>Cada passo do knob (ROTATE) conta como um evento: volume e rolagem não perdem passos.</li>
 *   <li>Ações "pesadas" (abrir app, pasta, site, trocar perfil) do mesmo controle não repetem em
 *       menos de {@link #DEFAULT_OPEN_COOLDOWN_MS} ms: uma rajada não abre 10 janelas.</li>
 *   <li>Duas teclas apertadas juntas (até {@link #DEFAULT_CHORD_WINDOW_MS} ms) disparam a combinação,
 *       se o perfil tiver uma. Só as teclas que fazem parte de alguma combinação esperam essa janela.</li>
 *   <li>Ao desconectar, o estado de teclas seguradas é limpo; reconectar não dispara nada.</li>
 * </ul>
 */
public final class InputRouter implements Consumer<InputEvent> {

    public static final long DEFAULT_CHORD_WINDOW_MS = 250;
    public static final long DEFAULT_OPEN_COOLDOWN_MS = 400;

    private static final Set<ActionType> HEAVY = EnumSet.of(ActionType.OPEN_APP, ActionType.OPEN_PATH,
            ActionType.OPEN_URL, ActionType.SWITCH_PROFILE, ActionType.TYPE_TEXT, ActionType.SEQUENCE,
            ActionType.DISPLAY_RESOLUTION);

    public enum Outcome { DISPATCHED, NO_ACTION, REPEAT_IGNORED, RELEASED, PAUSED, QUEUE_FULL, THROTTLED }

    public record Routed(InputEvent event, Outcome outcome, Binding binding) {
    }

    /** Tecla esperando para ver se vira combinação. */
    private record Pending(InputEvent event, ScheduledFuture<?> flush) {
    }

    private final ProfileManager profiles;
    private final ActionDispatcher dispatcher;
    private final Set<String> held = ConcurrentHashMap.newKeySet();
    private final List<Consumer<Routed>> listeners = new CopyOnWriteArrayList<>();
    private final Map<String, Pending> pending = new HashMap<>();
    private final Map<String, Long> lastHeavy = new HashMap<>();
    private volatile boolean paused;
    private volatile long chordWindowMs = DEFAULT_CHORD_WINDOW_MS;
    private volatile long openCooldownMs = DEFAULT_OPEN_COOLDOWN_MS;
    private ScheduledExecutorService timer;

    public InputRouter(ProfileManager profiles, ActionDispatcher dispatcher) {
        this.profiles = profiles;
        this.dispatcher = dispatcher;
    }

    public void addListener(Consumer<Routed> l) {
        listeners.add(l);
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setChordWindowMillis(long ms) {
        this.chordWindowMs = Math.max(0, ms);
    }

    public void setOpenCooldownMillis(long ms) {
        this.openCooldownMs = Math.max(0, ms);
    }

    /** Chamado quando um dispositivo some: esquece as teclas que estavam seguradas nele. */
    public synchronized void deviceDisconnected(String deviceId) {
        held.removeIf(k -> k.startsWith(deviceId + "|"));
        Pending p = pending.remove(deviceId);
        if (p != null) {
            p.flush().cancel(false);
        }
    }

    @Override
    public synchronized void accept(InputEvent event) {
        String key = event.deviceId() + "|" + event.control().name();
        switch (event.type()) {
            case RELEASE -> {
                held.remove(key);
                notify(event, Outcome.RELEASED, null);
                return;
            }
            case PRESS -> {
                if (!held.add(key)) {
                    notify(event, Outcome.REPEAT_IGNORED, null);
                    return;
                }
            }
            case ROTATE -> {
                // cada passo é um evento legítimo
            }
        }
        if (paused) {
            notify(event, Outcome.PAUSED, null);
            return;
        }
        Profile active = profiles.active();
        if (active == null) {
            notify(event, Outcome.NO_ACTION, null);
            return;
        }

        Pending waiting = pending.remove(event.deviceId());
        if (waiting != null) {
            waiting.flush().cancel(false);
            if (event.type() == InputEvent.Type.PRESS) {
                var chord = ControlId.chord(waiting.event().control(), event.control());
                if (chord.isPresent() && !active.binding(chord.get()).isNone()) {
                    InputEvent combo = new InputEvent(event.deviceId(), chord.get(), InputEvent.Type.PRESS, event.time());
                    route(combo, active);
                    return;
                }
            }
            // Não formou combinação: a tecla que esperava roda agora, antes desta.
            route(waiting.event(), active);
        }

        if (event.type() == InputEvent.Type.PRESS && chordWindowMs > 0 && hasChordWith(active, event.control())) {
            ScheduledFuture<?> f = timer().schedule(() -> flushPending(event), chordWindowMs, TimeUnit.MILLISECONDS);
            pending.put(event.deviceId(), new Pending(event, f));
            return;
        }
        route(event, active);
    }

    private synchronized void flushPending(InputEvent event) {
        Pending p = pending.get(event.deviceId());
        if (p == null || p.event() != event) {
            return;
        }
        pending.remove(event.deviceId());
        if (paused) {
            notify(event, Outcome.PAUSED, null);
            return;
        }
        Profile active = profiles.active();
        if (active == null) {
            notify(event, Outcome.NO_ACTION, null);
            return;
        }
        route(event, active);
    }

    private static boolean hasChordWith(Profile profile, ControlId control) {
        if (!ControlId.KEYS.contains(control)) {
            return false;
        }
        for (ControlId other : ControlId.KEYS) {
            var chord = ControlId.chord(control, other);
            if (chord.isPresent() && !profile.binding(chord.get()).isNone()) {
                return true;
            }
        }
        return false;
    }

    private void route(InputEvent event, Profile active) {
        Binding binding = active.binding(event.control());
        if (binding.isNone()) {
            notify(event, Outcome.NO_ACTION, binding);
            return;
        }
        if (HEAVY.contains(binding.type()) && openCooldownMs > 0) {
            String k = event.deviceId() + "|" + event.control().name();
            long now = System.nanoTime();
            Long last = lastHeavy.get(k);
            if (last != null && now - last < TimeUnit.MILLISECONDS.toNanos(openCooldownMs)) {
                notify(event, Outcome.THROTTLED, binding);
                return;
            }
            lastHeavy.put(k, now);
        }
        boolean queued = dispatcher.submit("device", event.control(), binding, active.id());
        notify(event, queued ? Outcome.DISPATCHED : Outcome.QUEUE_FULL, binding);
    }

    private ScheduledExecutorService timer() {
        if (timer == null) {
            timer = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "apso-macro-chords");
                t.setDaemon(true);
                return t;
            });
        }
        return timer;
    }

    private void notify(InputEvent event, Outcome outcome, Binding binding) {
        Routed r = new Routed(event, outcome, binding);
        for (Consumer<Routed> l : listeners) {
            l.accept(r);
        }
    }
}
