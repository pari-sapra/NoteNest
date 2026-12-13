package exception;

/** UNCHECKED exception: thrown for invalid user data (empty title, bad tag, ...). */
public class InvalidNoteException extends RuntimeException {
    public InvalidNoteException(String message) {
        super(message);
    }
}
