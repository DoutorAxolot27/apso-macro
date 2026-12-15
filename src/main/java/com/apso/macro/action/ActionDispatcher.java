package com.apso.macro.action;

import com.apso.macro.device.ControlId;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Fila de execução limitada, com uma única thread de trabalho. Nunca roda na thread JavaFX.
 * Se a fila encher (rajada de eventos), os novos pedidos são recusados e avisados, em vez de
 * acumular ações atrasadas.
 */
public final class ActionDispatcher implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(ActionDispatcher.class.getName());
    public static final int DEFAULT_CAPACITY = 32;

    /**
     * @param source  de onde veio: "device", "test"...
     * @param control controle de origem (null em testes manuais sem controle)
     */
    public record Execution(String source, ControlId control, Binding binding, ActionResult result, Instant time) {
    }

    private final ActionRegistry registry;
    private final ThreadPoolExecutor executor;
    private final List<Consumer<Execution>> listeners = new CopyOnWriteArrayList<>();
    /** Tarefas aceitas e ainda não terminadas (inclui listeners). */
    private final java.util.concurrent.atomic.AtomicLong pending = new java.util.concurrent.atomic.AtomicLong();

    public ActionDispatcher(ActionRegistry registry) {
        this(registry, DEFAULT_CAPACITY);
    }

    public ActionDispatcher(ActionRegistry registry, int capacity) {
        this.registry = registry;
        this.executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(capacity),
                r -> {
                    Thread t = new Thread(r, "apso-macro-actions");
                    t.setDaemon(true);
                    return t;
                },
                new ThreadPoolExecutor.AbortPolicy());
    }

    public ActionRegistry registry() {
        return registry;
    }

    public void addListener(Consumer<Execution> listener) {
        listeners.add(listener);
    }

    public void removeListener(Consumer<Execution> listener) {
        listeners.remove(listener);
    }

    /**
     * Coloca a ação na fila. Retorna false se a fila estiver cheia ou fechada.
     *
     * @param ownProfileId perfil dono da ação (para validação de troca de perfil)
     */
    public boolean submit(String source, ControlId control, Binding binding, String ownProfileId) {
        pending.incrementAndGet();
        try {
            executor.execute(() -> {
                try {
                    ActionResult result = registry.execute(binding, ownProfileId);
                    LOG.fine(() -> "Ação " + (binding == null ? "null" : binding.type()) + " de " + source
                            + (control == null ? "" : " (" + control + ")") + ": " + result.status());
                    notifyListeners(new Execution(source, control, binding, result, Instant.now()));
                } finally {
                    pending.decrementAndGet();
                }
            });
            return true;
        } catch (RejectedExecutionException e) {
            pending.decrementAndGet();
            notifyListeners(new Execution(source, control, binding,
                    ActionResult.skipped("result.queueFull"), Instant.now()));
            return false;
        }
    }

    private void notifyListeners(Execution execution) {
        for (Consumer<Execution> l : listeners) {
            try {
                l.accept(execution);
            } catch (RuntimeException e) {
                LOG.warning("Listener de ações falhou: " + e);
            }
        }
    }

    /** Espera a fila esvaziar (usado em testes e no encerramento). */
    public boolean awaitIdle(long timeout, TimeUnit unit) throws InterruptedException {
        long deadline = System.nanoTime() + unit.toNanos(timeout);
        while (pending.get() > 0) {
            if (System.nanoTime() > deadline) {
                return false;
            }
            Thread.sleep(5);
        }
        return true;
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
