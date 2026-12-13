package service;

import database.DatabaseConnection;
import model.Note;
import util.GenericUtils;
import util.Pair;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Queue;
import java.util.Set;
import java.util.TreeMap;
import java.util.Comparator;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Dashboard numbers, frequent topics, recent and most-viewed notes. */
public class AnalyticsService {

    private static final Set<String> COUNTABLE_TABLES =
            Set.of("notes", "categories", "tags", "note_versions");

    private final NoteService noteService;

    public AnalyticsService(NoteService noteService) {
        this.noteService = noteService;
    }

    /** Tag -> number of notes, most frequent first (max 'limit' entries). */
    public Map<String, Long> getFrequentTopics(int limit) throws SQLException {
        Map<String, Long> counts = noteService.getAllNotes().stream()
                .flatMap(n -> n.getTags().stream())
                .collect(Collectors.groupingBy(Function.identity(), HashMap::new, Collectors.counting()));
        return GenericUtils.sortByValueDesc(counts, limit);
    }

    /** Most recently updated notes. */
    public List<Note> getRecentNotes(int limit) throws SQLException {
        return noteService.getAllNotes().stream()
                .sorted()                                // Note.compareTo = newest first
                .limit(limit)
                .collect(Collectors.toList());
    }

    /** Paging: skip the first 'skip' recent notes, then take 'limit' (Stream skip + limit). */
    public List<Note> getRecentNotes(int skip, int limit) throws SQLException {
        return noteService.getAllNotes().stream()
                .sorted()
                .skip(skip)
                .limit(limit)
                .collect(Collectors.toList());
    }

    /** Number of different tags actually used by notes (Stream distinct). */
    public long countDistinctTagsInUse() throws SQLException {
        return noteService.getAllNotes().stream()
                .flatMap(n -> n.getTags().stream())
                .distinct()
                .count();
    }

    /** Most viewed notes, using a PriorityQueue (max-heap on view count). */
    public List<Note> getMostViewedNotes(int limit) throws SQLException {
        Queue<Note> heap = new PriorityQueue<>(Comparator.comparingInt(Note::getViewCount).reversed());
        for (Note n : noteService.getAllNotes()) {
            if (n.getViewCount() > 0) {
                heap.offer(n);
            }
        }
        List<Note> top = new ArrayList<>();
        while (!heap.isEmpty() && top.size() < limit) {
            top.add(heap.poll());
        }
        return top;
    }

    /** Category name -> number of notes (alphabetical, TreeMap). Notes without category are grouped. */
    public Map<String, Long> getNoteCountsByCategory() throws SQLException {
        return noteService.getAllNotes().stream()
                .collect(Collectors.groupingBy(Note::getCategoryLabel, TreeMap::new, Collectors.counting()));
    }

    /** Label/value rows for the dashboard. */
    public List<Pair<String, Integer>> getDashboardStats() throws SQLException {
        List<Note> notes = noteService.getAllNotes();
        List<Pair<String, Integer>> stats = new ArrayList<>();
        stats.add(new Pair<>("Total notes", countRows("notes")));
        stats.add(new Pair<>("Total categories", countRows("categories")));
        stats.add(new Pair<>("Total tags", countRows("tags")));
        stats.add(new Pair<>("Saved old versions", countRows("note_versions")));
        stats.add(new Pair<>("Tags in use", (int) countDistinctTagsInUse()));
        stats.add(new Pair<>("Total note views", notes.stream().mapToInt(Note::getViewCount).sum()));
        stats.add(new Pair<>("Notes without category", (int) notes.stream().filter(n -> n.getCategoryId() == null).count()));
        stats.add(new Pair<>("Notes without tags", (int) notes.stream().filter(n -> n.getTags().isEmpty()).count()));
        return stats;
    }

    private int countRows(String table) throws SQLException {
        if (!COUNTABLE_TABLES.contains(table)) {             // table name is never user input
            throw new IllegalArgumentException("Unknown table: " + table);
        }
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM " + table);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    // ---------- stream reports (pure logic on a list: no database, easy to unit test) ----------

    /** Category -> average content length in characters (groupingBy + averagingInt, alphabetical). */
    public static Map<String, Double> averageContentLengthByCategory(List<Note> notes) {
        return notes.stream()
                .collect(Collectors.groupingBy(Note::getCategoryLabel, TreeMap::new,
                        Collectors.averagingInt(n -> n.getContent().length())));
    }

    /** The 'limit' notes with the longest content (sorted + limit). */
    public static List<Note> longestNotes(List<Note> notes, int limit) {
        return notes.stream()
                .sorted(Comparator.comparingInt((Note n) -> n.getContent().length()).reversed()
                        .thenComparing(Note::getTitle, String.CASE_INSENSITIVE_ORDER))
                .limit(limit)
                .collect(Collectors.toList());
    }

    /** Every tag used at least once: lower-cased, distinct, alphabetical. */
    public static List<String> distinctSortedTags(List<Note> notes) {
        return notes.stream()
                .flatMap(n -> n.getTags().stream())
                .map(String::toLowerCase)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    /** Titles of the notes of one category, joined for printing (filter + map + joining). */
    public static String titlesInCategory(List<Note> notes, String categoryName) {
        return notes.stream()
                .filter(n -> categoryName.equalsIgnoreCase(n.getCategoryLabel()))
                .map(Note::getTitle)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.joining(", "));
    }

    public List<Note> getAllNotesForReport() throws SQLException {
        return noteService.getAllNotes();
    }
}
