# NoteNest – Viva Preparation (PE-2)

Team Code Titans · G13-PID-10 · Course: Programming in Java (25CSE0202) · Faculty: Rahul Sir

How to use this file: **Part A** = project questions. **Part B** = one block per Java topic (definition → why → where → example →
project example → likely question). **Part C** = full walkthrough from `Main.java` to the database and back. **Part D** = 12 tricky
questions. Everything points to real code (see `JAVA_CONCEPTS_MAP.md`). Be honest in the viva about what you tested:
81 tests passed with a MySQL 8 server through the MariaDB driver; Maven and Connector/J were verified separately on the Mac.

---
## Part A – Project questions

**Why NoteNest?** Students lose notes in copybooks and files. NoteNest keeps notes in one place with categories, tags, search,
related notes and edit history. It also lets us use every course topic in one real program.

**What problem does it solve?** (1) scattered notes → one MySQL database; (2) hard to organise → categories and tags;
(3) slow to find → case-insensitive search; (4) disconnected topics → related notes by shared tags; (5) lost old text → edit history;
(6) no overview → dashboard and frequent topics. PE-2 adds CSV import/export, a quick-note parser and a threaded backup.

**Why MySQL?** Notes must survive after the program closes, many tables are related (foreign keys), and SQL gives searching and counting.
A text file would not give relationships or transactions.

**Why JDBC?** It is the standard Java API for relational databases and is part of the syllabus. No framework is needed – we see exactly
what happens: connection, SQL, ResultSet, mapping.

**Why a console application?** The syllabus is about core Java, collections, streams, files, threads and JDBC. A console UI keeps the
focus there and keeps the program small enough to explain line by line. A GUI is listed as future scope.

**Explain the architecture.** Four layers: Console UI (`MenuController`) → Service layer (`NoteService`, `CsvService`, …) → JDBC layer
(`DatabaseConnection`) → MySQL. The UI never writes SQL; services never read the keyboard.

**Explain the database relationships.** `categories` 1—N `notes`; `notes` M—N `tags` through `note_tags`; `notes` 1—N `note_versions`.
Deleting a note cascades to its links and versions; deleting a category sets `notes.category_id` to NULL (the notes stay).

**Explain the data flow (example: update).** Menu 11 → `MenuController.updateNote` reads input → `NoteService.updateNote` opens a
transaction → old version saved to `note_versions` → `notes` updated → tags replaced → commit → message printed.

**What is new in PE-2?** Producer-consumer backup (wait/notifyAll), CSV export/import with validation and rollback, StreamTokenizer quick
notes, a file-handling demo, stream reports, and 81 JUnit tests.

**What did you test and how?** See `TESTING_REPORT.md`. Unit tests for queue, threads, CSV, parser, files, streams, generics; integration
tests against a separate `notenest_test` MySQL database (never your real data).

---
## Part B – Java topics

### B1. `wait()`, `notify()`, `notifyAll()` (Lectures 15–16)
1. **Definition:** methods of `Object`. `wait()` makes the current thread release the monitor lock and sleep. `notify()` wakes one waiting thread, `notifyAll()` wakes all. They must be called inside `synchronized` code.
2. **Why:** so a thread can wait for a condition ("queue not empty") without wasting CPU in a loop.
3. **Where:** `NoteExportQueue.put`, `NoteExportQueue.take`, `NoteExportQueue.close`, `BackupStatus.awaitProgress`.
4. **Code:**
```java
public synchronized ExportTask take() throws InterruptedException {
    while (queue.isEmpty() && !closed) { wait(); }
    if (queue.isEmpty()) return null;
    ExportTask task = queue.remove();
    notifyAll();
    return task;
}
```
5. **Project example:** the backup consumer calls `take()`; if the producer has not added a note yet, the consumer sleeps in `wait()` until `put()` calls `notifyAll()`.
6. **Question:** *Why `notifyAll()` and not `notify()`?* **Answer:** Both producers (waiting for space) and consumers (waiting for work) wait on the same queue object. `notify()` might wake the wrong kind of thread and the signal would be lost. `notifyAll()` wakes everyone; each re-checks its own condition in its `while` loop. The code uses only `notifyAll()`.

