package service;

import exception.NoteNotFoundException;
import model.Note;
import model.RelatedNote;

import java.sql.SQLException;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Keyword search and the "related notes" algorithm (Stream API + lambdas + Comparator). */
public class SearchService {

    private final NoteService noteService;

    public SearchService(NoteService noteService) {
        this.noteService = noteService;
    }

    public List<Note> searchByKeyword(String keyword) throws SQLException {
        return filterByKeyword(noteService.getAllNotes(), keyword);
    }

    /**
     * Notes that share at least one tag with the given note, ranked by number of shared tags
     * (highest first). The note itself is never included.
     */
    public List<RelatedNote> findRelatedNotes(int noteId) throws SQLException, NoteNotFoundException {
        Note current = noteService.getNoteById(noteId);
        return rankRelated(current, noteService.getAllNotes());
    }

    // ---------- pure logic (no database) - easy to unit test ----------

    /** Case-insensitive search in title, content, tags and category, best matches first. */
    public static List<Note> filterByKeyword(List<Note> notes, String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return List.of();
        }
        final String kw = keyword.trim().toLowerCase();
        return notes.stream()
                .filter(n -> relevanceScore(n, kw) > 0)
                .sorted(Comparator.comparingInt((Note n) -> relevanceScore(n, kw)).reversed()
                        .thenComparing(Note::getTitle, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    /** Title match = 4, tag = 3, category = 2, content = 1 (points add up). */
    static int relevanceScore(Note note, String lowerKeyword) {
        int score = 0;
        if (note.getTitle().toLowerCase().contains(lowerKeyword)) score += 4;
        if (note.getTags().stream().anyMatch(t -> t.toLowerCase().contains(lowerKeyword))) score += 3;
        if (note.getCategoryName() != null && note.getCategoryName().toLowerCase().contains(lowerKeyword)) score += 2;
        if (note.getContent().toLowerCase().contains(lowerKeyword)) score += 1;
        return score;
    }

    public static List<RelatedNote> rankRelated(Note current, List<Note> allNotes) {
        Set<String> currentTags = new HashSet<>();
        current.getTags().forEach(t -> currentTags.add(t.toLowerCase()));

        return allNotes.stream()
                .filter(n -> n.getId() != current.getId())                 // never recommend itself
                .map(n -> {
                    Set<String> shared = new TreeSet<>();                  // sorted for display
                    n.getTags().forEach(t -> {
                        if (currentTags.contains(t.toLowerCase())) shared.add(t.toLowerCase());
                    });
                    return new RelatedNote(n, shared);
                })
                .filter(r -> r.getSharedCount() > 0)
                .sorted(Comparator.comparingInt(RelatedNote::getSharedCount).reversed()
                        .thenComparing(r -> r.getNote().getUpdatedAt(),
                                Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }
}
