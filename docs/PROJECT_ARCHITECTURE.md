# NoteNest – Project Architecture (PE-2 final)

Team Code Titans · Team ID G13-PID-10 · Chitkara University, Punjab

## 1. System architecture (4 layers)
```
┌────────────────────────────────────────────────────────────────────────────┐
│ CONSOLE UI        Main  →  ui/MenuController (menu table, input, output)   │
│                   util/ConsoleUI, util/InputValidator                      │
├────────────────────────────────────────────────────────────────────────────┤
│ SERVICE LAYER     NoteService  CategoryService  TagService  SearchService  │
│ (business logic)  HistoryService  AnalyticsService  ExportService          │
│                   CsvService  QuickNoteParser  FileDemoService             │
│                   BackupTask → BackupProducer / BackupConsumer             │
│                   NoteExportQueue  BackupStatus  ExportTask                │
├────────────────────────────────────────────────────────────────────────────┤
│ JDBC LAYER        database/DatabaseConnection, DatabaseInitializer         │
├────────────────────────────────────────────────────────────────────────────┤
│ MySQL 8           notenest_db  (categories, tags, notes, note_tags,        │
│                                 note_versions)                             │
└────────────────────────────────────────────────────────────────────────────┘
 MODEL (used by all layers): Note, Category, Tag, NoteVersion, RelatedNote, CsvImportResult
 FILES: exports/*.txt, exports/*.csv, exports/backup_<time>/…   EXCEPTIONS: exception/*
```
Rule: the UI never talks to JDBC directly; services never print to the console (except `MenuController`).

## 2. Package responsibilities
| Package | Responsibility |
|---|---|
| `ui` | Menu table (`Map<Integer, MenuAction>` of method references), reading input, printing results, one central error handler `runSafely`. |
| `service` | All business rules: CRUD, search, analytics, export, CSV, quick-note parsing, background backup. |
| `database` | Opens JDBC connections; creates the schema on first start; loads demo data only into an empty database. |
| `model` | Plain data classes mapped from table rows; `Note.draft` makes a not-yet-saved note whose category is a name. |
| `exception` | `NoteNestException` (checked) with `NoteNotFoundException`, `DuplicateEntryException`; `InvalidNoteException` (unchecked) for bad input. |
| `util` | `InputValidator` (all validation), `GenericUtils` + `Pair` (generics), `ConsoleUI` (formatting). |

## 3. Key class relationships
```
MenuController ──uses──► NoteService, CategoryService, TagService, SearchService, HistoryService,
                         AnalyticsService, ExportService, CsvService, QuickNoteParser, BackupTask
NoteService ──► DatabaseConnection, CategoryService.findOrCreateCategoryId, TagService.replaceNoteTags,
                HistoryService.saveVersion
CsvService ──► InputValidator, NoteService.importNotes, CsvImportResult
QuickNoteParser ──► InputValidator, Note.draft          (returns Note objects; MenuController saves them)
BackupTask ──creates──► NoteExportQueue ◄──put── BackupProducer
                                         ──take──► BackupConsumer ──► ExportService
BackupProducer, BackupConsumer, MenuController ──share──► BackupStatus
Note, Category, Tag, NoteVersion ──extend──► BaseEntity ; Note, Category, Tag ──implement──► Displayable
```

## 4. Database architecture (unchanged since PE-1)
```
 categories ─┐ 1
             └────< notes >────────────< note_versions     (ON DELETE CASCADE)
   (SET NULL on delete)  │ N
                         └──< note_tags >── tags            (many-to-many, CASCADE both sides)
```
| Table | Key columns | Relationship |
|---|---|---|
| `categories` | `category_id` PK, `category_name` UNIQUE | 1 category → many notes (`notes.category_id`, `ON DELETE SET NULL`) |
| `tags` | `tag_id` PK, `tag_name` UNIQUE | many-to-many with notes |
| `notes` | `note_id` PK, `title`, `content`, `category_id` FK, `created_at`, `updated_at`, `view_count` | |
| `note_tags` | PK(`note_id`,`tag_id`), both FK `CASCADE` | link table |
| `note_versions` | `version_id` PK, `note_id` FK `CASCADE`, `previous_title`, `previous_content`, `edited_at` | 1 note → many old versions |

