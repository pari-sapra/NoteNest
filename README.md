# NoteNest – Personal Knowledge Base & Smart Notes

A Java 17 **console application** that stores notes in **MySQL** through **JDBC**. Notes have categories and
tags; you can search, find related notes, see edit history, export to `.txt` and **CSV**, import from CSV,
add notes with a **StreamTokenizer quick-note parser**, and back up every note with a
**producer-consumer thread pipeline**.

| | |
|---|---|
| **Team ID** | G13-PID-10 |
| **Team Name** | Code Titans |
| **Submitted To** | Rahul Sir |
| **University / Course** | Chitkara University, Punjab – Programming in Java (25CSE0202) |
| **Stage** | PE-1 (core app) + **PE-2 final project** (this version) |

## Team Members
| Name | Roll No. | Role |
|---|---|---|
| Pari Sapra | 2510990705 | Team Leader |
| Vidanshi Taneja | 2510990414 | Member |
| Piyush | 2510990054 | Member |
| Nikhil | 2510990179 | Member |

## Problem Statement
Students keep notes in copybooks, phones and files. Notes are hard to search and connect, earlier versions are
lost when text is overwritten, and there is no overview of which topics are studied most.

## Objectives
- Full CRUD on notes with categories and multiple tags (MySQL + JDBC)
- Case-insensitive search, related-note suggestions ranked by shared tags
- Automatic edit history (old versions are never lost)
- Export to `.txt`; **CSV export and validated CSV import** (PE-2)
- **Quick-note parser** built on `StreamTokenizer` (PE-2)
- **Background backup** with a producer-consumer pipeline, `wait()/notifyAll()` and live progress (PE-2)
- Dashboard, frequent topics and stream-based reports

## Menu (all 13 PE-1 features are still there)
| # | Option | # | Option |
|---|---|---|---|
| 1 | Dashboard | 9 | Export Note / Backup All / File demo |
| 2 | Create New Note | 10 | Frequently Used Topics (+ stream reports) |
| 3 | View All Notes | 11 | Update Note |
| 4 | Search Notes | 12 | Delete Note |
| 5 | Manage Categories | **13** | **Export Notes to CSV** (new) |
| 6 | Manage Tags | **14** | **Import Notes from CSV** (new) |
| 7 | Find Related Notes | **15** | **Quick Note (StreamTokenizer parser)** (new) |
| 8 | View Edit History | 16 | Exit (was 13 in PE-1) |

Inside option 9: `1` export one note, `2` backup all notes (producer-consumer, progress bar), `3` file-handling demo.

## Technology Stack
Java 17 · Maven · MySQL 8 · JDBC (`com.mysql:mysql-connector-j:8.4.0`) · JUnit 5.10.2 · Collections · Stream API ·
Generics · File I/O (byte + character streams, `StreamTokenizer`) · Multithreading (`wait/notifyAll`).

## Architecture
```
Console UI        ui/MenuController, Main
     │ calls
Service layer     service/*  (business logic, streams, collections, threads, CSV, parser)
     │ uses
JDBC layer        database/DatabaseConnection, DatabaseInitializer
     │
MySQL             notenest_db
```
More detail and diagrams: [`docs/PROJECT_ARCHITECTURE.md`](docs/PROJECT_ARCHITECTURE.md).

### Package structure
```
src/main/java
├── Main.java                         entry point
├── ui/        MenuController         menu + console I/O
├── model/     Note, Category, Tag, NoteVersion, RelatedNote, CsvImportResult, BaseEntity, Displayable
├── service/   NoteService, CategoryService, TagService, SearchService, HistoryService, AnalyticsService,
│              ExportService, CsvService, QuickNoteParser, FileDemoService,
│              NoteExportQueue, ExportTask, BackupProducer, BackupConsumer, BackupTask, BackupStatus
├── database/  DatabaseConnection, DatabaseInitializer
├── exception/ NoteNestException, NoteNotFoundException, DuplicateEntryException, InvalidNoteException
└── util/      InputValidator, GenericUtils, Pair, ConsoleUI
src/main/resources   schema.sql, sample_data.sql
src/test/java        10 JUnit 5 test classes (81 tests)
sql/notenest_setup.sql       one-shot script for MySQL Workbench
samples/                     import_sample.csv, quick_note_sample.txt
docs/                        architecture, concept map, testing report, viva, demo guide, evidence logs
```

