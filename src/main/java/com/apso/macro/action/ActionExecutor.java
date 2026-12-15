package com.apso.macro.action;

import java.util.Set;

/**
 * Executa um ou mais tipos de ação. Implementações rodam fora da thread JavaFX,
 * não devem lançar exceções para o chamador e nunca usam shell para montar comandos.
 */
public interface ActionExecutor {

    Set<ActionType> types();

    ActionResult execute(Binding binding);

    /** Se o tipo pode rodar nesta plataforma; usado para desabilitar opções na interface. */
    default Availability availability(ActionType type) {
        return Availability.AVAILABLE;
    }

    /** Disponibilidade com o motivo (chave de tradução) quando indisponível. */
    record Availability(boolean available, String reasonKey) {
        public static final Availability AVAILABLE = new Availability(true, null);

        public static Availability unavailable(String reasonKey) {
            return new Availability(false, reasonKey);
        }
    }
}
