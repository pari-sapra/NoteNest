package exception;

/** Checked exception: thrown when a category or tag already exists. */
public class DuplicateEntryException extends NoteNestException {
    public DuplicateEntryException(String kind, String name) {
        super(kind + " '" + name + "' already exists.");
    }
}
