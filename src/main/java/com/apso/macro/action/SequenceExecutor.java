package com.apso.macro.action;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Roda os passos de uma sequência em ordem, na mesma thread da fila de ações. Para no primeiro
 * passo que falhar. Os limites (passos, esperas) já foram conferidos pelo {@link BindingValidator}.
 */
public final class SequenceExecutor implements ActionExecutor {

    private static final Logger LOG = Logger.getLogger(SequenceExecutor.class.getName());
    /** Pausa curta entre passos, para o programa aberto no passo anterior reagir. */
    static final long GAP_MS = 40;

    private final ActionRegistry registry;
    private final Sleeper sleeper;

    /** Espera trocável nos testes. */
    public interface Sleeper {
        void sleep(long ms) throws InterruptedException;
    }

    public SequenceExecutor(ActionRegistry registry) {
        this(registry, Thread::sleep);
    }

    public SequenceExecutor(ActionRegistry registry, Sleeper sleeper) {
        this.registry = registry;
        this.sleeper = sleeper;
    }

    @Override
    public Set<ActionType> types() {
        // WAIT fica aqui só para aparecer como disponível no editor de passos.
        return EnumSet.of(ActionType.SEQUENCE, ActionType.WAIT);
    }

    @Override
    public ActionResult execute(Binding binding) {
        if (binding.type() != ActionType.SEQUENCE) {
            return ActionResult.failed("validation.wait.onlyInSequence");
        }
        List<Binding> steps = binding.stepsOrEmpty();
        try {
            for (int i = 0; i < steps.size(); i++) {
                Binding step = steps.get(i);
                if (step.type() == ActionType.WAIT) {
                    sleeper.sleep(step.waitMs());
                    continue;
                }
                if (i > 0) {
                    sleeper.sleep(Math.max(GAP_MS, binding.gapOrZero()));
                }
                ActionResult r = registry.execute(step, null);
                if (!r.isOk()) {
                    int n = i + 1;
                    LOG.info(() -> "Sequência parou no passo " + n + " (" + step.type() + "): " + r.status());
                    return new ActionResult(r.status() == ActionResult.Status.OK ? ActionResult.Status.FAILED : r.status(),
                            r.messageKey(), r.args());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ActionResult.failed("result.sequence.stopped");
        }
        return ActionResult.ok("result.sequence.done", String.valueOf(steps.size()));
    }
}
