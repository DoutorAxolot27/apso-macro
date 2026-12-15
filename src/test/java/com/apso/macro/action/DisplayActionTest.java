package com.apso.macro.action;

import com.apso.macro.platform.DisplayModes;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisplayActionTest {

    @Test
    void validatesTheSizeFormat() {
        assertTrue(BindingValidator.validate("K1", Binding.displayResolution("1920x1080"), "p").isEmpty());
        assertEquals("validation.display.invalid",
                BindingValidator.validate("K1", Binding.displayResolution("1980p"), "p").get(0).messageKey());
        assertEquals("validation.display.invalid",
                BindingValidator.validate("K1", Binding.displayResolution("10x10"), "p").get(0).messageKey());
        assertEquals("validation.display.missing",
                BindingValidator.validate("K1", Binding.displayResolution(null), "p").get(0).messageKey());
    }

    @Test
    void togglesThroughThePlatform() {
        List<String> toggles = new ArrayList<>();
        ActionEngineTest.FakePlatform fake = new ActionEngineTest.FakePlatform() {
            @Override
            public boolean supportsDisplay() {
                return true;
            }

            @Override
            public DisplayModes.Result toggleDisplay(int w, int h) {
                toggles.add(w + "x" + h);
                return toggles.size() == 1 ? DisplayModes.Result.CHANGED : DisplayModes.Result.RESTORED;
            }
        };
        ActionRegistry reg = new ActionRegistry().register(new DisplayExecutor(fake));
        ActionResult first = reg.execute(Binding.displayResolution("1920x1080"), "p");
        ActionResult second = reg.execute(Binding.displayResolution("1920x1080"), "p");
        assertEquals("result.display.changed", first.messageKey());
        assertEquals("result.display.restored", second.messageKey());
        assertEquals(List.of("1920x1080", "1920x1080"), toggles);
        // fora do Windows (plataforma sem suporte) fica indisponível
        assertEquals(ActionResult.Status.UNSUPPORTED,
                new ActionRegistry().register(new DisplayExecutor(new ActionEngineTest.FakePlatform()))
                        .execute(Binding.displayResolution("1920x1080"), "p").status());
    }
}
