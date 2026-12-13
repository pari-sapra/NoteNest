package exception;

/** Checked exception: thrown when a note ID does not exist in the database. */
public class NoteNotFoundException extends NoteNestException {
    private final int noteId;

    public NoteNotFoundException(int noteId) {
        super("No note found with ID " + noteId + ".");
        this.noteId = noteId;
    }

    public int getNoteId() {
        return noteId;
    }
}