## 5. JDBC workflow
```
Service method
  → DatabaseConnection.getConnection()      DriverManager + URL + user + password (from env / db.properties)
  → con.prepareStatement("… ? …")           SQL text fixed
  → ps.setString / setInt / setNull         parameter binding
  → ps.executeQuery()  → ResultSet → mapRow → Note object      (SELECT)
    ps.executeUpdate() → rows changed                           (INSERT / UPDATE / DELETE)
  → try-with-resources closes ResultSet, PreparedStatement, Connection
Transactions (createNote, updateNote, importNotes):
  setAutoCommit(false) → several statements → commit()   |   on error → rollback() → rethrow
```

## 6. Producer-consumer architecture
```
 main (menu) thread                BackupThread (BackupTask.run)
 ─────────────────                 ───────────────────────────────────────────────────
 NoteService.getAllNotes()  ─────► new BackupTask(notes, folder, …).start
 awaitProgress() ─ wait() ◄─┐      ├─ starts BackupProducer ──put(task)──┐
 prints progress bar        │      │                                     ▼
                            │      │            NoteExportQueue  (capacity 3, synchronized monitor)
        notifyAll() ────────┘      │              put : while FULL  → wait();  then add; notifyAll()
 BackupStatus (2nd monitor) ◄──────┤              take: while EMPTY → wait();  then remove; notifyAll()
   recordSuccess / recordFailure   │              close(): closed=true; notifyAll()
                                   │                                     │
                                   └─ starts BackupConsumer ◄──take(task)┘ → ExportService.exportNoteToTextFile
 BackupTask joins producer and consumer → writes backup_summary.txt → byte-stream copy → markFinished()
```
Termination: producer's `finally { queue.close(); }` → consumer drains the queue and `take()` returns `null` → both threads end.
Cancel: interrupt the coordinator → it interrupts both workers (they leave `wait()` with `InterruptedException`) and joins them.
Safety: only the main thread uses JDBC; workers receive an in-memory `List<Note>`.

## 7. Data flow – main scenarios
**Create note (option 2):** `MenuController.createNote` → `InputValidator` → `NoteService.createNote` → transaction: INSERT `notes` → `TagService.replaceNoteTags` (tags found-or-created) → commit → ID returned.

**Update note (option 11):** `NoteService.updateNote` → transaction: INSERT old title/content into `note_versions` → UPDATE `notes` → replace `note_tags` → commit. Option 8 reads `note_versions`.

**CSV import (option 14):**
```
file ─► CsvService.readRows (state machine) ─► rows (line numbers)
     ─► CsvService.toNote + InputValidator ─► valid Note drafts | rejected (line, reason)
     ─► skip duplicates (in file, in database)
     ─► NoteService.importNotes (ONE transaction, rollback on failure) ─► CsvImportResult report
```
**CSV export (option 13):** `NoteService.getAllNotes` → `CsvService.write` (quote/escape) → UTF-8 file.

**Quick note (option 15):** text/file → `QuickNoteParser.parseAll` (StreamTokenizer) → `Note` drafts → preview → `NoteService.importNotes`.

## 8. File-processing workflow
| Feature | Streams used | Class.method |
|---|---|---|
| Export one note | `FileWriter` (character) | `ExportService.exportNoteToTextFile` |
| Read an exported file | `FileReader` + `BufferedReader` | `ExportService.readTextFile` |
| Copy a file / latest backup summary | `FileInputStream` + `FileOutputStream` (bytes) | `ExportService.copyFile` |
| CSV export / import | `Files.newBufferedWriter` / `newBufferedReader` (UTF-8) | `CsvService.exportToFile`, `CsvService.importFromFile` |
| Quick-note parsing | `StreamTokenizer` over a `StringReader` | `QuickNoteParser.parseAll` |
| File demo | all of the above + `StreamTokenizer` counting | `FileDemoService.runDemo` |
All use try-with-resources; `IOException` is caught and reported without crashing the menu.

## 9. Design decisions
* **Console + MySQL + JDBC** kept from PE-1 (syllabus focus is core Java; no frameworks).
* **One shared insert path** (`NoteService.insertDraft`) for quick notes and CSV import; the original PE-1 `createNote(title, content, categoryId, tags)` used by menu option 2 is unchanged.
* **Import is add-only** so existing data cannot be corrupted; duplicates are skipped.
* **Pure logic is separated from I/O** (`CsvService.parse`, `QuickNoteParser.parseAll`, `AnalyticsService` reports, `NoteExportQueue`) so it is unit-testable without MySQL.
