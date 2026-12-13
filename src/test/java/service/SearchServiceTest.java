package service;

import model.Note;
import model.RelatedNote;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SearchServiceTest {

    private static Note note(int id, String title, String category, String... tags) {
        Note n = new Note(id, title, "content of " + title, 1, category,
                LocalDateTime.now(), LocalDateTime.now(), 0);
        n.getTags().addAll(Arrays.asList(tags));
        return n;
    }

    private final Note a = note(1, "Java Inheritance", "Programming", "java", "oop");
    private final Note b = note(2, "Java Polymorphism", "Programming", "java", "oop");
    private final Note c = note(3, "DBMS Normalization", "Databases", "dbms", "sql");
    private final List<Note> all = List.of(a, b, c);

    @Test
    void relatedNotesAreRankedAndExcludeCurrentNote() {
        List<RelatedNote> related = SearchService.rankRelated(a, all);
        assertEquals(1, related.size());
        assertEquals(2, related.get(0).getNote().getId());
        assertEquals(2, related.get(0).getSharedCount());
    }

    @Test
    void searchIsCaseInsensitiveAcrossTitleTagAndCategory() {
        assertEquals(2, SearchService.filterByKeyword(all, "JAVA").size());
        assertEquals(1, SearchService.filterByKeyword(all, "sql").size());
        assertEquals(1, SearchService.filterByKeyword(all, "databases").size());
    }
}
