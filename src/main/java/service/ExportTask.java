package service;

import model.Note;

import java.nio.file.Path;

/** One unit of work travelling through the queue: "write this note into this folder". Immutable. */
public final class ExportTask {
    private final Note note;
    private final Path folder;

    public ExportTask(Note note, Path folder) {
        this.note = note;
        this.folder = folder;
    }

    public Note getNote() { return note; }
    public Path getFolder() { return folder; }
}
