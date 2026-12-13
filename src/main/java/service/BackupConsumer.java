package service;

import java.io.IOException;
import java.nio.file.Path;

/** CONSUMER thread: takes tasks from the queue and writes each note to a .txt file (character stream). */
public class BackupConsumer implements Runnable {

    private final NoteExportQueue queue;
    private final ExportService exportService;
    private final BackupStatus status;

    public BackupConsumer(NoteExportQueue queue, ExportService exportService, BackupStatus status) {
        this.queue = queue;
        this.exportService = exportService;
        this.status = status;
    }

    @Override
    public void run() {
        try {
            ExportTask task;
            while ((task = queue.take()) != null) {        // waits here if the queue is empty
                try {
                    Path file = exportService.exportNoteToTextFile(task.getNote(), task.getFolder());
                    status.recordSuccess(file.getFileName().toString());
                } catch (IOException | RuntimeException e) {
                    status.recordFailure("note " + task.getNote().getId() + ": " + e.getMessage());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            status.addLog("Consumer interrupted.");
        }
    }
}
