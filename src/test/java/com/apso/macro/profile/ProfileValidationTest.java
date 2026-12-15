package com.apso.macro.profile;

import com.apso.macro.TestSupport;
import com.apso.macro.action.ActionType;
import com.apso.macro.action.Binding;
import com.apso.macro.action.BindingValidator;
import com.apso.macro.action.ValidationIssue;
import com.apso.macro.device.ControlId;
import com.apso.macro.persistence.ProfileCodec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileValidationTest {

    @TempDir
    Path tmp;

    private static boolean has(List<ValidationIssue> issues, String key) {
        return issues.stream().anyMatch(i -> i.messageKey().equals(key));
    }

    @Test
    void specExampleIsAcceptedAndMissingControlsBecomeNone() throws Exception {
        Profile p = ProfileCodec.decode(TestSupport.SPEC_EXAMPLE);
        assertEquals("default", p.id());
        assertEquals(ActionType.OPEN_APP, p.binding(ControlId.K1).type());
        assertEquals(ActionType.OPEN_URL, p.binding(ControlId.K2).type());
        // K4–K6 não estavam no arquivo
        assertEquals(ActionType.NONE, p.binding(ControlId.K4).type());
        assertEquals(ControlId.PHYSICAL.size(), p.rawBindings().size());
    }

    @Test
    void urlMustBeHttpOrHttps() {
        for (String bad : List.of("javascript:alert(1)", "file:///C:/Windows", "ftp://example.com", "example.com")) {
            List<ValidationIssue> issues = BindingValidator.validate("K1", Binding.openUrl(bad), "p");
            assertTrue(!issues.isEmpty(), bad);
        }
        assertTrue(BindingValidator.validate("K1", Binding.openUrl("https://emgngroup.com/"), "p").isEmpty());
        assertTrue(BindingValidator.validate("K1", Binding.openUrl("http://localhost:8080/x?a=1&b=2"), "p").isEmpty());
    }

    @Test
    void appPathMustBeAbsoluteAndExecutable() {
        assertTrue(has(BindingValidator.validate("K1", Binding.openApp("notepad.exe", List.of()), "p"),
                "validation.path.notAbsolute"));
        assertTrue(has(BindingValidator.validate("K1", Binding.openApp("", List.of()), "p"),
                "validation.path.missing"));
        Path exe = tmp.resolve("app.exe");
        assertTrue(BindingValidator.validate("K1", Binding.openApp(exe.toString(), List.of("--x")), "p").isEmpty());
    }

    @Test
    void argumentLimitsAreEnforced() {
        Path exe = tmp.resolve("app.exe");
        List<String> many = Collections.nCopies(BindingValidator.MAX_ARGS + 1, "a");
        assertTrue(has(BindingValidator.validate("K1", Binding.openApp(exe.toString(), many), "p"),
                "validation.args.tooMany"));
        assertTrue(has(BindingValidator.validate("K1", Binding.openApp(exe.toString(), List.of("a\u0000b")), "p"),
                "validation.args.invalid"));
    }

    @Test
    void switchProfileCannotTargetItself() {
        assertTrue(has(BindingValidator.validate("K1", Binding.switchProfile("jogo"), "jogo"),
                "validation.target.self"));
        assertTrue(has(BindingValidator.validate("K1", Binding.switchProfile("Não Válido"), "jogo"),
                "validation.target.invalid"));
        assertTrue(BindingValidator.validate("K1", Binding.switchProfile("edicao"), "jogo").isEmpty());
    }

    @Test
    void malformedAndUnsupportedFilesAreRejected() {
        assertThrows(ProfileFormatException.class, () -> ProfileCodec.decode("{ not json"));
        assertThrows(ProfileFormatException.class, () -> ProfileCodec.decode("[]"));
        assertThrows(ProfileFormatException.class, () -> ProfileCodec.decode(""));

        ProfileFormatException noSchema = assertThrows(ProfileFormatException.class,
                () -> ProfileCodec.decode("{\"id\":\"a\",\"name\":\"A\",\"bindings\":{}}"));
        assertEquals("validation.schema.missing", noSchema.messageKey());

        ProfileFormatException newer = assertThrows(ProfileFormatException.class,
                () -> ProfileCodec.decode("{\"schemaVersion\":99,\"id\":\"a\",\"name\":\"A\",\"bindings\":{}}"));
        assertEquals("validation.schema.newer", newer.messageKey());

        ProfileFormatException unknownType = assertThrows(ProfileFormatException.class,
                () -> ProfileCodec.decode("{\"schemaVersion\":1,\"id\":\"a\",\"name\":\"A\","
                        + "\"bindings\":{\"K1\":{\"type\":\"RUN_SHELL\",\"path\":\"cmd\"}}}"));
        assertTrue(has(unknownType.issues(), "validation.type.unknown"));

        ProfileFormatException unknownControl = assertThrows(ProfileFormatException.class,
                () -> ProfileCodec.decode("{\"schemaVersion\":1,\"id\":\"a\",\"name\":\"A\","
                        + "\"bindings\":{\"K99\":{\"type\":\"NONE\"}}}"));
        assertTrue(has(unknownControl.issues(), "validation.control.unknown"));

        assertThrows(ProfileFormatException.class,
                () -> ProfileCodec.decode("{\"schemaVersion\":1,\"id\":\"a\",\"name\":\"A\","
                        + "\"bindings\":{\"K1\":{\"type\":\"OPEN_APP\",\"path\":\"C:/a.exe\",\"args\":\"texto\"}}}"));

        assertThrows(ProfileFormatException.class,
                () -> ProfileCodec.decode("{\"schemaVersion\":1,\"id\":\"../fora\",\"name\":\"A\",\"bindings\":{}}"));
    }

    @Test
    void encodeDecodeRoundTrip() throws Exception {
        Profile p = new Profile("teste", "Teste ApsoDev")
                .withBinding(ControlId.K1, Binding.openUrl("https://emgngroup.com/?a=1&b=2").withLabel("Site"))
                .withBinding(ControlId.K2, Binding.simple(ActionType.MEDIA_NEXT));
        String json = ProfileCodec.encode(p);
        assertTrue(json.contains("&b=2"), "URL não deve ser escapada");
        assertTrue(!json.contains("\"path\""), "campos nulos não são gravados");
        assertEquals(p.copy().normalize(), ProfileCodec.decode(json));
    }
}
