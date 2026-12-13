package service;

import model.Note;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Tests the monitor: wait()/notifyAll(), guarded blocks, close(), interruption. */
@Timeout(10)
class NoteExportQueueTest {

    static ExportTask task(int id) {
        Note n = new Note(id, "Title " + id, "Content " + id, null, null,
                LocalDateTime.now(), LocalDateTime.now(), 0);
        return new ExportTask(n, Path.of("unused"));
    }

    /** Waits (without sleeping blindly) until a thread reaches WAITING, i.e. is inside wait(). */
    static void awaitWaiting(Thread t) throws InterruptedException {
        while (t.getState() != Thread.State.WAITING) {
            if (!t.isAlive()) fail("Thread ended instead of waiting");
            Thread.sleep(5);
        }
    }

    @Test
    void itemsComeOutInFifoOrder() throws Exception {
        NoteExportQueue q = new NoteExportQueue(5);
        q.put(task(1)); q.put(task(2)); q.put(task(3));
        assertEquals(3, q.size());
        assertEquals(1, q.take().getNote().getId());
        assertEquals(2, q.take().getNote().getId());
        assertEquals(3, q.take().getNote().getId());
    }

    @Test
    void consumerWaitsOnEmptyQueueUntilProducerPuts() throws Exception {
        NoteExportQueue q = new NoteExportQueue(2);
        AtomicReference<ExportTask> got = new AtomicReference<>();
        Thread consumer = new Thread(() -> {
            try { got.set(q.take()); } catch (InterruptedException ignored) { }
        });
        consumer.start();
        awaitWaiting(consumer);                       // proves the consumer is blocked in wait()
        assertNull(got.get());
        q.put(task(7));                               // notifyAll() wakes the consumer
        consumer.join();
        assertEquals(7, got.get().getNote().getId());
    }

    @Test
    void producerWaitsOnFullQueueUntilConsumerTakes() throws Exception {
        NoteExportQueue q = new NoteExportQueue(1);
        q.put(task(1));
        Thread producer = new Thread(() -> {
            try { q.put(task(2)); } catch (InterruptedException ignored) { }
        });
        producer.start();
        awaitWaiting(producer);                       // queue full -> producer blocked in wait()
        assertEquals(1, q.size());
        assertEquals(1, q.take().getNote().getId()); // frees space and notifies
        producer.join();
        assertEquals(2, q.take().getNote().getId());
    }

    @Test
    void closeWakesWaitingConsumerAndTakeReturnsNull() throws Exception {
        NoteExportQueue q = new NoteExportQueue(2);
        AtomicReference<Object> result = new AtomicReference<>("not set");
        Thread consumer = new Thread(() -> {
            try { result.set(q.take()); } catch (InterruptedException ignored) { }
        });
        consumer.start();
        awaitWaiting(consumer);
        q.close();
        consumer.join();
        assertNull(result.get());
        assertTrue(q.isClosed());
    }

    @Test
    void closedQueueStillDeliversRemainingItemsBeforeNull() throws Exception {
        NoteExportQueue q = new NoteExportQueue(3);
        q.put(task(1));
        q.close();
        assertEquals(1, q.take().getNote().getId());
        assertNull(q.take());
    }

    @Test
    void putAfterCloseIsRejected() {
        NoteExportQueue q = new NoteExportQueue(2);
        q.close();
        assertThrows(IllegalStateException.class, () -> q.put(task(1)));
    }

    @Test
    void invalidCapacityIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> new NoteExportQueue(0));
    }

    @Test
    void interruptedWaitingConsumerStopsAndKeepsInterruptFlag() throws Exception {
        NoteExportQueue q = new NoteExportQueue(2);
        AtomicReference<Boolean> flagRestored = new AtomicReference<>(false);
        Thread consumer = new Thread(new BackupConsumer(q, new ExportService(), new BackupStatus(1)) {
            @Override public void run() {
                super.run();
                flagRestored.set(Thread.currentThread().isInterrupted());
            }
        });
        consumer.start();
        awaitWaiting(consumer);
        consumer.interrupt();
        consumer.join(2000);
        assertFalse(consumer.isAlive(), "interrupted consumer must terminate");
        assertTrue(flagRestored.get(), "interrupt flag must be restored");
    }

    @Test
    void manyProducersAndConsumersLoseNothing() throws Exception {
        NoteExportQueue q = new NoteExportQueue(2);
        int producers = 3, perProducer = 50, consumers = 3;
        AtomicInteger taken = new AtomicInteger();
        List<Integer> ids = Collections.synchronizedList(new ArrayList<>());
        List<Thread> all = new ArrayList<>();
        List<Thread> producerThreads = new ArrayList<>();
        for (int p = 0; p < producers; p++) {
            final int base = p * 1000;
            Thread t = new Thread(() -> {
                try { for (int i = 0; i < perProducer; i++) q.put(task(base + i)); }
                catch (InterruptedException ignored) { }
            });
            producerThreads.add(t); all.add(t);
        }
        for (int c = 0; c < consumers; c++) {
            all.add(new Thread(() -> {
                try {
                    ExportTask t;
                    while ((t = q.take()) != null) { taken.incrementAndGet(); ids.add(t.getNote().getId()); }
                } catch (InterruptedException ignored) { }
            }));
        }
        all.forEach(Thread::start);
        for (Thread t : producerThreads) t.join();
        q.close();                                     // only after ALL producers are done
        for (Thread t : all) t.join();
        assertEquals(producers * perProducer, taken.get());
        assertEquals(producers * perProducer, ids.stream().distinct().count(), "no duplicates");
    }
}
