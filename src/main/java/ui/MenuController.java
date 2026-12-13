package ui;

import exception.NoteNestException;
import exception.InvalidNoteException;
import model.Category;
import model.CsvImportResult;
import model.Note;
import model.NoteVersion;
import model.RelatedNote;
import model.Tag;
import service.AnalyticsService;
import service.BackupStatus;
import service.BackupTask;
import service.CategoryService;
import service.CsvService;
import service.FileDemoService;
import service.QuickNoteParser;
import service.ExportService;
import service.HistoryService;
import service.NoteService;
import service.SearchService;
import service.TagService;
import util.ConsoleUI;
import util.GenericUtils;
import util.InputValidator;
import util.Pair;

import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;

/** The console menu: shows options, reads input and calls the services. */
public class MenuController {

    /** Functional interface: every menu option is one action that may throw. */
    @FunctionalInterface
    private interface MenuAction {
        void run() throws Exception;
    }

    // Two-dimensional array: {option number, label}
    private static final String[][] MENU = {
            {"1", "Dashboard"},
            {"2", "Create New Note"},
            {"3", "View All Notes"},
            {"4", "Search Notes"},
            {"5", "Manage Categories"},
            {"6", "Manage Tags"},
            {"7", "Find Related Notes"},
            {"8", "View Edit History"},
            {"9", "Export Note / Backup All"},
            {"10", "Frequently Used Topics"},
            {"11", "Update Note"},
            {"12", "Delete Note"},
            {"13", "Export Notes to CSV"},
            {"14", "Import Notes from CSV"},
            {"15", "Quick Note (StreamTokenizer parser)"},
            {"16", "Exit"}
    };
    private static final int EXIT_OPTION = 16;

    private final Scanner in;
    private final NoteService noteService;
    private final CategoryService categoryService;
    private final TagService tagService;
    private final SearchService searchService;
    private final AnalyticsService analyticsService;
    private final ExportService exportService;
    private final CsvService csvService = new CsvService();
    private final QuickNoteParser quickNoteParser = new QuickNoteParser();

    private final Map<Integer, MenuAction> actions = new LinkedHashMap<>();
    private final Deque<Note> recentlyViewed = new ArrayDeque<>();      // this session only

    public MenuController(Scanner in) {
        this.in = in;
        HistoryService historyService = new HistoryService();
        this.noteService = new NoteService(historyService);
        this.categoryService = new CategoryService(noteService);
        this.tagService = new TagService(noteService);
        this.searchService = new SearchService(noteService);
        this.analyticsService = new AnalyticsService(noteService);
        this.exportService = new ExportService();
        this.historyService = historyService;

        actions.put(1, this::showDashboard);
        actions.put(2, this::createNote);
        actions.put(3, this::viewAllNotes);
        actions.put(4, this::searchNotes);
        actions.put(5, this::manageCategories);
        actions.put(6, this::manageTags);
        actions.put(7, this::findRelatedNotes);
        actions.put(8, this::viewEditHistory);
        actions.put(9, this::exportMenu);
        actions.put(10, this::showFrequentTopics);
        actions.put(11, this::updateNote);
        actions.put(12, this::deleteNote);
        actions.put(13, this::exportCsv);
        actions.put(14, this::importCsv);
        actions.put(15, this::quickNote);
    }

    private final HistoryService historyService;

    // ================= main loop =================

    public void start() {
        boolean running = true;
        while (running) {
            printMenu();
            try {
                int choice = InputValidator.readInt(in, "Enter your choice (1-16): ", 1, EXIT_OPTION);
                if (choice == EXIT_OPTION) {
                    running = false;
                } else {
                    runSafely(actions.get(choice));
                }
            } catch (NoSuchElementException e) {         // input stream closed (e.g. Ctrl+D)
                ConsoleUI.info("Input closed. Exiting.");
                running = false;
            }
        }
        ConsoleUI.banner("Thank you for using NoteNest. Goodbye!");
    }

