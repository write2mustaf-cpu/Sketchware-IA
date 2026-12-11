package pro.sketchware.chat.agentsdk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class EventStreamTest {

    @Test
    public void flushWaitsForDelayedDelivery() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            EventStream stream = new EventStream(executor, 8);
            List<AgentEvent> seen = Collections.synchronizedList(new ArrayList<>());
            stream.subscribe(event -> {
                try {
                    Thread.sleep(25);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                seen.add(event);
            });

            stream.emit(new AgentEvent.RunStarted("s"));
            stream.emit(new AgentEvent.AssistantMessage("s", "one"));
            stream.emit(new AgentEvent.RunCompleted("s", true, ""));

            assertTrue("flush must wait for every queued event", stream.flush(2_000));
            assertEquals(3, seen.size());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void flushTimesOutWithoutDroppingQueuedEvents() {
        List<Runnable> queued = new ArrayList<>();
        EventStream stream = new EventStream(queued::add, 8);
        List<AgentEvent> seen = Collections.synchronizedList(new ArrayList<>());
        stream.subscribe(seen::add);

        stream.emit(new AgentEvent.RunStarted("s"));
        assertFalse("a stalled executor must not hang the caller", stream.flush(50));
        assertEquals(1, queued.size());

        queued.get(0).run();
        assertTrue("events stay deliverable after a timeout", stream.flush(1_000));
        assertEquals(1, seen.size());
    }

    @Test
    public void brokenSubscriberDoesNotBlockOtherSubscribers() {
        EventStream stream = new EventStream(Runnable::run, 4);
        List<AgentEvent> seen = new ArrayList<>();
        stream.subscribe(event -> {
            throw new IllegalStateException("broken listener");
        });
        stream.subscribe(seen::add);

        stream.emit(new AgentEvent.RunStarted("s"));

        assertTrue(stream.flush(1_000));
        assertEquals(1, seen.size());
    }

    @Test
    public void flushFromSubscriberDoesNotDeadlock() {
        EventStream stream = new EventStream(Runnable::run, 4);
        List<Boolean> results = new ArrayList<>();
        stream.subscribe(event -> results.add(stream.flush(1_000)));

        stream.emit(new AgentEvent.RunStarted("s"));

        assertEquals(1, results.size());
        assertFalse("a subscriber cannot wait for its own delivery", results.get(0));
        assertTrue("the run still drains after the reentrant call", stream.flush(1_000));
    }

    @Test
    public void assertionErrorInSubscriberIsContained() {
        EventStream stream = new EventStream(Runnable::run, 4);
        List<AgentEvent> seen = new ArrayList<>();
        stream.subscribe(event -> {
            throw new AssertionError("broken listener");
        });
        stream.subscribe(seen::add);

        stream.emit(new AgentEvent.RunStarted("s"));

        assertTrue(stream.flush(1_000));
        assertEquals(1, seen.size());
    }

    @Test
    public void lateSubscriberReceivesBoundedReplay() {
        EventStream stream = new EventStream(Runnable::run, 2);
        stream.emit(new AgentEvent.AssistantMessage("s", "first"));
        stream.emit(new AgentEvent.AssistantMessage("s", "second"));
        stream.emit(new AgentEvent.AssistantMessage("s", "third"));

        List<AgentEvent> replayed = new ArrayList<>();
        stream.subscribe(replayed::add);

        assertEquals(2, replayed.size());
        assertEquals("second", ((AgentEvent.AssistantMessage) replayed.get(0)).getContent());
        assertEquals("third", ((AgentEvent.AssistantMessage) replayed.get(1)).getContent());
    }
}
