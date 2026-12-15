package com.apso.macro.device.hid;

import com.apso.macro.device.ControlId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuidedTestTest {

    @Test
    void recordsOneControlAtATimeAndIgnoresRepeats() {
        GuidedTest t = new GuidedTest();
        assertFalse(t.record("antes de começar"));
        t.start();
        assertEquals(ControlId.K1, t.current());
        assertTrue(t.record("MI_02/Col02 Volume+"));
        assertFalse(t.record("MI_02/Col02 Volume+"));
        t.next();
        assertEquals(ControlId.K2, t.current());
        assertEquals(2, t.position());
        t.record("MI_00 Ctrl");
        t.record("MI_00 C");
        t.next();
        t.next(); // K3 não mandou nada
        assertEquals(List.of("MI_02/Col02 Volume+"), t.signals(ControlId.K1));
        assertEquals(List.of("MI_00 Ctrl", "MI_00 C"), t.signals(ControlId.K2));
        assertTrue(t.tested(ControlId.K3));
        assertTrue(t.signals(ControlId.K3).isEmpty());
        assertFalse(t.tested(ControlId.K4));
    }

    @Test
    void backRedoesTheLastControlAndFinishes() {
        GuidedTest t = new GuidedTest();
        t.start();
        t.record("errado");
        t.next();
        t.back();
        assertEquals(ControlId.K1, t.current());
        assertFalse(t.tested(ControlId.K1));
        for (int i = 0; i < GuidedTest.STEPS.size(); i++) {
            t.next();
        }
        assertTrue(t.isDone());
        assertNull(t.current());
        t.back();
        assertEquals(ControlId.KNOB_PRESS, t.current());
        assertFalse(t.record(null));
    }

    @Test
    void markdownTable() {
        GuidedTest t = new GuidedTest();
        t.start();
        t.record("MI_00 C");
        t.next();
        t.next();
        String md = t.markdown(Map.of(ControlId.K1, "K1", ControlId.K2, "K2"), "nada");
        assertEquals("| Controle | Envia |\n| --- | --- |\n| K1 | MI_00 C |\n| K2 | nada |\n", md);
    }
}
