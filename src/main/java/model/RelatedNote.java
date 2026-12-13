package model;

import java.util.Set;

/** A suggested related note together with the tags it shares with the current note. */
public class RelatedNote {
    private final Note note;
    private final Set<String> sharedTags;

    public RelatedNote(Note note, Set<String> sharedTags) {
        this.note = note;
        this.sharedTags = sharedTags;
    }

    public Note getNote() { return note; }
    public Set<String> getSharedTags() { return sharedTags; }
    public int getSharedCount() { return sharedTags.size(); }
}
