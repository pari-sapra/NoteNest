package service;

import exception.InvalidNoteException;
import model.CsvImportResult;
import model.Note;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvServiceTest {

    private final CsvService csv = new CsvService();
    @TempDir Path tmp;

    private static Note note(int id, String title, String content, String cat, String... tags) {
        Note n = new Note(id, title, content, null, cat, LocalDateTime.now(), LocalDateTime.now(), 0);
        n.getTags().addAll(List.of(tags));
        return n;
    }

    private CsvImportResult parse(String text) throws IOException {
        return csv.parse(new StringReader(text));
    }

    // ---------- export ----------

    @Test
    void exportQuotesCommasQuotesAndLineBreaks() throws IOException {
        StringWriter out = new StringWriter();
        csv.write(List.of(note(1, "A, B", "He said \"hi\"\nsecond line", "Prog", "java", "oop")), out);
        String text = out.toString();
        assertTrue(text.startsWith("id,title,content,category,tags\r\n"));
        assertTrue(text.contains("\"A, B\""));
        assertTrue(text.contains("\"He said \"\"hi\"\"\nsecond line\""));
        assertTrue(text.contains("java;oop"));
    }

    @Test
    void plainFieldsAreNotQuoted() {
        assertEquals("simple", CsvService.escape("simple"));
        assertEquals("", CsvService.escape(null));
        assertEquals("\" padded \"", CsvService.escape(" padded "));
    }

    @Test
    void roundTripKeepsEveryTrickyCharacter() throws IOException {
        Note original = note(5, "Title, with \"quotes\"", "Line1\nLine2, comma\r\nLine3 \"q\"", "Data, Sci", "a", "b");
        StringWriter out = new StringWriter();
        csv.write(List.of(original), out);
        CsvImportResult r = parse(out.toString());
        assertEquals(1, r.getValid().size());
        assertTrue(r.getRejected().isEmpty());
        Note back = r.getValid().get(0);
        assertEquals(original.getTitle(), back.getTitle());
        assertEquals(original.getContent().trim(), back.getContent());
        assertEquals("Data, Sci", back.getCategoryName());
        assertEquals(List.of("a", "b"), back.getTags());
    }

    @Test
    void exportToFileWritesUtf8AndCreatesFolders() throws IOException {
        Path file = tmp.resolve("sub/dir/notes.csv");
        csv.exportToFile(List.of(note(1, "Caf\u00e9 \u20b9", "naïve", null)), file);
        String text = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(text.contains("Caf\u00e9 \u20b9"));
        CsvImportResult r = csv.parse(Files.newBufferedReader(file, StandardCharsets.UTF_8));
        assertEquals("Caf\u00e9 \u20b9", r.getValid().get(0).getTitle());
    }

    // ---------- import: valid ----------

    @Test
    void importReadsCategoryAndTagsAndIgnoresIdColumn() throws IOException {
        CsvImportResult r = parse("id,title,content,category,tags\n99,T,C,Programming,java;oop\n");
        Note n = r.getValid().get(0);
        assertEquals(0, n.getId(), "id column must be ignored so existing notes can never be overwritten");
        assertEquals("Programming", n.getCategoryName());
        assertEquals(List.of("java", "oop"), n.getTags());
    }

    @Test
    void columnOrderAndOptionalColumnsAreFlexible() throws IOException {
        CsvImportResult r = parse("CONTENT,Title\nbody,head\n");
        assertEquals(1, r.getValid().size());
        assertEquals("head", r.getValid().get(0).getTitle());
        assertNull(r.getValid().get(0).getCategoryName());
    }

    @Test
    void multilineQuotedFieldKeepsLineBreaksAndReportsCorrectLaterLineNumbers() throws IOException {
        String text = "title,content\n\"A\",\"l1\nl2\nl3\"\n,\"empty title\"\n";
        CsvImportResult r = parse(text);
        assertEquals(1, r.getValid().size());
        assertEquals("l1\nl2\nl3", r.getValid().get(0).getContent());
        assertEquals(1, r.getRejected().size());
        assertEquals(5, r.getRejected().get(0).getFirst(), "bad row starts on line 5");
    }

    @Test
    void windowsLineEndingsBomAndBlankLinesAreHandled() throws IOException {
        CsvImportResult r = parse("\uFEFFtitle,content\r\nA,one\r\n\r\nB,two\r\n");
        assertEquals(2, r.getValid().size());
        assertEquals(2, r.getTotalRows());
    }

    @Test
    void lastRowWithoutTrailingNewlineIsRead() throws IOException {
        assertEquals(1, parse("title,content\nA,B").getValid().size());
    }

    // ---------- import: invalid input ----------

    @Test
    void invalidRowsAreReportedNotThrown() throws IOException {
        String text = "title,content,category,tags\n"
                + "Good,body,Prog,java\n"
                + ",no title,Prog,java\n"
                + "No content,,Prog,java\n"
                + "Bad tag,body,Prog,\"ok;bad@tag\"\n"
                + "Short row\n"
                + "Good,body,Prog,java\n";                        // duplicate of row 1
        CsvImportResult r = parse(text);
        assertEquals(6, r.getTotalRows());
        assertEquals(1, r.getValid().size());
        assertEquals(5, r.getRejected().size());
        assertEquals(List.of(3, 4, 5, 6, 7), r.getRejected().stream().map(p -> p.getFirst()).toList());
    }

    @Test
    void boundaryTitleLength() throws IOException {
        String ok = "t".repeat(150), tooLong = "t".repeat(151);
        CsvImportResult r = parse("title,content\n" + ok + ",c\n" + tooLong + ",c\n");
        assertEquals(1, r.getValid().size());
        assertEquals(1, r.getRejected().size());
    }

    @Test
    void unterminatedQuoteRejectsThatRowOnly() throws IOException {
        CsvImportResult r = parse("title,content\nA,B\n\"broken,field\n");
        assertEquals(1, r.getValid().size());
        assertEquals(1, r.getRejected().size());
        assertTrue(r.getRejected().get(0).getSecond().contains("never closed"));
    }

    @Test
    void strayQuoteInsideUnquotedFieldIsRejected() throws IOException {
        CsvImportResult r = parse("title,content\nab\"c,body\n");
        assertEquals(0, r.getValid().size());
        assertEquals(1, r.getRejected().size());
    }

    @Test
    void missingRequiredHeaderThrowsInvalidNoteException() {
        assertThrows(InvalidNoteException.class, () -> parse("name,text\nA,B\n"));
        assertThrows(InvalidNoteException.class, () -> parse(""));
    }

    @Test
    void headerOnlyFileGivesZeroRows() throws IOException {
        CsvImportResult r = parse("title,content\n");
        assertEquals(0, r.getTotalRows());
        assertTrue(r.getValid().isEmpty());
    }

    @Test
    void sqlLookingTextIsJustTextAtParseLevel() throws IOException {
        CsvImportResult r = parse("title,content\n\"x'); DROP TABLE notes;--\",body\n");
        assertEquals("x'); DROP TABLE notes;--", r.getValid().get(0).getTitle());
    }

    @Test
    void sampleFileFromProjectBehavesAsDocumented() throws IOException {
        Path sample = Path.of("samples/import_sample.csv");
        if (!Files.exists(sample)) return;                       // when run from another folder
        CsvImportResult r = csv.parse(Files.newBufferedReader(sample, StandardCharsets.UTF_8));
        assertEquals(9, r.getTotalRows());
        assertEquals(5, r.getValid().size());                    // rows 1,2,3,4 and 8
        assertEquals(4, r.getRejected().size());                 // rows 5,6,7 and 9
    }
}
