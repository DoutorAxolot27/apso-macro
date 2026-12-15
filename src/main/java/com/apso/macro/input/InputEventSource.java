package com.apso.macro.input;

import java.util.function.Consumer;

/**
 * Origem de eventos de entrada. A aquisição fica separada da resolução de perfil e da execução:
 * a fonte só entrega {@link InputEvent}s, quem decide o que fazer é o {@link InputRouter}.
 */
public interface InputEventSource extends AutoCloseable {

    void addInputListener(Consumer<InputEvent> listener);

    void removeInputListener(Consumer<InputEvent> listener);

    void start();

    @Override
    void close();
}
