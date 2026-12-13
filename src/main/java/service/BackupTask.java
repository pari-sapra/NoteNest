package service;

import model.Note;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Coordinator of one backup run. It is a Runnable, so the menu starts it on its own thread
 * ("BackupThread"); that thread then starts the Producer and the Consumer and waits for both (join).
 *
 *   BackupTask --starts--> BackupProducer --put()--> NoteExportQueue --take()--> BackupConsumer
 *
 * If BackupTask's thread is interrupted (cancel), it interrupts both workers and still joins them,
 * so no thread is ever left running.
 */
public class BackupTask implements Runnable {

    public static final int QUEUE_CAPACITY = 3;

    private final List<Note> notes;
    private final Path folder;
    private final ExportService exportService;
    private final BackupStatus status;
    private final long consumerDelayMillis;

    public BackupTask(List<Note> notes, Path folder, ExportService exportService, BackupStatus status) {
        this(notes, folder, exportService, status, 0);
    }

    /** consumerDelayMillis > 0 slows each export slightly (demo/tests) - it is NOT used for coordination. */
    public BackupTask(List<Note> notes, Path folder, ExportService exportService, BackupStatus status,
                      long consumerDelayMillis) {
        this.notes = notes;
        this.folder = folder;
        this.exportService = exportService;
        this.status = status;
        this.consumerDelayMillis = consumerDelayMillis;
    }

    @Override
    public void run() {
        status.addLog("Backup started on thread: " + Thread.currentThread().getName());
        NoteExportQueue queue = new NoteExportQueue(QUEUE_CAPACITY);
        Thread producer = new Thread(new BackupProducer(notes, folder, queue, status), "BackupProducer");
        ExportService service = consumerDelayMillis > 0 ? new SlowExport(exportService, consumerDelayMillis) : exportService;
        Thread consumer = new Thread(new BackupConsumer(queue, service, status), "BackupConsumer");
        try {
            Files.createDirectories(folder);
            producer.start();
            consumer.start();
            producer.join();
            consumer.join();
            writeSummary();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            producer.interrupt();
            consumer.interrupt();
            status.addLog("Backup cancelled.");
            joinQuietly(producer);
            joinQuietly(consumer);
        } catch (IOException e) {
            producer.interrupt();
            consumer.interrupt();
            status.addLog("Backup failed: " + e.getMessage());
            joinQuietly(producer);
            joinQuietly(consumer);
        } finally {
            status.markFinished();
        }
    }

    private static void joinQuietly(Thread t) {
        try {
            t.join(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void writeSummary() throws IOException {
        Path summary = folder.resolve("backup_summary.txt");
        try (BufferedWriter w = new BufferedWriter(new FileWriter(summary.toFile(), StandardCharsets.UTF_8))) {
            w.write("NoteNest backup summary\n");
            w.write("Notes exported : " + status.getExported() + "\n");
            w.write("Notes failed   : " + status.getFailed() + "\n");
        }
        // Byte-stream copy so the newest summary is always at exports/latest_backup_summary.txt
        Path latest = folder.getParent() == null
                ? folder.resolve("latest_backup_summary.txt")
                : folder.getParent().resolve("latest_backup_summary.txt");
        exportService.copyFile(summary, latest);
    }

    /** Wraps ExportService and sleeps briefly per note so the progress bar is visible in a demo. */
    private static class SlowExport extends ExportService {
        private final ExportService inner;
        private final long delay;

        SlowExport(ExportService inner, long delay) {
            this.inner = inner;
            this.delay = delay;
        }

        @Override
        public Path exportNoteToTextFile(model.Note note, Path directory) throws IOException {
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while exporting.", e);
            }
            return inner.exportNoteToTextFile(note, directory);
        }
    }
}
