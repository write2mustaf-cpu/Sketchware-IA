package pro.sketchware.chat.agentsdk;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Thread-safe event bus for {@link AgentEvent}s emitted by the {@link Runner}.
 *
 * <p>This is the runtime's observation port: hosts (UI, telemetry, tests)
 * subscribe instead of polling text state. On Android, callers that touch
 * views should pass a main-thread {@link Executor}; the default executor
 * delivers on a single background thread, preserving emission order.</p>
 *
 * <p>Subscriber failures are contained — one broken listener never affects
 * the run loop or other subscribers. A bounded replay buffer keeps late
 * subscribers useful (e.g. recreating the screen after rotation).</p>
 */
public final class EventStream {

    private static final int DEFAULT_REPLAY_CAPACITY = 128;
    private static final long DEFAULT_FLUSH_TIMEOUT_MS = 5_000L;

    private final List<Consumer<AgentEvent>> subscribers = new CopyOnWriteArrayList<>();
    private final Object idleLock = new Object();
    private int pending;
    private final Executor executor;
    private final AgentEvent[] replay;
    private final ThreadLocal<Integer> deliveryDepth = new ThreadLocal<>();
    private int replayHead;
    private int replaySize;

    public EventStream() {
        this(Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "axion-agent-events");
            t.setDaemon(true);
            return t;
        }), DEFAULT_REPLAY_CAPACITY);
    }

    public EventStream(Executor executor, int replayCapacity) {
        this.executor = executor == null ? Runnable::run : executor;
        this.replay = replayCapacity <= 0 ? null : new AgentEvent[replayCapacity];
    }

    /** Subscribes to future events (plus replayed recent ones, if buffered). */
    public AutoCloseable subscribe(Consumer<AgentEvent> subscriber) {
        if (subscriber == null) {
            return () -> { };
        }
        subscribers.add(subscriber);
        replayTo(subscriber);
        return () -> subscribers.remove(subscriber);
    }

    /** Emits an event to all subscribers asynchronously, preserving order. */
    public void emit(AgentEvent event) {
        if (event == null) {
            return;
        }
        bufferForReplay(event);
        if (subscribers.isEmpty()) {
            return;
        }
        synchronized (idleLock) {
            pending++;
        }
        try {
            executor.execute(() -> {
                Integer depth = deliveryDepth.get();
                deliveryDepth.set(depth == null ? 1 : depth + 1);
                try {
                    for (Consumer<AgentEvent> subscriber : subscribers) {
                        try {
                            subscriber.accept(event);
                        } catch (Exception | AssertionError ignored) {
                            // A broken subscriber must never break the run loop.
                        }
                    }
                } finally {
                    Integer currentDepth = deliveryDepth.get();
                    if (currentDepth == null || currentDepth <= 1) {
                        deliveryDepth.remove();
                    } else {
                        deliveryDepth.set(currentDepth - 1);
                    }
                    synchronized (idleLock) {
                        pending--;
                        idleLock.notifyAll();
                    }
                }
            });
        } catch (RuntimeException e) {
            synchronized (idleLock) {
                pending--;
                idleLock.notifyAll();
            }
            throw e;
        }
    }

    /**
     * Waits up to {@value #DEFAULT_FLUSH_TIMEOUT_MS} ms until every event
     * emitted so far has been delivered. Runs call this before returning so a
     * host never observes a completed run while its final tool/status events
     * are still queued behind it.
     *
     * @return {@code true} if the queue drained, {@code false} on timeout
     */
    public boolean flush() {
        return flush(DEFAULT_FLUSH_TIMEOUT_MS);
    }

    /**
     * Bounded variant of {@link #flush()}. A stuck subscriber must not hang a
     * completed run forever; on timeout the remaining events stay queued and
     * may still be delivered later.
     *
     * @param timeoutMillis maximum wait, or {@code <= 0} to wait indefinitely
     * @return {@code true} if the queue drained before the deadline
     */
    public boolean flush(long timeoutMillis) {
        Integer depth = deliveryDepth.get();
        if (depth != null && depth > 0) {
            // A subscriber cannot wait for its own event to finish delivering.
            return false;
        }
        boolean interrupted = false;
        long deadline = timeoutMillis > 0
                ? System.nanoTime() + timeoutMillis * 1_000_000L
                : Long.MAX_VALUE;
        synchronized (idleLock) {
            while (pending > 0) {
                try {
                    if (timeoutMillis <= 0) {
                        idleLock.wait();
                        continue;
                    }
                    long remainingNanos = deadline - System.nanoTime();
                    if (remainingNanos <= 0) {
                        break;
                    }
                    idleLock.wait(Math.max(1L, remainingNanos / 1_000_000L));
                } catch (InterruptedException e) {
                    interrupted = true;
                    break;
                }
            }
            boolean drained = pending == 0;
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
            return drained;
        }
    }

    private void replayTo(Consumer<AgentEvent> subscriber) {
        AgentEvent[] snapshot;
        synchronized (this) {
            if (replay == null || replaySize == 0) {
                return;
            }
            snapshot = new AgentEvent[replaySize];
            for (int i = 0; i < replaySize; i++) {
                snapshot[i] = replay[(replayHead + i) % replay.length];
            }
        }
        for (AgentEvent event : snapshot) {
            try {
                subscriber.accept(event);
            } catch (Exception | AssertionError ignored) {
                // Same containment rule as live delivery.
            }
        }
    }

    private void bufferForReplay(AgentEvent event) {
        if (replay == null) {
            return;
        }
        synchronized (this) {
            int tail = (replayHead + replaySize) % replay.length;
            if (replaySize < replay.length) {
                replay[tail] = event;
                replaySize++;
            } else {
                replay[replayHead] = event;
                replayHead = (replayHead + 1) % replay.length;
            }
        }
    }
}
