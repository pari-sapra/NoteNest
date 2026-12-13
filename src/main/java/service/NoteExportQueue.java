package service;

import java.util.LinkedList;
import java.util.Queue;

/**
 * The SHARED MONITOR of the producer-consumer pipeline (Lectures 15-16).
 *
 * Rules that make it correct:
 *  1. Every method that touches 'queue' or 'closed' is synchronized -> only one thread at a time.
 *  2. A thread that cannot continue calls wait() INSIDE a while loop (guarded block).
 *     wait() releases the lock and sleeps, so there is no busy waiting.
 *     A while (not if) is used because a thread must re-check the condition after waking up.
 *  3. Whenever the state changes (item added, item removed, queue closed) we call notifyAll()
 *     so the sleeping thread(s) re-check their condition.
 */
public class NoteExportQueue {

    private final Queue<ExportTask> queue = new LinkedList<>();
    private final int capacity;
    private boolean closed = false;

    public NoteExportQueue(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Capacity must be at least 1.");
        }
        this.capacity = capacity;
    }

    /** Producer side: waits while the queue is FULL, then adds the task. */
    public synchronized void put(ExportTask task) throws InterruptedException {
        while (queue.size() == capacity && !closed) {       // guarded block: queue full -> wait
            wait();
        }
        if (closed) {
            throw new IllegalStateException("Queue is closed; no more tasks can be added.");
        }
        queue.add(task);
        notifyAll();                                         // wake a consumer waiting for work
    }

    /**
     * Consumer side: waits while the queue is EMPTY (and still open).
     * @return the next task, or null when the queue is closed AND empty (= no more work ever).
     */
    public synchronized ExportTask take() throws InterruptedException {
        while (queue.isEmpty() && !closed) {                 // guarded block: nothing to do -> wait
            wait();
        }
        if (queue.isEmpty()) {
            return null;                                     // closed and drained: consumer can stop
        }
        ExportTask task = queue.remove();
        notifyAll();                                         // wake a producer waiting for free space
        return task;
    }

    /** Producer calls this when it has nothing more to add. Wakes up everyone who is waiting. */
    public synchronized void close() {
        closed = true;
        notifyAll();
    }

    public synchronized int size() { return queue.size(); }
    public synchronized boolean isClosed() { return closed; }
    public int getCapacity() { return capacity; }
}
