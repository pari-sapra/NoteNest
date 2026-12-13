package service;

import exception.InvalidNoteException;
import model.Note;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class QuickNoteParserTest {

    private final QuickNoteParser parser = new QuickNoteParser();

    private static final String FULL =
            "NOTE \"Java Collections\"\n"
          + "CATEGORY \"Programming\"\n"
          + "TAGS \"java\" \"collections\"\n"
          + "CONTENT \"Collections store and manage groups of objects.\"\n";

    private String message(String text) {
        return assertThrows(InvalidNoteException.class, () -> parser.parseAll(text)).getMessage();
    }

    @Test
    void parsesTheDocumentedFormatIntoANoteObject() {
        Note n = parser.parseOne(FULL);
        assertEquals("Java Collections", n.getTitle());
        assertEquals("Programming", n.getCategoryName());
        assertEquals(List.of("java", "collections"), n.getTags());
        assertEquals("Collections store and manage groups of objects.", n.getContent());
    }

    @Test
    void quotedStringsKeepSpacesCommasAndKeywordsInside() {
        Note n = parser.parseOne("NOTE \"A, B  and TAGS\"\nCONTENT \"NOTE CONTENT \\\"x\\\" end\"");
        assertEquals("A, B  and TAGS", n.getTitle());
        assertEquals("NOTE CONTENT \"x\" end", n.getContent());
    }

    @Test
    void escapeSequencesGiveMultilineContent() {
        Note n = parser.parseOne("NOTE \"T\"\nCONTENT \"line1\\nline2\\\\end\"");
        assertEquals("line1\nline2\\end", n.getContent());
    }

    @Test
    void categoryAndTagsAreOptional() {
        Note n = parser.parseOne("NOTE \"T\" CONTENT \"C\"");
        assertNull(n.getCategoryName());
        assertTrue(n.getTags().isEmpty());
    }

    @Test
    void keywordsAreCaseInsensitiveAndFieldOrderIsFree() {
        // CONTENT before NOTE is invalid:
        assertThrows(InvalidNoteException.class, () -> parser.parseOne("content \"C\" note \"T\""));
        Note ok = parser.parseOne("note \"T\"\ntags \"a\"\ncontent \"C\"\ncategory \"Cat\"");
        assertEquals("Cat", ok.getCategoryName());
        assertEquals(List.of("a"), ok.getTags());
    }

    @Test
    void tagsAreNormalisedAndDeduplicated() {
        Note n = parser.parseOne("NOTE \"T\" TAGS \"Java\" \"JAVA\" \" oop \" CONTENT \"C\"");
        assertEquals(List.of("java", "oop"), n.getTags());
    }

    @Test
    void severalNotesInOneText() {
        List<Note> notes = parser.parseAll(FULL + "\nNOTE \"Second\"\nCONTENT \"Two\"\n");
        assertEquals(2, notes.size());
        assertEquals("Second", notes.get(1).getTitle());
    }

    @Test
    void readerOverloadWorks() throws Exception {
        assertEquals(1, parser.parseAll(new StringReader(FULL)).size());
    }

    // ---------- malformed / missing input ----------

    @Test
    void emptyInputIsRejected() {
        assertTrue(message("   ").contains("Nothing to parse"));
        assertThrows(InvalidNoteException.class, () -> parser.parseAll((String) null));
    }

    @Test
    void missingContentIsReportedWithLineNumber() {
        String m = message("\n\nNOTE \"T\"\nCATEGORY \"C\"");
        assertTrue(m.contains("CONTENT is missing") && m.contains("line 3"), m);
    }

    @Test
    void missingTitleOrNoteKeywordIsReported() {
        assertTrue(message("CATEGORY \"C\"").contains("before any NOTE"));
        assertTrue(message("NOTE CONTENT \"x\"").contains("must be followed by text in double quotes"));
    }

    @Test
    void unquotedValueIsRejected() {
        assertTrue(message("NOTE Java\nCONTENT \"x\"").contains("double quotes"));
    }

    @Test
    void missingClosingQuoteIsDetectedWithItsLine() {
        String m = message("NOTE \"Title\nCONTENT \"x\"");
        assertTrue(m.contains("missing closing double quote") && m.contains("line 1"), m);
    }

    @Test
    void unknownKeywordAndStrayCharactersAreRejected() {
        assertTrue(message("NOTE \"T\" COLOUR \"red\" CONTENT \"C\"").contains("unknown keyword"));
        assertTrue(message("NOTE \"T\" 123 CONTENT \"C\"").contains("expected a keyword"));
        assertTrue(message("NOTE \"T\" ; CONTENT \"C\"").contains("expected a keyword"));
    }

    @Test
    void emptyTagsAndDuplicateFieldsAreRejected() {
        assertTrue(message("NOTE \"T\" TAGS CONTENT \"C\"").contains("at least one quoted tag"));
        assertTrue(message("NOTE \"T\" CONTENT \"C\" CONTENT \"D\"").contains("appears twice"));
        assertTrue(message("NOTE \"T\" TAGS \"a\" TAGS \"b\" CONTENT \"C\"").contains("TAGS appears twice"));
    }

    @Test
    void validationRulesFromInputValidatorApply() {
        assertTrue(message("NOTE \"  \" CONTENT \"C\"").contains("Title cannot be empty"));
        assertTrue(message("NOTE \"T\" CONTENT \"  \"").contains("Content cannot be empty"));
        assertTrue(message("NOTE \"T\" TAGS \"bad@tag\" CONTENT \"C\"").contains("invalid characters"));
        assertTrue(message("NOTE \"T\" CATEGORY \"" + "x".repeat(51) + "\" CONTENT \"C\"").contains("too long"));
    }

    @Test
    void titleLengthBoundary() {
        assertEquals(150, parser.parseOne("NOTE \"" + "t".repeat(150) + "\" CONTENT \"C\"").getTitle().length());
        assertTrue(message("NOTE \"" + "t".repeat(151) + "\" CONTENT \"C\"").contains("too long"));
    }
}
