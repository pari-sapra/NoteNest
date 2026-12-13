package exception;

/** Base CHECKED exception for NoteNest business errors (inheritance of exceptions). */
public class NoteNestException extends Exception {
    public NoteNestException(String message) {
        super(message);
    }
}
