package service;

import model.Note;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsReportTest {

    private static Note n(int id, String title, String content, String cat, String... tags) {
        Note x = new Note(id, title, content, null, cat, LocalDateTime.now(), LocalDateTime.now(), 0);
        x.getTags().addAll(List.of(tags));
        return x;
    }

    private final List<Note> notes = List.of(
            n(1, "Short", "abcd", "Prog", "Java", "oop"),
            n(2, "Longest", "abcdefghij", "Prog", "java"),
            n(3, "Mid", "abcdef", "DB", "sql"),
            n(4, "Lonely", "xx", null));

    @Test
    void averageLengthPerCategoryIsGroupedAndSorted() {
        Map<String, Double> avg = AnalyticsService.averageContentLengthByCategory(notes);
        assertEquals(List.of("-", "DB", "Prog"), List.copyOf(avg.keySet()));
        assertEquals(7.0, avg.get("Prog"));
        assertEquals(6.0, avg.get("DB"));
    }

    @Test
    void longestNotesAreSortedAndLimited() {
        List<Note> top = AnalyticsService.longestNotes(notes, 2);
        assertEquals(List.of("Longest", "Mid"), top.stream().map(Note::getTitle).toList());
        assertTrue(AnalyticsService.longestNotes(notes, 0).isEmpty());
        assertEquals(4, AnalyticsService.longestNotes(notes, 99).size());
    }

    @Test
    void distinctSortedTagsIgnoreCase() {
        assertEquals(List.of("java", "oop", "sql"), AnalyticsService.distinctSortedTags(notes));
        assertTrue(AnalyticsService.distinctSortedTags(List.of()).isEmpty());
    }

    @Test
    void titlesInCategoryUsesFilterMapJoining() {
        assertEquals("Longest, Short", AnalyticsService.titlesInCategory(notes, "prog"));
        assertEquals("", AnalyticsService.titlesInCategory(notes, "none"));
    }
}
