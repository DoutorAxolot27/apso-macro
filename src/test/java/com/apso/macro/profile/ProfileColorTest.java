package com.apso.macro.profile;

import com.apso.macro.persistence.Json;
import com.apso.macro.ui.desktop.TrayIcons;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileColorTest {

    @Test
    void colorIsSavedValidatedAndHasADefault() {
        Profile p = new Profile("jogo", "Jogo");
        assertNull(p.color());
        String def = p.displayColor();
        assertTrue(Profile.PALETTE.contains(def));
        assertEquals(def, new Profile("jogo", "Outro nome").displayColor()); // sempre a mesma para o id

        Profile pink = p.withColor("#ff6fb5");
        assertEquals("#FF6FB5", pink.color());
        assertEquals("#FF6FB5", pink.displayColor());
        assertTrue(ProfileValidator.validate(pink).isEmpty());
        assertEquals("validation.profile.color",
                ProfileValidator.validate(p.withColor("rosa")).get(0).messageKey());

        String json = Json.GSON.toJson(pink);
        Profile back = Json.GSON.fromJson(json, Profile.class);
        assertEquals(pink, back);
    }

    @Test
    void oldProfilesWithoutColorStillLoad() {
        Profile old = Json.GSON.fromJson("{\"schemaVersion\":1,\"id\":\"a\",\"name\":\"A\",\"bindings\":{}}", Profile.class);
        assertNull(old.color());
        assertTrue(Profile.COLOR.matcher(old.displayColor()).matches());
    }

    @Test
    void trayIconUsesTheProfileColor() {
        BufferedImage img = TrayIcons.icon(32, "#3498DB", "Jogo", false);
        Color edge = new Color(img.getRGB(16, 4), true);
        assertEquals(0x34, edge.getRed(), 8);
        assertEquals(0x98, edge.getGreen(), 8);
        assertEquals(0xDB, edge.getBlue(), 8);
        assertEquals(Color.WHITE, TrayIcons.contrast(new Color(0x34, 0x98, 0xDB)));
        assertEquals(0x16, TrayIcons.contrast(new Color(0xF1, 0xC4, 0x0F)).getRed());
    }
}