## Database design (unchanged from PE-1)
```
categories    (category_id PK, category_name UNIQUE)
tags          (tag_id PK, tag_name UNIQUE)
notes         (note_id PK, title, content, category_id FK→categories ON DELETE SET NULL,
               created_at, updated_at, view_count)
note_tags     (note_id FK→notes CASCADE, tag_id FK→tags CASCADE, PK(note_id, tag_id))   -- many-to-many
note_versions (version_id PK, note_id FK→notes CASCADE, previous_title, previous_content, edited_at)
```
Deleting a note deletes its tag links and its history. Deleting a category keeps the notes.

---

## Running on macOS (step by step)

### 1. Install the tools (Homebrew)
```bash
brew install openjdk@17 maven mysql
export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"          # add both lines to ~/.zshrc to keep them
java -version && mvn -version               # must show Java 17.x
```

### 2. Start MySQL and (optionally) set a password
```bash
brew services start mysql
mysql -u root                               # Homebrew's root user has no password at first
```
Inside the MySQL prompt (optional, but recommended):
```sql
ALTER USER 'root'@'localhost' IDENTIFIED BY 'choose-your-own-password';
EXIT;
```
The app creates `notenest_db` and its tables by itself on first start and loads demo data **only if the
database is empty**. Your existing notes are never overwritten. (You can also run `sql/notenest_setup.sql`
in MySQL Workbench.)

### 3. Configure credentials (never commit them)
```bash
cp db.properties.example db.properties
open -e db.properties                       # put YOUR password after db.password=
```
`db.properties` is listed in `.gitignore`. Alternative: `export NOTENEST_DB_USER=root NOTENEST_DB_PASSWORD='your-password'`.

### 4. Build, test, run
```bash
cd NoteNest                                 # the folder that contains pom.xml
export NOTENEST_DB_PASSWORD='your-password' # lets the database tests log in (see "Testing")
mvn clean test                              # runs all 81 tests
mvn clean package                           # builds target/notenest-1.0.0-jar-with-dependencies.jar
java -jar target/notenest-1.0.0-jar-with-dependencies.jar
# or: mvn compile exec:java
```
Run from the project root so `db.properties`, `samples/` and `exports/` are found.
IntelliJ: open the folder as a Maven project and run `Main`. VS Code: "Extension Pack for Java", run `Main`.

## Testing
```bash
mvn clean test
```
* **69 tests need no database** (queue, pipeline, CSV, parser, file demo, streams, generics, validation).
* **12 tests are MySQL integration tests** (`NoteServiceIntegrationTest`). They use a **separate database
  `notenest_test`** and refuse to run against any other name, so your real `notenest_db` is never touched.
  They log in as `root` with the password from `NOTENEST_TEST_DB_PASSWORD` or `NOTENEST_DB_PASSWORD`.
  If MySQL is unreachable they are **skipped (not passed)**.
* Full results, per-test table and what was / was not executed: [`docs/TESTING_REPORT.md`](docs/TESTING_REPORT.md).

## CSV import / export (options 13 and 14)
**File format** (UTF-8): `id,title,content,category,tags` – tags separated by `;`. A field containing a comma,
a double quote or a line break is wrapped in `"…"`; a quote inside is doubled (`""`). Multiline content is supported.

**Export (13):** writes every note to `exports/notes_<timestamp>.csv` (or a path you type).

**Import (14):** try `samples/import_sample.csv`. How a row is processed:
1. `CsvService.readRows` splits the file into records (handles quotes and line breaks).
2. `CsvService.toNote` validates each row with the same `InputValidator` rules as the menu
   (title/content not empty, length limits, tag characters). Bad rows go to the report with their **file line number**.
3. Duplicates inside the file, and notes that already exist in the database (same title + content), are skipped.
4. Valid rows become draft `Note` objects; `NoteService.importNotes` inserts **all of them in one JDBC transaction**
   (category found-or-created case-insensitively, tags found-or-created). If anything fails → `rollback()`.
