package com.apso.macro.input;

import com.apso.macro.TestSupport.RecordingExecutor;
import com.apso.macro.action.ActionDispatcher;
import com.apso.macro.action.ActionRegistry;
import com.apso.macro.action.ActionType;
import com.apso.macro.action.Binding;
import com.apso.macro.action.SwitchProfileExecutor;
import com.apso.macro.device.ControlId;
import com.apso.macro.device.mock.VirtualMacroPad;
import com.apso.macro.persistence.AppPaths;
import com.apso.macro.persistence.JsonProfileRepository;
import com.apso.macro.profile.Profile;
import com.apso.macro.profile.ProfileManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Simulador → roteador → fila → executor, sem hardware e sem abrir nada de verdade. */
class RoutingTest {

    @TempDir
    Path tmp;

    ProfileManager profiles;
    RecordingExecutor recorder;
    ActionDispatcher dispatcher;
    VirtualMacroPad pad;
    InputRouter router;
    List<InputRouter.Outcome> outcomes = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        profiles = new ProfileManager(new JsonProfileRepository(new AppPaths(tmp).ensureDirectories()));
        profiles.load("default", "Principal");
        recorder = new RecordingExecutor(ActionType.OPEN_URL, ActionType.VOLUME_UP, ActionType.VOLUME_DOWN,
                ActionType.MUTE_TOGGLE, ActionType.MEDIA_NEXT);
        ActionRegistry registry = new ActionRegistry()
                .register(recorder)
                .register(new SwitchProfileExecutor(profiles::activate));
        dispatcher = new ActionDispatcher(registry);
        pad = new VirtualMacroPad();
        router = new InputRouter(profiles, dispatcher);
        router.setOpenCooldownMillis(0);
        router.addListener(r -> outcomes.add(r.outcome()));
        pad.addInputListener(router);
        pad.addDeviceListener(new com.apso.macro.device.DeviceProvider.DeviceListener() {
            @Override
            public void connected(com.apso.macro.device.DeviceDescriptor d) {
            }

            @Override
            public void disconnected(com.apso.macro.device.DeviceDescriptor d) {
                router.deviceDisconnected(d.id());
            }
        });
        pad.start();

