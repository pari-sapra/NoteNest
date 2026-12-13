package model;

import java.time.LocalDateTime;

/** One OLD version of a note (saved just before an update overwrote it). */
public class NoteVersion extends BaseEntity implements Displayable {
    private final int noteId;
    private final String previousTitle;
    private final String previousContent;
    private final LocalDateTime editedAt;

    public NoteVersion(int versionId, int noteId, String previousTitle,
                       String previousContent, LocalDateTime editedAt) {
        super(versionId);
        this.noteId = noteId;
        this.previousTitle = previousTitle;
        this.previousContent = previousContent;
        this.editedAt = editedAt;
    }

    public int getNoteId() { return noteId; }
    public String getPreviousTitle() { return previousTitle; }
    public String getPreviousContent() { return previousContent; }
    public LocalDateTime getEditedAt() { return editedAt; }

    @Override
    public String getDisplayName() {
        return previousTitle;
    }

    @Override
    public String toDisplayString() {
        return "Title   : " + previousTitle + "\n"
             + "Edited  : " + editedAt.format(Note.DATE_FORMAT) + "\n"
             + "Content : " + previousContent;
    }

    @Override
    public String shortLabel() {
        return previousTitle + " (" + editedAt.format(Note.DATE_FORMAT) + ")";
    }
}