5. Import only **adds** notes. The `id` column is ignored, so an existing note can never be overwritten.

## Quick Note parser (option 15)
```
NOTE "Java Collections"
CATEGORY "Programming"
TAGS "java" "collections"
CONTENT "Collections store and manage groups of objects."
```
`QuickNoteParser.parseAll` uses `java.io.StreamTokenizer`: keywords are word tokens, text in `"…"` is a quoted token.
Inside quotes use `\n` for a new line and `\"` for a quote. CATEGORY and TAGS are optional; several notes may follow
one another. Errors (missing CONTENT, unquoted text, missing closing quote, unknown keyword …) are reported with a line number.
Try `samples/quick_note_sample.txt`.

## Backup and concurrency (option 9 → 2)
```
BackupTask ("BackupThread")
  ├─ starts BackupProducer ──put()──► NoteExportQueue (capacity 3, monitor) ──take()──► BackupConsumer
  └─ joins both, writes backup_summary.txt, byte-stream copies it to exports/latest_backup_summary.txt
Main (menu) thread: BackupStatus.awaitProgress() sleeps in wait() and wakes on notifyAll() → progress bar
```
* `put()` waits (`while` + `wait()`) while the queue is **full**; `take()` waits while it is **empty**.
* Every state change calls `notifyAll()`. When the producer is finished it calls `close()`; the consumer then
  drains the queue and `take()` returns `null` → the consumer ends.
* Interrupt = cancel: `BackupTask` interrupts both workers and joins them, so no thread is left running.
* The producer only reads an already-loaded list; **no JDBC `Connection` is shared between threads**.

## What was verified (honest summary)
* Compiled with JDK 21 `--release 17`; **81/81 JUnit tests passed** against a local MySQL 8.0.46 using the
  **MariaDB JDBC driver** (a sandbox stand-in). The **Connector/J 8.4.0 path and `mvn test` were not executed**
  in the build environment – please run `mvn clean test` on your Mac. Details in `docs/TESTING_REPORT.md`.

## Git Workflow (4 members)
```bash
git init && git add . && git commit -m "Initial project structure" && git branch -M main
git remote add origin https://github.com/<your-username>/NoteNest-Personal-Knowledge-Base.git && git push -u origin main
git checkout -b feature/<your-area>      # each member works on a branch, then opens a Pull Request
```
**Rule:** do not change method signatures in `service/*` without telling everyone.

## Team Responsibilities
| Member | Area | Main files |
|---|---|---|
| Pari Sapra (Leader) | Architecture, Main, menu, integration, review, final testing | `Main`, `ui/MenuController` |
| Vidanshi Taneja | MySQL, JDBC, CRUD, schema | `database/*`, `NoteService`, `schema.sql` |
| Piyush | Categories, tags, search, related notes, topics, Collections/Streams | `CategoryService`, `TagService`, `SearchService`, `AnalyticsService` |
| Nikhil | Edit history, export, exceptions, validation, testing, docs | `HistoryService`, `ExportService`, `exception/*`, `InputValidator`, tests |

## Documentation index
| File | Content |
|---|---|
| `docs/JAVA_CONCEPTS_MAP.md` | every PE-1 and PE-2 concept → class → method |
| `docs/PROJECT_ARCHITECTURE.md` | layers, packages, database, producer-consumer, data flow |
| `docs/TESTING_REPORT.md` | all 81 tests, results, limitations |
| `docs/VIVA_PREPARATION.md` | theory, Q&A and the full code walkthrough |
| `docs/DEMO_AND_SCREENSHOTS.md` | demo sequence and screenshot checklist |
| `docs/PE2_SYLLABUS_COMPLIANCE.md` | Lecture 28–30 requirement checklist |
| `docs/evidence/` | real console/test logs captured during development (sandbox paths appear in them) |
| `presentation/NoteNest_PE2_Final_Presentation.pptx` | editable PE-2 deck (15 slides; screenshot boxes S02–S13 to fill on your Mac) |
| `DELIVERABLES.md` | complete list of deliverables and what was / was not verified |