    /** Runs one action and turns every exception into a friendly message (app never crashes). */
    private void runSafely(MenuAction action) {
        try {
            action.run();
        } catch (InvalidNoteException | NoteNestException e) {
            ConsoleUI.error(e.getMessage());
        } catch (SQLException e) {
            ConsoleUI.error("Database error: " + e.getMessage());
        } catch (IOException e) {
            ConsoleUI.error("File error: " + e.getMessage());
        } catch (NoSuchElementException e) {
            throw e;                                       // let start() handle closed input
        } catch (Exception e) {
            ConsoleUI.error("Unexpected problem: " + e);
        } finally {
            System.out.println();
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println(ConsoleUI.line('='));
        System.out.println(ConsoleUI.center("NOTENEST - SMART NOTES"));
        System.out.println(ConsoleUI.line('='));
        for (String[] row : MENU) {
            System.out.printf("   %2s. %s%n", row[0], row[1]);
        }
        System.out.println(ConsoleUI.line('='));
    }

    // ================= 1. dashboard =================

    private void showDashboard() throws SQLException {
        ConsoleUI.banner("DASHBOARD");
        for (Pair<String, Integer> stat : analyticsService.getDashboardStats()) {
            System.out.printf("   %-26s : %d%n", stat.getFirst(), stat.getSecond());
        }
        ConsoleUI.section("Recently updated notes");
        printNoteTable(analyticsService.getRecentNotes(5));
        ConsoleUI.section("Frequently used topics");
        printTopics(analyticsService.getFrequentTopics(5));
        ConsoleUI.section("Notes per category");
        analyticsService.getNoteCountsByCategory()
                .forEach((name, count) -> System.out.printf("   %-24s %d%n", name, count));
    }

    // ================= 2. create =================

    private void createNote() throws SQLException, NoteNestException {
        ConsoleUI.banner("CREATE NEW NOTE");
        String title = InputValidator.readRequired(in, "Title: ", InputValidator.MAX_TITLE);
        String content = InputValidator.readMultiline(in, "Content");
        Integer categoryId = pickCategory();
        List<String> tags = readTags("Tags (comma separated, blank for none): ");

        int id = noteService.createNote(title, content, categoryId, tags);
        ConsoleUI.success("Note created with ID " + id + ".");
    }

    // ================= 3. view =================

    private void viewAllNotes() throws SQLException, NoteNestException {
        ConsoleUI.banner("ALL NOTES");
        printNoteTable(noteService.getAllNotes());
        offerToOpenNote();
    }

    private void offerToOpenNote() throws SQLException, NoteNestException {
        int id = InputValidator.readInt(in, "Enter a note ID to open it (0 to go back): ", 0, Integer.MAX_VALUE);
        if (id != 0) {
            openNote(id);
        }
    }

    private void openNote(int id) throws SQLException, NoteNestException {
        Note note = noteService.getNoteById(id);
        noteService.incrementViewCount(id);
        note.setViewCount(note.getViewCount() + 1);
        rememberViewed(note);

        ConsoleUI.section("Note #" + id);
        System.out.println(note.toDisplayString());

        List<RelatedNote> related = searchService.findRelatedNotes(id);
        ConsoleUI.section("Related notes");
        printRelated(GenericUtils.firstN(related, 3));
    }

    private void rememberViewed(Note note) {
        recentlyViewed.removeIf(n -> n.getId() == note.getId());
        recentlyViewed.addFirst(note);
        while (recentlyViewed.size() > 5) {
            recentlyViewed.removeLast();
        }
    }

    // ================= 4. search =================

    private void searchNotes() throws SQLException, NoteNestException {
        ConsoleUI.banner("SEARCH NOTES");
        String keyword = InputValidator.readRequired(in, "Keyword (title, content, tag or category): ", 100);
        List<Note> results = searchService.searchByKeyword(keyword);
        System.out.println("\n" + results.size() + " note(s) found for '" + keyword + "':\n");
        printNoteTable(results);
        if (!results.isEmpty()) {
            offerToOpenNote();
        }
    }

    // ================= 5. categories =================

    private void manageCategories() throws SQLException, NoteNestException {
        while (true) {
            ConsoleUI.banner("MANAGE CATEGORIES");
            System.out.println("   1. View all categories");
            System.out.println("   2. Add a category");
            System.out.println("   3. View notes in a category");
            System.out.println("   0. Back");
            int choice = InputValidator.readInt(in, "Choice: ", 0, 3);
            if (choice == 0) return;
            if (choice == 1) {
                Map<String, Long> counts = analyticsService.getNoteCountsByCategory();
                List<Category> cats = categoryService.getAllCategories();
                if (cats.isEmpty()) ConsoleUI.info("No categories yet.");
                for (Category c : cats) {
                    System.out.printf("   %-28s %d note(s)%n", c.toDisplayString(), counts.getOrDefault(c.getName(), 0L));
                }
            } else if (choice == 2) {
                String name = InputValidator.readRequired(in, "New category name: ", InputValidator.MAX_CATEGORY);
                Category c = categoryService.addCategory(name);
                ConsoleUI.success("Category added: " + c.toDisplayString());
            } else {
                List<Category> cats = categoryService.getAllCategories();
                GenericUtils.printAll(cats);
                int id = InputValidator.readInt(in, "Category ID: ", 1, Integer.MAX_VALUE);
                printNoteTable(categoryService.getNotesByCategory(id));
            }
        }
    }

    // ================= 6. tags =================

    private void manageTags() throws SQLException, NoteNestException {
        while (true) {
            ConsoleUI.banner("MANAGE TAGS");
            System.out.println("   1. View all tags");
            System.out.println("   2. Add a tag");
            System.out.println("   3. View notes with a tag");
            System.out.println("   0. Back");
            int choice = InputValidator.readInt(in, "Choice: ", 0, 3);
            if (choice == 0) return;
            if (choice == 1) {
                List<Tag> tags = tagService.getAllTags();
                if (tags.isEmpty()) ConsoleUI.info("No tags yet.");
                GenericUtils.printAll(tags);
            } else if (choice == 2) {
                String name = InputValidator.readRequired(in, "New tag name: ", InputValidator.MAX_TAG);
                Tag t = tagService.addTag(name);
                ConsoleUI.success("Tag added: " + t.toDisplayString());
            } else {
                String name = InputValidator.readRequired(in, "Tag name: ", InputValidator.MAX_TAG);
                List<Note> notes = tagService.getNotesByTag(name);
                System.out.println("\n" + notes.size() + " note(s) with tag '" + name.trim().toLowerCase() + "':\n");
                printNoteTable(notes);
            }
        }
    }

    // ================= 7. related =================

    private void findRelatedNotes() throws SQLException, NoteNestException {
        ConsoleUI.banner("FIND RELATED NOTES");
        int id = InputValidator.readInt(in, "Note ID: ", 1, Integer.MAX_VALUE);
        Note note = noteService.getNoteById(id);
        System.out.println("\nCurrent note : " + note.shortLabel());
        System.out.println("Its tags     : " + note.getTagsText());
        ConsoleUI.section("Related notes (most shared tags first)");
        printRelated(searchService.findRelatedNotes(id));
    }

    // ================= 8. history =================

    private void viewEditHistory() throws SQLException, NoteNestException {
        ConsoleUI.banner("EDIT HISTORY");
        int id = InputValidator.readInt(in, "Note ID: ", 1, Integer.MAX_VALUE);
        Note note = noteService.getNoteById(id);

        ConsoleUI.section("Current version");
        System.out.println("Title    : " + note.getTitle());
        System.out.println("Modified : " + note.getUpdatedAt().format(Note.DATE_FORMAT));
        System.out.println("Content  : " + note.getContent());

        List<NoteVersion> versions = historyService.getEditHistory(id);
        ConsoleUI.section("Previous versions (" + versions.size() + ")");
        if (versions.isEmpty()) {
            ConsoleUI.info("This note has never been edited.");
            return;
        }
        ListIterator<NoteVersion> it = versions.listIterator();   // versions are newest first
        while (it.hasNext()) {
            int position = it.nextIndex();
            NoteVersion v = it.next();
            System.out.println("\n--- Version " + (versions.size() - position) + " ---");
            System.out.println(v.toDisplayString());
        }
    }

    // ================= 9. export / backup =================

    private void exportMenu() throws SQLException, NoteNestException, IOException, InterruptedException {
        ConsoleUI.banner("EXPORT");
        System.out.println("   1. Export one note to a .txt file");
        System.out.println("   2. Backup ALL notes (producer-consumer threads, live progress)");
        System.out.println("   3. File handling demo (byte streams vs character streams, StreamTokenizer)");
        System.out.println("   0. Back");
        int choice = InputValidator.readInt(in, "Choice: ", 0, 3);
        if (choice == 1) {
            exportSingleNote();
        } else if (choice == 2) {
            backupAllNotes();
        } else if (choice == 3) {
            fileDemo();
        }
    }

    private void exportSingleNote() throws SQLException, NoteNestException, IOException {
        int id = InputValidator.readInt(in, "Note ID to export: ", 1, Integer.MAX_VALUE);
        Note note = noteService.getNoteById(id);
        String folderInput = InputValidator.readLine(in, "Folder (press Enter for 'exports'): ").trim();
        Path folder;
        try {
            folder = folderInput.isEmpty() ? ExportService.EXPORT_DIR : Paths.get(folderInput);
        } catch (InvalidPathException e) {
            ConsoleUI.error("Invalid folder path: " + e.getMessage());
            return;
        }
        Path file = exportService.exportNoteToTextFile(note, folder);
        ConsoleUI.success("Note exported to: " + file.toAbsolutePath());
        if (InputValidator.confirm(in, "Show the exported file?")) {
            System.out.println(ConsoleUI.line('-'));
            System.out.print(exportService.readTextFile(file));
            System.out.println(ConsoleUI.line('-'));
        }
    }

    private void backupAllNotes() throws SQLException, InterruptedException {
        List<Note> notes = noteService.getAllNotes();
        if (notes.isEmpty()) {
            ConsoleUI.info("There are no notes to back up.");
            return;
        }
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path folder = ExportService.EXPORT_DIR.resolve("backup_" + stamp);
        BackupStatus status = new BackupStatus(notes.size());

        // BackupThread starts a Producer and a Consumer that talk through a shared queue (wait/notifyAll).
        Thread worker = new Thread(new BackupTask(notes, folder, exportService, status, 150), "BackupThread");
        System.out.println("Thread state before start : " + worker.getState());   // NEW
        worker.start();
        System.out.println("Pipeline: BackupProducer --> NoteExportQueue(" + BackupTask.QUEUE_CAPACITY
                + ") --> BackupConsumer\n");
        int seen = 0;
        try {
            while (true) {
                int processed = status.awaitProgress(seen);       // main thread sleeps in wait() until progress
                if (processed > seen) {
                    printProgress(processed, status);
                    seen = processed;
                }
                if (status.isFinished()) {
                    break;
                }
            }
            worker.join();
        } catch (InterruptedException e) {
            worker.interrupt();                                   // cancel: workers stop cleanly
            worker.join(2000);
            Thread.currentThread().interrupt();
            throw e;
        }
        System.out.println("Thread state after finish : " + worker.getState());   // TERMINATED

        if (status.getFailed() == 0) {
            ConsoleUI.success("Backup complete: " + status.getExported() + " note(s) saved in "
                    + folder.toAbsolutePath());
        } else {
            ConsoleUI.error("Backup finished with problems: " + status.getExported() + " saved, "
                    + status.getFailed() + " failed.");
            System.out.print(status.getLog());
        }
    }

    private void printProgress(int processed, BackupStatus status) {
        int total = status.getTotal();
        int filled = total == 0 ? 0 : processed * 20 / total;
        System.out.printf("   [%s%s] %d/%d  (%d%%)  produced so far: %d%n",
                "#".repeat(filled), "-".repeat(20 - filled), processed, total,
                total == 0 ? 100 : processed * 100 / total, status.getProduced());
    }

    private void fileDemo() throws IOException {
        ConsoleUI.section("File handling demo");
        for (String line : new FileDemoService().runDemo(ExportService.EXPORT_DIR.resolve("file_demo"))) {
            System.out.println("   " + line);
        }
    }

    // ================= 13. CSV export =================

    private void exportCsv() throws SQLException, IOException {
        ConsoleUI.banner("EXPORT NOTES TO CSV");
        List<Note> notes = noteService.getAllNotes();
        if (notes.isEmpty()) {
            ConsoleUI.info("There are no notes to export.");
            return;
        }
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String input = InputValidator.readLine(in, "File (press Enter for exports/notes_" + stamp + ".csv): ").trim();
        Path file;
        try {
            file = input.isEmpty() ? ExportService.EXPORT_DIR.resolve("notes_" + stamp + ".csv") : Paths.get(input);
        } catch (InvalidPathException e) {
            ConsoleUI.error("Invalid file path: " + e.getMessage());
            return;
        }
        csvService.exportToFile(notes, file);
        ConsoleUI.success(notes.size() + " note(s) exported to: " + file.toAbsolutePath());
    }

    // ================= 14. CSV import =================

    private void importCsv() throws SQLException, IOException {
        ConsoleUI.banner("IMPORT NOTES FROM CSV");
        System.out.println("Expected columns: id,title,content,category,tags   (tags separated by ';')");
        System.out.println("Try the sample file:  samples/import_sample.csv");
        System.out.println("Import only ADDS new notes. Existing notes are never changed.");
        String input = InputValidator.readRequired(in, "CSV file path: ", 500);
        Path file;
        try {
            file = Paths.get(input);
        } catch (InvalidPathException e) {
            ConsoleUI.error("Invalid file path: " + e.getMessage());
            return;
        }
        if (!java.nio.file.Files.isRegularFile(file)) {
            ConsoleUI.error("File not found: " + file.toAbsolutePath());
            return;
        }
        CsvImportResult result = csvService.importFromFile(file, noteService);
        ConsoleUI.section("Import report");
        System.out.println("   Data rows read     : " + result.getTotalRows());
        System.out.println("   Notes imported     : " + result.getImported());
        System.out.println("   Rows not imported  : " + result.getRejected().size());
        result.getRejected().forEach(r -> System.out.println("      - "
                + (r.getFirst() > 0 ? "line " + r.getFirst() + ": " : "") + r.getSecond()));
        if (result.getImported() > 0) {
            ConsoleUI.success(result.getImported() + " note(s) added to the database.");
        } else {
            ConsoleUI.info("No new notes were added.");
        }
    }

    // ================= 15. quick note (StreamTokenizer) =================

    private void quickNote() throws SQLException, IOException {
        ConsoleUI.banner("QUICK NOTE (StreamTokenizer)");
        System.out.println("Format (CATEGORY and TAGS are optional):");
        System.out.println("   NOTE \"Java Collections\"");
        System.out.println("   CATEGORY \"Programming\"");
        System.out.println("   TAGS \"java\" \"collections\"");
        System.out.println("   CONTENT \"Collections store and manage groups of objects.\"");
        System.out.println("\n   1. Type or paste a quick note");
        System.out.println("   2. Load quick notes from a text file (try samples/quick_note_sample.txt)");
        System.out.println("   0. Back");
        int choice = InputValidator.readInt(in, "Choice: ", 0, 2);
        if (choice == 0) return;

        List<Note> drafts;
        if (choice == 1) {
            String text = InputValidator.readMultiline(in, "Quick note");
            drafts = quickNoteParser.parseAll(text);
        } else {
            String input = InputValidator.readRequired(in, "File path: ", 500);
            try (Reader reader = new FileReader(input, StandardCharsets.UTF_8)) {
                drafts = quickNoteParser.parseAll(reader);
            }
        }
        ConsoleUI.section("Parsed " + drafts.size() + " note(s)");
        for (Note d : drafts) {
            System.out.println("   Title    : " + d.getTitle());
            System.out.println("   Category : " + (d.getCategoryName() == null ? "-" : d.getCategoryName()));
            System.out.println("   Tags     : " + d.getTagsText());
            System.out.println("   Content  : " + ConsoleUI.truncate(d.getContent(), 60));
            System.out.println();
        }
        if (InputValidator.confirm(in, "Save to the database?")) {
            List<Integer> ids = noteService.importNotes(drafts);
            ConsoleUI.success(ids.size() + " note(s) created with ID(s) " + ids + ".");
        } else {
            ConsoleUI.info("Nothing was saved.");
        }
    }

    // ================= 10. topics =================

    private void showFrequentTopics() throws SQLException {
        ConsoleUI.banner("FREQUENTLY USED TOPICS");
        printTopics(analyticsService.getFrequentTopics(10));

        ConsoleUI.section("Most viewed notes");
        printNoteTable(analyticsService.getMostViewedNotes(5));

        List<Note> all = analyticsService.getAllNotesForReport();
        ConsoleUI.section("Stream report: average content length per category");
        AnalyticsService.averageContentLengthByCategory(all)
                .forEach((cat, avg) -> System.out.printf("   %-24s %.0f characters%n", cat, avg));
        ConsoleUI.section("Stream report: 3 longest notes");
        AnalyticsService.longestNotes(all, 3).forEach(n ->
                System.out.printf("   %-30s %d characters%n", ConsoleUI.truncate(n.getTitle(), 30), n.getContent().length()));
        ConsoleUI.section("Stream report: all tags in use");
        System.out.println("   " + String.join(", ", AnalyticsService.distinctSortedTags(all)));

        ConsoleUI.section("Recently opened in this session");
        if (recentlyViewed.isEmpty()) {
            ConsoleUI.info("You have not opened any note yet in this session.");
        } else {
            recentlyViewed.forEach(n -> System.out.println("   " + n.shortLabel()));
        }
    }

    // ================= 11. update =================

    private void updateNote() throws SQLException, NoteNestException {
        ConsoleUI.banner("UPDATE NOTE");
        int id = InputValidator.readInt(in, "Note ID to update: ", 1, Integer.MAX_VALUE);
        Note note = noteService.getNoteById(id);
        System.out.println();
        System.out.println(note.toDisplayString());
        System.out.println("\n(Leave a field blank to keep its current value.)");

        String newTitle = InputValidator.readLine(in, "New title: ").trim();
        if (newTitle.isEmpty()) newTitle = note.getTitle();

        String newContent = note.getContent();
        if (InputValidator.confirm(in, "Replace the content?")) {
            newContent = InputValidator.readMultiline(in, "New content");
        }
        Integer categoryId = note.getCategoryId();
        if (InputValidator.confirm(in, "Change the category?")) {
            categoryId = pickCategory();
        }
        List<String> tags = note.getTags();
        if (InputValidator.confirm(in, "Change the tags?")) {
            tags = readTags("New tags (comma separated, blank to remove all): ");
        }

        noteService.updateNote(id, newTitle, newContent, categoryId, tags);
        int versions = historyService.getEditHistory(id).size();
        ConsoleUI.success("Note updated. Previous version saved (" + versions + " old version(s) in history).");
    }

    // ================= 12. delete =================

    private void deleteNote() throws SQLException, NoteNestException {
        ConsoleUI.banner("DELETE NOTE");
        int id = InputValidator.readInt(in, "Note ID to delete: ", 1, Integer.MAX_VALUE);
        Note note = noteService.getNoteById(id);
        System.out.println("You are about to delete: " + note.shortLabel());
        System.out.println("Its tag links and edit history will be deleted too.");
        if (InputValidator.confirm(in, "Are you sure?")) {
            noteService.deleteNote(id);
            recentlyViewed.removeIf(n -> n.getId() == id);
            ConsoleUI.success("Note " + id + " deleted.");
        } else {
            ConsoleUI.info("Deletion cancelled.");
        }
    }

    // ================= shared helpers =================

    private List<String> readTags(String prompt) {
        while (true) {
            try {
                return InputValidator.parseTags(InputValidator.readLine(in, prompt));
            } catch (InvalidNoteException e) {
                ConsoleUI.error(e.getMessage());
            }
        }
    }

    /** Shows categories and returns the chosen ID, or null for "no category". */
    private Integer pickCategory() throws SQLException {
        List<Category> categories = categoryService.getAllCategories();
        System.out.println("\nCategories:");
        if (categories.isEmpty()) {
            System.out.println("   (none yet)");
        } else {
            GenericUtils.printAll(categories);
        }
        while (true) {
            String raw = InputValidator.readLine(in, "Category ID, 0 for none, N for a new category: ").trim();
            if (raw.equalsIgnoreCase("n")) {
                String name = InputValidator.readRequired(in, "New category name: ", InputValidator.MAX_CATEGORY);
                try {
                    Category created = categoryService.addCategory(name);
                    ConsoleUI.success("Category added: " + created.toDisplayString());
                    return created.getId();
                } catch (NoteNestException | InvalidNoteException e) {
                    ConsoleUI.error(e.getMessage());
                }
            } else {
                try {
                    int id = Integer.parseInt(raw);
                    if (id == 0) return null;
                    if (categories.stream().anyMatch(c -> c.getId() == id)) return id;
                    ConsoleUI.error("There is no category with ID " + id + ".");
                } catch (NumberFormatException e) {
                    ConsoleUI.error("Enter a category ID, 0 or N.");
                }
            }
        }
    }

    private void printNoteTable(List<Note> notes) {
        if (notes.isEmpty()) {
            ConsoleUI.info("No notes to display.");
            return;
        }
        System.out.printf("%-5s %-26s %-16s %-22s %-5s%n", "ID", "Title", "Category", "Tags", "Views");
        System.out.println(ConsoleUI.line('-'));
        for (Note n : notes) {
            System.out.printf("%-5d %-26s %-16s %-22s %-5d%n",
                    n.getId(),
                    ConsoleUI.truncate(n.getTitle(), 26),
                    ConsoleUI.truncate(n.getCategoryLabel(), 16),
                    ConsoleUI.truncate(n.getTagsText(), 22),
                    n.getViewCount());
        }
    }

    private void printRelated(List<RelatedNote> related) {
        if (related.isEmpty()) {
            ConsoleUI.info("No related notes found (no other note shares a tag).");
            return;
        }
        System.out.printf("%-5s %-28s %-7s %s%n", "ID", "Title", "Shared", "Shared tags");
        System.out.println(ConsoleUI.line('-'));
        for (RelatedNote r : related) {
            System.out.printf("%-5d %-28s %-7d %s%n",
                    r.getNote().getId(),
                    ConsoleUI.truncate(r.getNote().getTitle(), 28),
                    r.getSharedCount(),
                    String.join(", ", r.getSharedTags()));
        }
    }

    private void printTopics(Map<String, Long> topics) {
        if (topics.isEmpty()) {
            ConsoleUI.info("No tags used yet.");
            return;
        }
        topics.forEach((tag, count) ->
                System.out.printf("   %-16s %3d note(s)  %s%n", tag, count, "#".repeat(count.intValue())));
    }
}