### B2. Monitor and guarded blocks
1. **Definition:** every Java object has a monitor (lock). `synchronized` lets one thread at a time hold it. A *guarded block* is `while (!condition) wait();`.
2. **Why `while` not `if`:** after waking, the condition may be false again (another thread took the item, or a spurious wakeup). `while` re-checks.
3. **Where:** `NoteExportQueue` (both methods), `BackupStatus.awaitProgress`.
4. **Code:** `while (queue.size() == capacity && !closed) { wait(); }` in `put`.
5. **Example:** capacity 3 – the producer waits when 3 tasks are queued; the real run shows "produced so far" running ahead of "processed" by up to the capacity.
6. **Question:** *What happens if you call `wait()` outside `synchronized`?* **Answer:** `IllegalMonitorStateException`, because the thread does not own the lock.

### B3. Producer-consumer problem
1. **Definition:** one or more threads produce work, others consume it through a shared bounded buffer; the buffer must be safe and must block correctly when full or empty.
2. **Why:** separates "creating work" from "doing work" and avoids busy waiting and data corruption.
3. **Where:** `BackupProducer.run`, `BackupConsumer.run`, `BackupTask.run`, `NoteExportQueue`.
4. **Flow:** `BackupTask` → starts producer and consumer → producer `put()` per note, then `close()` → consumer `take()` until `null` → files written.
5. **Project example:** menu 9 → 2: the producer queues one `ExportTask` per note; the consumer writes `note_<id>_<title>.txt`; the menu thread shows a progress bar.
6. **Question:** *How does the consumer know when to stop?* **Answer:** the producer calls `close()` in a `finally` block; after the queue is drained `take()` returns `null`, and the consumer loop ends.

### B4. Race conditions and synchronization
1. **Definition:** a race condition is when the result depends on the timing of threads. Synchronization makes access to shared data one-at-a-time.
2. **Why:** `count++` is read-modify-write; two threads can lose an update.
3. **Where:** `BackupStatus` (all methods `synchronized`), `NoteExportQueue`.
4. **Test:** `NoteExportQueueTest.manyProducersAndConsumersLoseNothing` – 3 producers × 50 items, 3 consumers → exactly 150 taken, no duplicates.
5. **Question:** *Where is shared state in your project?* **Answer:** the queue contents, its `closed` flag, and the counters in `BackupStatus`. All access goes through synchronized methods.

### B5. Interruption and safe termination
1. **Definition:** `thread.interrupt()` asks a thread to stop; blocking calls such as `wait()` throw `InterruptedException`.
2. **Rule:** catch it, restore the flag with `Thread.currentThread().interrupt()` and finish cleanly.
3. **Where:** `BackupProducer.run`, `BackupConsumer.run`, `BackupTask.run`.
4. **Termination:** `finally { queue.close(); }` in the producer; `BackupTask` joins both workers and `finally { status.markFinished(); }`.
5. **Tests:** `interruptedWaitingConsumerStopsAndKeepsInterruptFlag`, `cancelByInterruptStopsAllThreadsAndMarksFinished`, `failureToCreateFolderDoesNotHang`.
6. **Question:** *Why not just ignore InterruptedException?* **Answer:** that hides the stop request and the thread would keep running or hang.

### B6. JDBC architecture, drivers, URL, DriverManager, Connection (Lectures 17–18)
1. **Definition:** JDBC is the Java API for databases. The application calls the JDBC API; a **driver** (MySQL Connector/J) translates to the MySQL protocol. `DriverManager` creates a `Connection` from a URL.
2. **Why:** the same Java code style works for any database; only driver and URL change.
3. **Where:** `DatabaseConnection.getConnection`, `DatabaseConnection.loadConfig`, dependency `com.mysql:mysql-connector-j:8.4.0` in `pom.xml`.
4. **Code:**
```java
public static Connection getConnection() throws SQLException {
    loadConfig();
    return DriverManager.getConnection(url, user, password);
}
```
5. **Project example:** URL `jdbc:mysql://localhost:3306/notenest_db`; user and password come from environment variables or the git-ignored `db.properties`.
6. **Question:** *Do you need `Class.forName`?* **Answer:** No. Since JDBC 4 the driver registers itself from the jar's service file when it is on the classpath.

