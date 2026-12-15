package com.apso.macro;

import com.apso.macro.action.ActionExecutor;
import com.apso.macro.action.ActionResult;
import com.apso.macro.action.ActionType;
import com.apso.macro.action.Binding;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** Utilitários compartilhados pelos testes. */
public final class TestSupport {

    private TestSupport() {
    }

    /** Exemplo da especificação (E2). */
    public static final String SPEC_EXAMPLE = """
            {
              "schemaVersion": 1,
              "id": "default",
              "name": "Principal",
              "bindings": {
                "K1": {"type": "OPEN_APP", "path": "C:/Windows/System32/notepad.exe", "args": []},
                "K2": {"type": "OPEN_URL", "url": "https://www.youtube.com/"},
                "K3": {"type": "NONE"},
                "KNOB_CW": {"type": "VOLUME_UP"},
                "KNOB_CCW": {"type": "VOLUME_DOWN"},
                "KNOB_PRESS": {"type": "MUTE_TOGGLE"}
              }
            }
            """;

    /** Executor falso que só registra o que recebeu. */
    public static final class RecordingExecutor implements ActionExecutor {
        public final List<Binding> executed = new CopyOnWriteArrayList<>();
        private final Set<ActionType> types;

        public RecordingExecutor(ActionType... types) {
            this.types = types.length == 0 ? EnumSet.allOf(ActionType.class) : EnumSet.of(types[0], types);
        }

        @Override
        public Set<ActionType> types() {
            return types;
        }

        @Override
        public ActionResult execute(Binding binding) {
            executed.add(binding);
            return ActionResult.ok("result.test");
        }
    }
}
