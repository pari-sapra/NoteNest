package service;

import model.Note;

import java.nio.file.Path;
import java.util.List;

/**
 * PRODUCER thread: creates one ExportTask per note and puts it into the shared queue.
 * It never touches the database: it only reads the already-loaded list of notes,
 * so no JDBC Connection is shared between threads.
 */
public class BackupProducer implements Runnable {

    private final List<Note> notes;
    private final Path folder;
    private final NoteExportQueue queue;
    private final BackupStatus status;

    public BackupProducer(List<Note> notes, Path folder, NoteExportQueue queue, BackupStatus status) {
        this.notes = notes;
        this.folder = folder;
        this.queue = queue;
        this.status = status;
    }

    @Override
    public void run() {
        try {
            for (Note note : notes) {
                queue.put(new ExportTask(note, folder));   // waits here if the queue is full
                status.recordProduced();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();            // keep the interrupt flag for callers
            status.addLog("Producer interrupted.");
        } finally {
            queue.close();                                 // ALWAYS tell the consumer: no more work
        }
    }
}
