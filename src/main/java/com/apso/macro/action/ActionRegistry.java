package com.apso.macro.action;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Liga cada {@link ActionType} ao executor responsável e protege o chamador de exceções. */
public final class ActionRegistry {

    private static final Logger LOG = Logger.getLogger(ActionRegistry.class.getName());

    private final Map<ActionType, ActionExecutor> executors = new EnumMap<>(ActionType.class);

    public ActionRegistry register(ActionExecutor executor) {
        for (ActionType t : executor.types()) {
            executors.put(t, executor);
        }
        return this;
    }

    public ActionExecutor.Availability availability(ActionType type) {
        if (type == ActionType.NONE) {
            return ActionExecutor.Availability.AVAILABLE;
        }
        ActionExecutor ex = executors.get(type);
        return ex == null
                ? ActionExecutor.Availability.unavailable("availability.notImplemented")
                : ex.availability(type);
    }

    /** Valida e executa. Nunca lança exceção. Deve ser chamado fora da thread JavaFX. */
    public ActionResult execute(Binding binding, String ownProfileId) {
        if (binding == null || binding.isNone()) {
            return ActionResult.skipped("result.none");
        }
        List<ValidationIssue> issues = BindingValidator.validate("action", binding, ownProfileId);
        if (!issues.isEmpty()) {
            ValidationIssue first = issues.get(0);
            return new ActionResult(ActionResult.Status.FAILED, first.messageKey(), first.args());
        }
        ActionExecutor ex = executors.get(binding.type());
        if (ex == null) {
            return ActionResult.unsupported("availability.notImplemented");
        }
        ActionExecutor.Availability av = ex.availability(binding.type());
        if (!av.available()) {
            return ActionResult.unsupported(av.reasonKey());
        }
        try {
            return ex.execute(binding);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Falha inesperada ao executar " + binding.type(), e);
            return ActionResult.failed("result.unexpected", binding.type().name());
        }
    }
}
