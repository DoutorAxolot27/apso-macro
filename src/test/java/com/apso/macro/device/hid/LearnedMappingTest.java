package com.apso.macro.device.hid;

import com.apso.macro.device.ControlId;
import com.apso.macro.device.windows.RawInputMonitor;
import com.apso.macro.device.windows.RealPadSource;
import com.apso.macro.input.InputEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LearnedMappingTest {

    private static final String CTRL = "MI_00 Ctrl (VK 0x11)";
    private static final String SHIFT = "MI_00 Shift (VK 0x10)";
    private static final String ALT = "MI_00 Alt (VK 0x12)";

    /** O resultado real do Teste guiado de 15/12/2026. */
    private static GuidedTest measured() {
        GuidedTest t = new GuidedTest();
        t.start();
        for (int i = 1; i <= 6; i++) {
            t.record(CTRL);
            t.record(SHIFT);
            t.record(ALT);
            t.record(String.format("MI_00 %d (VK 0x%02X)", i, 0x30 + i));
            t.next();
        }
        t.record("MI_02/Col02 Volume-");
        t.next();
        t.record("MI_02/Col02 Volume+");
        t.next();
        t.record("MI_02/Col02 Play/Pause");
        t.next();
        return t;
    }

    @Test
    void keysUseTheDigitAndMediaStaysWithTheDevice() {
        LearnedMapping m = LearnedMapping.fromGuided(measured(), "2026-12-15T01:00");
        assertEquals("MI_00 1 (VK 0x31)", m.controls.get("K1"));
        assertEquals("MI_02/Col02 Play/Pause", m.controls.get("KNOB_PRESS"));
        assertTrue(m.duplicates().isEmpty());
        Map<String, ControlId> usable = m.usable();
        assertEquals(6, usable.size());
        assertEquals(ControlId.K6, usable.get("MI_00 6 (VK 0x36)"));
        assertEquals(List.of(ControlId.KNOB_CW, ControlId.KNOB_CCW, ControlId.KNOB_PRESS), m.nativeControls());
    }

    @Test
    void factoryConfigHasRepeatedKeysThatAreNotUsed() {
        GuidedTest t = new GuidedTest();
        t.start();
        t.record("MI_02/Col02 Volume+");
        t.next();
        for (int i = 2; i <= 6; i++) {
            t.record("MI_00 C (VK 0x43)");
            t.next();
        }
        LearnedMapping m = LearnedMapping.fromGuided(t, "x");
        assertEquals(List.of(List.of(ControlId.K2, ControlId.K3, ControlId.K4, ControlId.K5, ControlId.K6)),
                m.duplicates());
        assertTrue(m.usable().isEmpty());
    }

    @Test
    void onlyModifiersMeansNoTrigger() {
        GuidedTest t = new GuidedTest();
        t.start();
        t.record(CTRL);
        t.record(SHIFT);
        t.next();
        assertTrue(LearnedMapping.fromGuided(t, "x").controls.isEmpty());
    }

    @Test
    void realPadTurnsKeysIntoPressAndRelease() {
        RealPadSource pad = new RealPadSource();
        pad.setMapping(LearnedMapping.fromGuided(measured(), "x"));
        List<InputEvent> got = new ArrayList<>();
        pad.addInputListener(got::add);
        pad.start();
        HidDevicePath mi00 = HidDevicePath.parse("HID#VID_1189&PID_8890&MI_00#x").orElseThrow();
        HidDevicePath media = HidDevicePath.parse("HID#VID_1189&PID_8890&MI_02&Col02#x").orElseThrow();

        pad.accept(key(mi00, 0x11, true));   // Ctrl: ignorado
        pad.accept(key(mi00, 0x33, true));   // 3 -> K3
        pad.accept(key(mi00, 0x33, false));
        pad.accept(key(mi00, 0x11, false));
        pad.accept(key(mi00, 0x43, true));   // C: não aprendido
        pad.accept(new RawInputMonitor.RawEvent(Instant.now(), media, RawInputMonitor.RawEvent.Kind.HID,
                0, 0, true, new byte[]{2, (byte) 0xE9, 0})); // knob: fica com o aparelho

        assertEquals(2, got.size());
        assertEquals(ControlId.K3, got.get(0).control());
        assertEquals(InputEvent.Type.PRESS, got.get(0).type());
        assertEquals(InputEvent.Type.RELEASE, got.get(1).type());
        assertEquals(RealPadSource.DEVICE_ID, got.get(0).deviceId());
    }

    private static RawInputMonitor.RawEvent key(HidDevicePath p, int vk, boolean down) {
        return new RawInputMonitor.RawEvent(Instant.now(), p, RawInputMonitor.RawEvent.Kind.KEYBOARD,
                vk, 0, down, new byte[0]);
    }
}