### B7. `Statement` vs `PreparedStatement`, `executeQuery()` vs `executeUpdate()` (Lecture 19)
1. **Definition:** `Statement` runs a complete SQL string. `PreparedStatement` has `?` placeholders and bound values. `executeQuery` runs a SELECT and returns a `ResultSet`; `executeUpdate` runs INSERT/UPDATE/DELETE and returns the number of changed rows.
2. **Why Prepared:** prevents SQL injection, handles quotes/special characters, and can be reused.
3. **Where:** `NoteService.insertDraft`, `NoteService.deleteNote`, `NoteService.getAllNotes`; plain `Statement` only in `DatabaseInitializer.runScript` (fixed scripts).
4. **Code:**
```java
String sql = "INSERT INTO notes (title, content, category_id) VALUES (?, ?, ?)";
try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
    ps.setString(1, d.getTitle().trim());
    ps.executeUpdate();
}
```
5. **Project example:** test `sqlInjectionTextIsStoredAsPlainText` stores `x'); DROP TABLE notes;--` as a normal title and the table survives.
6. **Question:** *Where do you still concatenate SQL?* **Answer:** only `AnalyticsService.countRows`, with a table name checked against a fixed whitelist (`COUNTABLE_TABLES`); no user input.

### B8. `ResultSet`, typed getters, object mapping, CRUD (Lecture 20)
1. **Definition:** a `ResultSet` is a cursor over result rows; `next()` moves to the next row; typed getters read columns.
2. **Why:** convert database rows into Java objects.
3. **Where:** `NoteService.mapRow`, `HistoryService.getEditHistory`, CRUD in `NoteService`.
4. **Code:**
```java
int catId = rs.getInt("category_id");
Integer categoryId = rs.wasNull() ? null : Integer.valueOf(catId);
return new Note(rs.getInt("note_id"), rs.getString("title"), ...,
                rs.getTimestamp("created_at").toLocalDateTime(), ...);
```
5. **Project example:** a note without category has `NULL`; `wasNull()` keeps it `null` instead of `0`.
6. **Question:** *CRUD in your project?* **Answer:** Create `createNote`, Read `getAllNotes`/`getNoteById`, Update `updateNote`, Delete `deleteNote`.

### B9. Transactions and rollback
1. **Definition:** a transaction groups statements so they all succeed (`commit`) or all are undone (`rollback`).
2. **Why:** no half-saved data (a note without its history, or half of an imported file).
3. **Where:** `NoteService.importNotes`, `NoteService.updateNote`, `NoteService.createNote`.
4. **Code:**
```java
con.setAutoCommit(false);
try { /* inserts */ con.commit(); }
catch (SQLException | RuntimeException e) { con.rollback(); throw e; }
```
5. **Test:** `failedImportRollsBackEverything` – second draft has a 60-character category name → exception → first note and its new category are gone.
6. **Question:** *Why pass the Connection into `findOrCreateCategoryId`?* **Answer:** so the category insert is part of the same transaction and is rolled back too.

### B10. try-with-resources
1. **Definition:** `try (Resource r = ...) { }` closes every `AutoCloseable` automatically, in reverse order, even if an exception happens.
2. **Where:** every JDBC method (`NoteService.getAllNotes`), file code (`CsvService.exportToFile`, `ExportService.copyFile`).
3. **Question:** *Difference from finally?* **Answer:** shorter, cannot forget to close, and handles exceptions thrown by `close()` as suppressed exceptions.

