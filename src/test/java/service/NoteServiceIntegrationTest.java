package service;

import database.DatabaseConnection;
import database.DatabaseInitializer;
import exception.InvalidNoteException;
import exception.NoteNotFoundException;
import model.CsvImportResult;
import model.Note;
import model.NoteVersion;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * INTEGRATION tests: need a running MySQL. They use a SEPARATE database called notenest_test and refuse to
 * run against anything else, so your real notenest_db is never touched.
 * If MySQL is not reachable the tests are SKIPPED (not passed) - see TESTING_REPORT.md.
 *
 * Settings (environment variables, all optional):
 *   NOTENEST_TEST_DB_URL       default jdbc:mysql://localhost:3306/notenest_test?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
 *   NOTENEST_TEST_DB_USER      default root
 *   NOTENEST_TEST_DB_PASSWORD  default = NOTENEST_DB_PASSWORD, or empty
 */
class NoteServiceIntegrationTest {

    private static boolean available = false;
    private static String url;
    private static String user;
    private static String password;

    private final HistoryService history = new HistoryService();
    private final NoteService notes = new NoteService(history);
    private final CsvService csv = new CsvService();
    @TempDir Path tmp;

    @BeforeAll
    static void connect() {
        url = env("NOTENEST_TEST_DB_URL", "jdbc:mysql://localhost:3306/notenest_test?createDatabaseIfNotExist=true"
                + "&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        user = env("NOTENEST_TEST_DB_USER", "root");
        password = env("NOTENEST_TEST_DB_PASSWORD", env("NOTENEST_DB_PASSWORD", ""));
        if (!url.contains("notenest_test")) {
            throw new IllegalStateException("Refusing to run: test database URL must contain 'notenest_test'.");
        }
        try (Connection c = DriverManager.getConnection(url, user, password)) {
            DatabaseConnection.configure(url, user, password);
            DatabaseInitializer.initialize();                       // creates tables (and demo data if empty)
            available = true;
        } catch (Exception e) {
            available = false;
            System.out.println("[integration tests skipped] cannot connect: " + e.getMessage());
        }
    }

    private static String env(String name, String fallback) {
        String v = System.getenv(name);
        return (v == null || v.isEmpty()) ? fallback : v;
    }

    @BeforeEach
    void cleanTestDatabase() throws Exception {
        Assumptions.assumeTrue(available, "MySQL not reachable - integration test skipped");
        try (Connection c = DatabaseConnection.getConnection(); Statement st = c.createStatement()) {
            st.execute("DELETE FROM note_versions");
            st.execute("DELETE FROM note_tags");
            st.execute("DELETE FROM notes");
            st.execute("DELETE FROM tags");
            st.execute("DELETE FROM categories");
        }
    }

    private int count(String table) throws Exception {
        try (Connection c = DatabaseConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ---------- CRUD + history ----------

    @Test
    void createReadUpdateDeleteWithHistory() throws Exception {
        int id = notes.createNote("First", "Body", null, List.of("java", "oop"));
        Note n = notes.getNoteById(id);
        assertEquals("First", n.getTitle());
        assertEquals(List.of("java", "oop"), n.getTags());
        assertNull(n.getCategoryId());

        notes.updateNote(id, "Second", "New body", null, List.of("java"));
        assertEquals("Second", notes.getNoteById(id).getTitle());
        List<NoteVersion> versions = history.getEditHistory(id);
        assertEquals(1, versions.size());
        assertEquals("First", versions.get(0).getPreviousTitle());
        assertEquals("Body", versions.get(0).getPreviousContent());

        notes.deleteNote(id);
        assertThrows(NoteNotFoundException.class, () -> notes.getNoteById(id));
        assertEquals(0, count("note_versions"), "history removed by ON DELETE CASCADE");
        assertEquals(0, count("note_tags"));
    }

    @Test
    void deleteOrUpdateMissingNoteThrowsCheckedException() {
        assertThrows(NoteNotFoundException.class, () -> notes.deleteNote(123456));
        assertThrows(NoteNotFoundException.class, () -> notes.updateNote(123456, "T", "C", null, List.of()));
    }

    @Test
    void invalidNoteIsRejectedBeforeAnySql() throws Exception {
        assertThrows(InvalidNoteException.class, () -> notes.createNote("", "x", null, List.of()));
        assertEquals(0, count("notes"));
    }

    @Test
    void sqlInjectionTextIsStoredAsPlainText() throws Exception {
        String evil = "x'); DROP TABLE notes;--";
        int id = notes.createNote(evil, "body' OR '1'='1", null, List.of());
        assertEquals(evil, notes.getNoteById(id).getTitle());
        assertEquals("body' OR '1'='1", notes.getNoteById(id).getContent());
        assertEquals(1, count("notes"), "table still exists and holds exactly the one row");
        assertEquals(1, SearchService.filterByKeyword(notes.getAllNotes(), "drop table").size());
    }

    // ---------- transactions / rollback ----------

    @Test
    void failedImportRollsBackEverything() throws Exception {
        int keep = notes.createNote("Existing", "stays", null, List.of("java"));
        List<Note> drafts = List.of(
                Note.draft("Good one", "ok", "NewCategory", List.of("tagx")),
                Note.draft("Bad one", "ok", "c".repeat(60), List.of()));     // category name too long -> fails 2nd
        assertThrows(InvalidNoteException.class, () -> notes.importNotes(drafts));
        assertEquals(1, count("notes"), "first draft must have been rolled back");
        assertEquals(0, count("categories"), "category created inside the transaction was rolled back");
        assertEquals("Existing", notes.getNoteById(keep).getTitle());
    }

    @Test
    void successfulImportCreatesCategoriesAndTagsOnceCaseInsensitively() throws Exception {
        List<Integer> ids = notes.importNotes(List.of(
                Note.draft("A", "a", "Programming", List.of("Java")),
                Note.draft("B", "b", "programming", List.of("java", "oop"))));
        assertEquals(2, ids.size());
        assertEquals(1, count("categories"));
        assertEquals(2, count("tags"));
        assertEquals("Programming", notes.getNoteById(ids.get(1)).getCategoryName());
    }

    @Test
    void createNoteFromDraftReturnsId() throws Exception {
        int id = notes.createNote(Note.draft("Quick", "text", "Cat", List.of("t1")));
        assertEquals("Cat", notes.getNoteById(id).getCategoryName());
    }

    // ---------- CSV end to end ----------

    @Test
    void csvImportAddsValidRowsReportsInvalidOnesAndNeverTouchesExistingNotes() throws Exception {
        int existing = notes.createNote("Java Streams, Part 1",
                "Streams process data in a pipeline: source, intermediate operations, terminal operation.",
                null, List.of("old"));
        Path file = tmp.resolve("in.csv");
        Files.writeString(file, Files.readString(Path.of("samples/import_sample.csv"), StandardCharsets.UTF_8),
                StandardCharsets.UTF_8);

        CsvImportResult r = csv.importFromFile(file, notes);

        // sample: 9 rows -> 5 valid in file; 'Java Streams, Part 1' (row 1) already exists -> skipped
        assertEquals(9, r.getTotalRows());
        assertEquals(4, r.getImported());
        assertEquals(5, r.getRejected().size());
        assertEquals(5, count("notes"));
        Note untouched = notes.getNoteById(existing);
        assertEquals(List.of("old"), untouched.getTags(), "existing note must not be modified");
        assertEquals(0, history.getEditHistory(existing).size());
    }

    @Test
    void importingTheSameFileTwiceAddsNothingTheSecondTime() throws Exception {
        Path file = tmp.resolve("twice.csv");
        Files.writeString(file, "title,content,category,tags\nA,one,Prog,java\nB,two,,\n", StandardCharsets.UTF_8);
        assertEquals(2, csv.importFromFile(file, notes).getImported());
        CsvImportResult second = csv.importFromFile(file, notes);
        assertEquals(0, second.getImported());
        assertEquals(2, count("notes"));
    }

    @Test
    void exportThenImportRoundTripThroughDatabase() throws Exception {
        notes.createNote(Note.draft("Tricky, \"title\"", "line1\nline2, with comma and \"quotes\"", "Cat, A", List.of("t1", "t2")));
        Path file = tmp.resolve("export.csv");
        csv.exportToFile(notes.getAllNotes(), file);

        try (Connection c = DatabaseConnection.getConnection(); Statement st = c.createStatement()) {
            st.execute("DELETE FROM notes");
        }
        CsvImportResult r = csv.importFromFile(file, notes);
        assertEquals(1, r.getImported());
        Note back = notes.getAllNotes().get(0);
        assertEquals("Tricky, \"title\"", back.getTitle());
        assertEquals("line1\nline2, with comma and \"quotes\"", back.getContent());
        assertEquals("Cat, A", back.getCategoryName());
        assertEquals(List.of("t1", "t2"), back.getTags());
    }

    @Test
    void quickNoteParserIntegratesWithNoteService() throws Exception {
        Note draft = new QuickNoteParser().parseOne(
                "NOTE \"Java Collections\" CATEGORY \"Programming\" TAGS \"java\" \"collections\" "
              + "CONTENT \"Collections store and manage groups of objects.\"");
        int id = notes.createNote(draft);
        Note saved = notes.getNoteById(id);
        assertEquals("Programming", saved.getCategoryName());
        assertEquals(List.of("collections", "java"), saved.getTags());   // DB returns tags alphabetically
    }

    // ---------- backup from database notes ----------

    @Test
    void backupPipelineExportsNotesLoadedFromDatabase() throws Exception {
        for (int i = 1; i <= 7; i++) notes.createNote("Note " + i, "content " + i, null, List.of("t"));
        List<Note> all = notes.getAllNotes();
        BackupStatus status = new BackupStatus(all.size());
        Thread worker = new Thread(new BackupTask(all, tmp.resolve("bk"), new ExportService(), status));
        worker.start();
        worker.join();
        assertEquals(7, status.getExported());
        assertEquals(0, status.getFailed());
    }
}
