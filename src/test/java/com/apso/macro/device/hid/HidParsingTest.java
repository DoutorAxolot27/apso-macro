package com.apso.macro.device.hid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HidParsingTest {

    @Test
    void parsesInterfaceAndCollectionFromRawInputPath() {
        HidDevicePath p = HidDevicePath.parse(
                "\\\\?\\HID#VID_1A2C&PID_2D43&MI_01&Col04#8&14b5ebbd&0&0003#{884b96c3-56ef-11d1-bc8c-00a0c91405dd}")
                .orElseThrow();
        assertEquals(0x1A2C, p.vendorId());
        assertEquals(0x2D43, p.productId());
        assertEquals(1, p.iface());
        assertEquals(4, p.collection());
        assertEquals("MI_01/Col04", p.interfaceLabel());
        assertEquals("VID_1A2C&PID_2D43", p.usbId());
        // 1A2C/2D43 é o teclado principal do usuário: nunca pode ser aceito como MacroPad.
        assertFalse(KnownDevices.isMini6(p));
    }

    @Test
    void acceptsOnlyTheMacroPad() {
        HidDevicePath pad = HidDevicePath.parse("\\\\?\\HID#VID_1189&PID_8890&MI_02&Col01#8&ff486bd&0&0000#{x}")
                .orElseThrow();
        assertTrue(KnownDevices.isMini6(pad));
        assertEquals("MI_02/Col01", pad.interfaceLabel());
        assertTrue(KnownDevices.isMini6(HidDevicePath.parse("HID#VID_1189&PID_8890&MI_00#x").orElseThrow()));
    }

    @Test
    void interfaceWithoutCollectionAndOtherDevices() {
        HidDevicePath boot = HidDevicePath.parse("\\\\?\\HID#VID_1A2C&PID_2D43&MI_00#8&2c797802&0&0000#{x}")
                .orElseThrow();
        assertEquals("MI_00", boot.interfaceLabel());
        assertNull(boot.collection());
        assertTrue(boot.sortKey() < HidDevicePath.parse("HID#VID_1A2C&PID_2D43&MI_01&Col01").orElseThrow().sortKey());

        HidDevicePath other = HidDevicePath.parse("\\\\?\\HID#VID_046D&PID_C31C&MI_00#x").orElseThrow();
        assertFalse(KnownDevices.isMini6(other));
        assertTrue(HidDevicePath.parse("\\\\?\\ACPI#PNP0303#4&1").isEmpty());
    }

    @Test
    void namesForKeysUsagesAndReports() {
        assertEquals("F13 (VK 0x7C)", HidNames.virtualKey(0x7C));
        assertEquals("VolumeUp (VK 0xAF)", HidNames.virtualKey(0xAF));
        assertEquals("? (VK 0xFF)", HidNames.virtualKey(0xFF));
        assertEquals("consumer control", HidNames.usage(0x0C, 0x01));
        assertEquals("vendor", HidNames.usage(0xFF00, 0x01));
        assertEquals("02 E9 00", HidNames.hex(new byte[]{2, (byte) 0xE9, 0}));
        assertEquals("Volume+", HidNames.guessConsumer(new byte[]{2, (byte) 0xE9, 0}));
        assertEquals("(solta)", HidNames.guessConsumer(new byte[]{2, 0, 0}));
        assertNull(HidNames.guessConsumer(new byte[]{2}));
        assertEquals("Wheel", HidNames.mouseButtons(0x0400));
        assertEquals("LeftDown", HidNames.mouseButtons(0x0001));
        assertEquals("(move)", HidNames.mouseButtons(0));
    }
}