### B11. Lambda expressions and functional interfaces (Lectures 21–22)
1. **Definition:** a lambda is a short anonymous function `(params) -> body`. A functional interface has exactly one abstract method.
2. **Why:** less code; pass behaviour as data.
3. **Where:** `SearchService.filterByKeyword` (`n -> relevanceScore(n, kw) > 0`), `MenuController.MenuAction` (own `@FunctionalInterface`).
4. **Code:** `private interface MenuAction { void run() throws Exception; }` and `actions.put(13, this::exportCsv);`
5. **Project example:** the menu is a `Map<Integer, MenuAction>`; choosing 14 runs `importCsv` without a long `switch`.
6. **Question:** *Name built-in functional interfaces used.* **Answer:** `Predicate` (filter), `Function` (map), `Comparator` (sorted), `Runnable` (threads).

### B12. Method references
1. **Definition:** `Class::method` – a shorthand for a lambda that only calls one method.
2. **Where:** `AnalyticsService.titlesInCategory` (`Note::getTitle`), `NoteService.insertDraft` (`InputValidator::normalizeTag`), menu actions (`this::exportCsv`).
3. **Question:** *Four kinds?* **Answer:** static (`InputValidator::normalizeTag`), instance of an object (`this::importCsv`), instance of a type (`Note::getTitle`), constructor (`ArrayList::new`).

### B13. Stream API, lazy evaluation, intermediate vs terminal (Lecture 23)
1. **Definition:** a stream is a pipeline over a source. Intermediate operations (`filter`, `map`, `sorted`, `distinct`, `limit`, `skip`) return a new stream; one terminal operation (`collect`, `count`, `forEach`) starts the work.
2. **Lazy:** nothing runs until the terminal operation; `limit` can stop the pipeline early.
3. **Where:** `SearchService.filterByKeyword`, `AnalyticsService.getRecentNotes`, `AnalyticsService.longestNotes`, `AnalyticsService.distinctSortedTags`, `AnalyticsService.getFrequentTopics`.
4. **Code (pagination):**
```java
return noteService.getAllNotes().stream()
        .sorted()            // newest first
        .skip(skip).limit(limit)
        .collect(Collectors.toList());
```
5. **Project example:** menu 10 prints average content length per category (`groupingBy` + `averagingInt`) and the 3 longest notes.
6. **Question:** *Can you reuse a stream?* **Answer:** No, after the terminal operation it is consumed (`IllegalStateException`).

### B14. Generics (Lecture 24)
1. **Definition:** classes and methods with type parameters (`Pair<A,B>`) so one piece of code works for many types with compile-time checking.
2. **Where:** `Pair`, `GenericUtils.maxOf` (`<T extends Comparable<? super T>>`), `GenericUtils.firstN` (`? extends`), `GenericUtils.copyInto` (`? super`), `CsvImportResult.addRejected` (`Pair<Integer,String>`).
3. **Code:** `public static <T> void copyInto(List<? super T> destination, List<? extends T> source)`
4. **Diamond:** `new Pair<>("Total notes", count)` – the compiler infers the types.
5. **Question:** *extends vs super?* **Answer:** PECS – Producer Extends, Consumer Super. Read from `? extends`, write into `? super`.

### B15. Byte streams vs character streams (Lecture 25)
1. **Definition:** byte streams (`FileInputStream`, `FileOutputStream`) read and write raw bytes. Character streams (`FileReader`, `FileWriter`) read and write characters using an encoding.
2. **Where:** bytes – `ExportService.copyFile`, `FileDemoService.countBytes`; characters – `ExportService.exportNoteToTextFile`, `FileDemoService.countCharacters`.
3. **Project example:** menu 9 → 3 writes "Café … ₹" and shows more bytes than characters (é = 2 bytes, ₹ = 3 bytes in UTF-8).
4. **Question:** *When byte stream?* **Answer:** for any file type (images, zip) or exact copies; characters for text.

