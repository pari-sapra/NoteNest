package service;

import java.util.ArrayList;
import java.util.List;

/**
 * Progress shared by producer, consumer and the main (menu) thread. It is a second monitor:
 * the consumer calls the record...() methods, and the main thread sleeps in awaitProgress()
 * (wait/notifyAll) instead of polling with sleep().
 */
public class BackupStatus {
    private final int total;
    private int produced = 0;
    private int exported = 0;
    private int failed = 0;
    private boolean finished = false;
    private final List<String> log = new ArrayList<>();

    public BackupStatus(int total) {
        this.total = total;
    }

    public synchronized void recordProduced() { produced++; notifyAll(); }
    public synchronized void recordSuccess(String fileName) {
        exported++;
        log.add("saved  " + fileName);
        notifyAll();
    }
    public synchronized void recordFailure(String message) {
        failed++;
        log.add("FAILED " + message);
        notifyAll();
    }
    public synchronized void addLog(String message) { log.add(message); }
    public synchronized void markFinished() { finished = true; notifyAll(); }

    public synchronized int getTotal() { return total; }
    public synchronized int getProduced() { return produced; }
    public synchronized int getExported() { return exported; }
    public synchronized int getFailed() { return failed; }
    public synchronized int getProcessed() { return exported + failed; }
    public synchronized boolean isFinished() { return finished; }
    public synchronized String getLog() { return String.join("\n", log) + (log.isEmpty() ? "" : "\n"); }

    /**
     * Main thread: sleep until MORE notes than 'lastSeen' are processed or the backup finished.
     * Guarded block with wait() -> no busy waiting.
     * @return the new processed count
     */
    public synchronized int awaitProgress(int lastSeen) throws InterruptedException {
        while (getProcessed() <= lastSeen && !finished) {
            wait();
        }
        return getProcessed();
    }
}
