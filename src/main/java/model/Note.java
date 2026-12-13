package model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** A single note. Natural ordering (Comparable): most recently updated first. */
public class Note extends BaseEntity implements Displayable, Comparable<Note> {
    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private String title;
    private String content;
    private Integer categoryId;          // wrapper class: may be null (no category)
    private String categoryName;
    private List<String> tags = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private int viewCount;

    /** Constructor used when creating a brand-new note (not yet saved). */
    public Note(String title, String content, Integer categoryId, List<String> tags) {
        super(0);
        this.title = title;
        this.content = content;
        this.categoryId = categoryId;
        if (tags != null) {
            this.tags = new ArrayList<>(tags);
        }
    }

    /**
     * A not-yet-saved note whose category is given by NAME (used by CSV import and the quick-note parser).
     * NoteService.createNote(Note) turns the name into a category ID (creating the category if needed).
     */
    public static Note draft(String title, String content, String categoryName, List<String> tags) {
        Note n = new Note(title, content, null, tags);
        n.categoryName = categoryName;
        return n;
    }

    /** Constructor used when loading a note from the database. */
    public Note(int id, String title, String content, Integer categoryId, String categoryName,
                LocalDateTime createdAt, LocalDateTime updatedAt, int viewCount) {
        super(id);
        this.title = title;
        this.content = content;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.viewCount = viewCount;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Integer getCategoryId() { return categoryId; }
    public void setCategoryId(Integer categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public List<String> getTags() { return tags; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public int getViewCount() { return viewCount; }
    public void setViewCount(int viewCount) { this.viewCount = viewCount; }

    public String getCategoryLabel() {
        return categoryName == null ? "-" : categoryName;
    }

    public String getTagsText() {
        return tags.isEmpty() ? "-" : String.join(", ", tags);
    }

    @Override
    public String getDisplayName() {
        return title;
    }

    @Override
    public int compareTo(Note other) {
        if (updatedAt == null || other.updatedAt == null) return 0;
        return other.updatedAt.compareTo(updatedAt);   // newest first
    }

    @Override
    public String toDisplayString() {
        StringBuilder sb = new StringBuilder();
        sb.append("ID        : ").append(id).append('\n');
        sb.append("Title     : ").append(title).append('\n');
        sb.append("Category  : ").append(getCategoryLabel()).append('\n');
        sb.append("Tags      : ").append(getTagsText()).append('\n');
        sb.append("Created   : ").append(createdAt == null ? "-" : createdAt.format(DATE_FORMAT)).append('\n');
        sb.append("Modified  : ").append(updatedAt == null ? "-" : updatedAt.format(DATE_FORMAT)).append('\n');
        sb.append("Views     : ").append(viewCount).append('\n');
        sb.append("Content   :\n").append(content);
        return sb.toString();
    }

    @Override
    public String shortLabel() {
        return "[" + id + "] " + title;
    }
}