### B16. `StreamTokenizer` (Lecture 25)
1. **Definition:** `java.io.StreamTokenizer` splits input into tokens: words, numbers, quoted strings. Fields: `ttype` (token type) and `sval` (text).
2. **Where:** `QuickNoteParser.parseAll` (feature), `FileDemoService.countTokens` (demo).
3. **Code:**
```java
st.resetSyntax();
st.wordChars('a','z'); st.wordChars('A','Z');
st.whitespaceChars(0, ' ');
st.quoteChar('"');
int token = st.nextToken();            // TT_WORD -> keyword in st.sval; '"' -> quoted text in st.sval
```
4. **Project example:** `NOTE "Java Collections"` → word `NOTE` then quoted `Java Collections`.
5. **Question:** *Limits you found?* **Answer:** it cannot report an unclosed quote, and a quoted string cannot contain real line breaks, so we check quotes per line first and use `\n` for new lines.

### B17. CSV processing and collections integration (Lectures 26–27)
1. **Definition:** CSV = comma-separated values. A field with commas, quotes or line breaks is quoted; a quote inside is doubled.
2. **Where:** `CsvService.write`, `CsvService.escape`, `CsvService.readRows`, `CsvService.toNote`, `CsvService.importFromFile`.
3. **Code:** `escape` → `"\"" + field.replace("\"", "\"\"") + "\""` when the field contains `,` `"` or a line break.
4. **Collections:** `LinkedHashSet` (duplicates in the file), `HashMap` (header → column index), `Set` of existing keys, `ArrayList` of valid notes.
5. **Project example:** `samples/import_sample.csv` → 5 imported, 4 rejected with line numbers; importing again → 0 imported.
6. **Question:** *Why not `split(",")`?* **Answer:** it breaks on commas inside quotes and on multi-line fields.

### B18. Exception handling
1. **Where:** `exception/*`, `MenuController.runSafely`, `CsvService.parse`, `QuickNoteParser.parseAll`.
2. **Design:** `NoteNestException` (checked) for missing/duplicate records, `InvalidNoteException` (unchecked) for bad input. One central handler shows friendly messages.
3. **Question:** *Checked vs unchecked?* **Answer:** checked exceptions must be caught or declared; unchecked (RuntimeException) need not.

### B19. JUnit testing
1. **Where:** `src/test/java` – 10 classes, 81 tests. Features: `@Test`, `@TempDir`, `@Timeout`, `assertThrows`, `Assumptions` (skip DB tests when MySQL is down).
2. **Example:** `NoteExportQueueTest.consumerWaitsOnEmptyQueueUntilProducerPuts` checks the thread's state is `WAITING`, then `put()` and verifies the item arrives.
3. **Question:** *Why separate test database?* **Answer:** tests delete rows; `notenest_test` protects real notes, and the test refuses any other name.

---
## Part C – Complete project walkthrough (Main → database → back)

**1. Start** – `Main.main` prints the welcome banner, then calls `DatabaseInitializer.initialize()`.
  * `DatabaseConnection.getConnection()` opens a connection (URL + user + password from env or `db.properties`).
  * `schema.sql` is run (tables created if missing). If the `notes` table is empty, `sample_data.sql` is loaded.
  * Message: "Connected to MySQL. Tables are ready." If it fails, the user sees a clear hint and the program ends.

**2. Menu loop** – `new MenuController(scanner).start()`. The constructor creates all services and fills `actions` (`Map<Integer, MenuAction>`).
  `start()` prints the menu, reads a number with `InputValidator.readInt`, and calls `runSafely(actions.get(choice))`.
  `runSafely` catches every exception type and prints a friendly message, so the loop never crashes.

**3. Example A – create a note (option 2)** `MenuController.createNote` → reads title/content/category/tags →
  `NoteService.createNote` → `InputValidator.validateNote` → open connection, `setAutoCommit(false)` → `INSERT INTO notes … (?,?,?)`
  → `getGeneratedKeys()` gives the new ID → `TagService.replaceNoteTags` inserts tags (batch) → `commit()` → ID printed.

**4. Example B – update (option 11) and history (option 8)** `NoteService.updateNote` → in one transaction `HistoryService.saveVersion`
  stores the old title/content in `note_versions`, then `UPDATE notes`, then tags are replaced → commit. Option 8 → `HistoryService.getEditHistory`
  → `SELECT` → `ResultSet` → `NoteVersion` objects → printed with a `ListIterator`.