        Profile p = profiles.active();
        for (int i = 0; i < 6; i++) {
            ControlId k = ControlId.values()[i];
            p = p.withBinding(k, Binding.openUrl("https://example.com/" + k.name()));
        }
        profiles.save(p);
    }

    @AfterEach
    void tearDown() {
        dispatcher.close();
    }

    private void idle() throws InterruptedException {
        assertTrue(dispatcher.awaitIdle(5, TimeUnit.SECONDS));
    }

    @Test
    void eachVirtualKeyRunsExactlyItsOwnAction() throws Exception {
        for (int i = 0; i < 6; i++) {
            pad.tap(ControlId.values()[i]);
        }
        idle();
        assertEquals(6, recorder.executed.size());
        for (int i = 0; i < 6; i++) {
            assertEquals("https://example.com/K" + (i + 1), recorder.executed.get(i).url());
        }
    }

    @Test
    void knobStepsAreEachCounted() throws Exception {
        pad.tap(ControlId.KNOB_CW);
        pad.tap(ControlId.KNOB_CW);
        pad.tap(ControlId.KNOB_CCW);
        pad.tap(ControlId.KNOB_PRESS);
        idle();
        assertEquals(List.of(ActionType.VOLUME_UP, ActionType.VOLUME_UP, ActionType.VOLUME_DOWN, ActionType.MUTE_TOGGLE),
                recorder.executed.stream().map(Binding::type).toList());
    }

    @Test
    void heldKeyRepeatIsIgnoredUntilRelease() throws Exception {
        pad.pressDown(ControlId.K1);
        pad.pressDown(ControlId.K1);
        pad.pressDown(ControlId.K1);
        pad.release(ControlId.K1);
        pad.tap(ControlId.K1);
        idle();
        assertEquals(2, recorder.executed.size());
        assertEquals(2, outcomes.stream().filter(o -> o == InputRouter.Outcome.REPEAT_IGNORED).count());
    }

    @Test
    void disconnectAndReconnectDoNotFireActions() throws Exception {
        pad.pressDown(ControlId.K2);
        idle();
        pad.setConnected(false);
        pad.tap(ControlId.K3); // desconectado: não chega nada
        pad.setConnected(true);
        idle();
        assertEquals(1, recorder.executed.size());
        // a tecla que estava segurada foi esquecida: o próximo PRESS conta normalmente
        pad.pressDown(ControlId.K2);
        idle();
        assertEquals(2, recorder.executed.size());
    }

    @Test
    void pausedRouterRunsNothing() throws Exception {
        router.setPaused(true);
        pad.tap(ControlId.K1);
        pad.tap(ControlId.KNOB_CW);
        idle();
        assertTrue(recorder.executed.isEmpty());
        assertTrue(outcomes.contains(InputRouter.Outcome.PAUSED));
    }

    @Test
    void noneBindingDoesNothing() throws Exception {
        Profile p = profiles.active().withBinding(ControlId.K4, Binding.none());
        profiles.save(p);
        pad.tap(ControlId.K4);
        idle();
        assertTrue(recorder.executed.isEmpty());
        assertTrue(outcomes.contains(InputRouter.Outcome.NO_ACTION));
    }

    @Test
    void switchProfileOnlyChangesActiveProfile() throws Exception {
        Profile second = profiles.create("Segundo");
        profiles.save(second
                .withBinding(ControlId.K1, Binding.switchProfile("default"))
                .withBinding(ControlId.K2, Binding.simple(ActionType.MEDIA_NEXT)));
        profiles.save(profiles.active().withBinding(ControlId.K5, Binding.switchProfile(second.id())));

        pad.tap(ControlId.K5);
        idle();
        assertEquals(second.id(), profiles.active().id());
        assertTrue(recorder.executed.isEmpty(), "trocar perfil não executa ações do destino");

        pad.tap(ControlId.K2);
        idle();
        assertEquals(ActionType.MEDIA_NEXT, recorder.executed.get(0).type());

        pad.tap(ControlId.K1);
        idle();
        assertEquals("default", profiles.active().id());
    }

    @Test
    void twoKeysTogetherRunTheChordInsteadOfEachKey() throws Exception {
        profiles.save(profiles.active().withBinding(ControlId.K1_K2, Binding.simple(ActionType.MEDIA_NEXT)));
        pad.tap(ControlId.K1);
        pad.tap(ControlId.K2);
        idle();
        assertEquals(List.of(ActionType.MEDIA_NEXT), recorder.executed.stream().map(Binding::type).toList());
    }

    @Test
    void keyInAChordStillWorksAloneAfterTheWindow() throws Exception {
        router.setChordWindowMillis(60);
        profiles.save(profiles.active().withBinding(ControlId.K1_K2, Binding.simple(ActionType.MEDIA_NEXT)));
        pad.tap(ControlId.K1);
        Thread.sleep(250);
        pad.tap(ControlId.K3); // K3 não faz parte de combinação: roda na hora
        idle();
        assertEquals(List.of("https://example.com/K1", "https://example.com/K3"),
                recorder.executed.stream().map(Binding::url).toList());
    }

    @Test
    void burstOfTheSameOpenActionIsThrottledButKnobStepsAreNot() throws Exception {
        router.setOpenCooldownMillis(10_000);
        for (int i = 0; i < 5; i++) {
            pad.tap(ControlId.K1);
            pad.tap(ControlId.KNOB_CW);
        }
        idle();
        assertEquals(1, recorder.executed.stream().filter(b -> b.type() == ActionType.OPEN_URL).count());
        assertEquals(5, recorder.executed.stream().filter(b -> b.type() == ActionType.VOLUME_UP).count());
        assertEquals(4, outcomes.stream().filter(o -> o == InputRouter.Outcome.THROTTLED).count());
    }
}
