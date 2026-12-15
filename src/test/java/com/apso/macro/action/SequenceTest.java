package com.apso.macro.action;

import com.apso.macro.persistence.ProfileCodec;
import com.apso.macro.device.ControlId;
import com.apso.macro.profile.Profile;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SequenceTest {

    private static List<String> keys(List<ValidationIssue> issues) {
        return issues.stream().map(ValidationIssue::messageKey).toList();
    }

    @Test
    void sequenceRunsStepsInOrderWithWaitsAndStopsAtFirstFailure() {
        ActionEngineTest.FakePlatform fake = new ActionEngineTest.FakePlatform();
        List<Long> sleeps = Collections.synchronizedList(new ArrayList<>());
        ActionRegistry reg = new ActionRegistry()
                .register(new ShortcutExecutor(fake))
                .register(new MediaExecutor(fake));
        reg.register(new SequenceExecutor(reg, sleeps::add));

        Binding seq = Binding.sequence(List.of(
                Binding.sendShortcut("Ctrl+C"),
                Binding.waitMs(500),
                Binding.simple(ActionType.MEDIA_PLAY_PAUSE),
                Binding.sendShortcut("Ctrl+V")));
        ActionResult r = reg.execute(seq, "p");
        assertTrue(r.isOk(), r.toString());
        assertEquals(List.of("keys:Ctrl+C", "media:PLAY_PAUSE", "keys:Ctrl+V"), fake.calls);
        assertTrue(sleeps.contains(500L));

        fake.calls.clear();
        fake.media = false; // mídia e atalho passam a ficar indisponíveis
        ActionResult stopped = reg.execute(Binding.sequence(List.of(
                Binding.simple(ActionType.MEDIA_PLAY_PAUSE), Binding.sendShortcut("Ctrl+V"))), "p");
        assertEquals(ActionResult.Status.UNSUPPORTED, stopped.status());
        assertTrue(fake.calls.isEmpty());
    }

    @Test
    void timeBetweenStepsWaitsBeforeEachStepAfterTheFirst() {
        ActionEngineTest.FakePlatform fake = new ActionEngineTest.FakePlatform();
        List<Long> sleeps = Collections.synchronizedList(new ArrayList<>());
        ActionRegistry reg = new ActionRegistry().register(new MediaExecutor(fake)).register(new ShortcutExecutor(fake));
        reg.register(new SequenceExecutor(reg, sleeps::add));
        Binding seq = Binding.sequence(List.of(
                Binding.sendShortcut("Ctrl+1"), Binding.simple(ActionType.VOLUME_UP), Binding.sendShortcut("Ctrl+2")))
                .withGap(2000);
        assertTrue(reg.execute(seq, "p").isOk());
        assertEquals(List.of(2000L, 2000L), sleeps);
        assertEquals(List.of("keys:Ctrl+1", "media:VOLUME_UP", "keys:Ctrl+2"), fake.calls);
        // 0 = sem tempo extra (fica só a pausa curta interna)
        assertEquals(null, seq.withGap(0).gapMs());
        // 20 passos x 10 s passa do limite total
        List<Binding> many = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            many.add(Binding.simple(ActionType.VOLUME_UP));
        }
        assertEquals(List.of("validation.steps.tooLong"),
                keys(BindingValidator.validate("K1", Binding.sequence(many).withGap(10_000), "p")));
    }

    @Test
    void validatorEnforcesLimits() {
        assertEquals(List.of("validation.wait.onlyInSequence"),
                keys(BindingValidator.validate("K1", Binding.waitMs(500), "p")));
        assertEquals(List.of("validation.steps.missing"),
                keys(BindingValidator.validate("K1", Binding.sequence(List.of()), "p")));
        assertTrue(keys(BindingValidator.validate("K1", Binding.sequence(List.of(Binding.waitMs(20_000))), "p"))
                .contains("validation.wait.range"));
        assertTrue(keys(BindingValidator.validate("K1", Binding.sequence(List.of(
                Binding.sequence(List.of(Binding.simple(ActionType.VOLUME_UP))))), "p"))
                .contains("validation.steps.typeNotAllowed"));
        assertTrue(keys(BindingValidator.validate("K1", Binding.sequence(List.of(Binding.switchProfile("outro"))), "p"))
                .contains("validation.steps.typeNotAllowed"));
        List<Binding> many = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            many.add(Binding.simple(ActionType.VOLUME_UP));
        }
        assertEquals(List.of("validation.steps.tooMany"), keys(BindingValidator.validate("K1", Binding.sequence(many), "p")));
        List<Binding> waits = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            waits.add(Binding.waitMs(9_000));
        }
        assertEquals(List.of("validation.steps.tooLong"), keys(BindingValidator.validate("K1", Binding.sequence(waits), "p")));
        // passo inválido aponta o passo certo
        List<ValidationIssue> bad = BindingValidator.validate("K1", Binding.sequence(List.of(
                Binding.simple(ActionType.VOLUME_UP), Binding.openUrl("ftp://x"))), "p");
        assertEquals("K1.step2.url", bad.get(0).field());

        assertEquals(List.of("validation.text.invalid"),
                keys(BindingValidator.validate("K1", Binding.typeText("oi\u0007"), "p")));
        assertTrue(BindingValidator.validate("K1", Binding.typeText("linha 1\nlinha 2\tfim"), "p").isEmpty());
        assertEquals(List.of("validation.text.missing"), keys(BindingValidator.validate("K1", Binding.typeText(""), "p")));
    }

    @Test
    void sequenceAndTextSurviveSaveAndLoad() throws Exception {
        Profile p = new Profile("teste", "Teste");
        p = p.withBinding(ControlId.K1, Binding.sequence(List.of(
                Binding.openUrl("https://emgngroup.com/"), Binding.waitMs(1500), Binding.typeText("gg wp\n")))
                .withGap(2000));
        p = p.withBinding(ControlId.K2, Binding.typeText("olá, mundo"));
        Profile back = ProfileCodec.decode(ProfileCodec.encode(p));
        Binding k1 = back.binding(ControlId.K1);
        assertEquals(ActionType.SEQUENCE, k1.type());
        assertEquals(3, k1.stepsOrEmpty().size());
        assertEquals(2000, k1.gapMs());
        assertEquals(1500, k1.stepsOrEmpty().get(1).waitMs());
        assertEquals("gg wp\n", k1.stepsOrEmpty().get(2).text());
        assertEquals("olá, mundo", back.binding(ControlId.K2).text());
        assertFalse(ProfileCodec.encode(back).contains("\"steps\": null"));
    }
}