**5. Example C – search (option 4)** `SearchService.searchByKeyword` → `NoteService.getAllNotes` (SELECT + tags attached) → `filterByKeyword`
  stream: `filter` (relevance > 0) → `sorted` (best match first) → `collect`.

**6. Example D – backup (option 9 → 2)**
  1. `MenuController.backupAllNotes` loads all notes (main thread only, so JDBC stays single-threaded).
  2. Creates `BackupStatus` and a `Thread("BackupThread")` with `BackupTask`; prints state `NEW`; `start()`.
  3. `BackupTask.run` creates `NoteExportQueue(3)`, starts `BackupProducer` and `BackupConsumer`, then `join()`s both.
  4. Producer: `queue.put(task)` per note (waits if full); in `finally` `queue.close()`.
  5. Consumer: `queue.take()` (waits if empty) → `ExportService.exportNoteToTextFile` → `status.recordSuccess` → `notifyAll()`.
  6. Main thread: `status.awaitProgress(seen)` sleeps in `wait()`, wakes on `notifyAll()`, prints `[####------] 4/10`.
  7. When both workers end: `backup_summary.txt` written, copied with byte streams to `exports/latest_backup_summary.txt`, `markFinished()`.
  8. Main prints state `TERMINATED` and the final message.

**7. Example E – CSV export (13)** `NoteService.getAllNotes` → `CsvService.exportToFile` → `write` (header + one escaped row per note) → UTF-8 file.

**8. Example F – CSV import (14)** `MenuController.importCsv` → `CsvService.importFromFile`:
  `readRows` (state machine) → `parse` (header check, `toNote` validation per row, duplicate check with `LinkedHashSet`) →
  database duplicates removed (`Set` of title+content keys) → `NoteService.importNotes` (one transaction, category/tag find-or-create, rollback on failure)
  → `CsvImportResult` printed: rows read, imported, rejected with line numbers.

**9. Example G – quick note (15)** `MenuController.quickNote` → text or file → `QuickNoteParser.parseAll` (per-line quote check, `StreamTokenizer` loop,
  `Draft.build` validates with `InputValidator`) → preview → confirm → `NoteService.importNotes`.

**10. Back to the user** – every service returns objects or counts; `MenuController` prints them with `ConsoleUI`. Exit (16) ends the loop;
  `try (Scanner …)` in `Main` closes the input.

---
## Part D – 12 tricky questions
1. **Can two threads call `take()` at the same time?** Only one at a time: it is `synchronized`; the other blocks until the lock is free or sleeps in `wait()`.
2. **What if the producer crashes?** Its `finally` still calls `close()`, so the consumer finishes instead of waiting forever.
3. **Does `wait()` keep the lock?** No, it releases it; on waking the thread must re-acquire it.
4. **Is `sleep()` used for coordination?** No. The only `sleep` is an optional slow-down in `BackupTask.SlowExport` for a visible demo.
5. **Why not share the JDBC connection with threads?** `Connection` is not thread-safe; workers only receive in-memory notes.
6. **What stops SQL injection?** Bound parameters (`?`), plus the table-name whitelist in `AnalyticsService.countRows`.
7. **What if the CSV has a bad row?** It is rejected and reported with its line number; other rows continue.
8. **Can CSV import overwrite my notes?** No. It only inserts; the `id` column is ignored; duplicates are skipped.
9. **What if the import fails halfway?** `rollback()` – nothing from that import is stored.
10. **Why is `Note.draft` needed?** CSV and quick notes know the category *name*, not its ID; `insertDraft` resolves or creates it.
11. **Which tests need MySQL?** Only the 12 in `NoteServiceIntegrationTest`; the other 69 run anywhere.
12. **What did you not verify?** In the build sandbox Maven and Connector/J 8.4.0 could not run; the database tests used the MariaDB driver against MySQL 8. Verify with `mvn clean test` on the Mac.
