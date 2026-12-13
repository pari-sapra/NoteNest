# Java Concepts Map – NoteNest (PE-1 + PE-2)

Every entry points to real code. Format: `Class.method` (or `Class.field`). Use the last column as your viva answer.
Section A = PE-2 syllabus (Lectures 15–30). Section B = PE-1 concepts that are still part of the final application.

## A. PE-2 concepts

### Lectures 15–16 – Inter-thread communication

| PE-2 concept | Java class / file | Method | Actual implementation | How to explain in viva |
|---|---|---|---|---|
| `wait()` | `NoteExportQueue` | `NoteExportQueue.take` | `while (queue.isEmpty() && !closed) { wait(); }` – consumer sleeps when there is no work | "The consumer gives up the lock and sleeps until a producer adds a task; no CPU is wasted." |
| `wait()` (producer side) | `NoteExportQueue` | `NoteExportQueue.put` | `while (queue.size() == capacity && !closed) { wait(); }` – producer sleeps when the queue is full | "The queue holds at most 3 tasks, so a fast producer cannot flood memory." |
| `notifyAll()` | `NoteExportQueue` | `NoteExportQueue.put`, `NoteExportQueue.take`, `NoteExportQueue.close` | called after every state change (item added, item removed, queue closed) | "Producers and consumers wait on the same monitor, so I wake everyone and each re-checks its own condition." |
| `notify()` vs `notifyAll()` | `NoteExportQueue` | – | Only `notifyAll()` is used in the code. `notify()` wakes one arbitrary thread, which could be the wrong kind (a producer instead of a consumer). | "notify wakes one thread, notifyAll wakes all waiting threads. With two kinds of waiters notifyAll is the safe choice." |
| Synchronized monitor methods | `NoteExportQueue` | `NoteExportQueue.size`, `NoteExportQueue.isClosed`, `NoteExportQueue.put`, `NoteExportQueue.take` | all methods that touch `queue` or `closed` are `synchronized` | "Only one thread at a time can be inside a synchronized method of the same object; that object is the monitor." |
| Guarded block (while-loop) | `NoteExportQueue` | `NoteExportQueue.take`, `NoteExportQueue.put` | the condition is re-checked in a `while` after waking up | "Use `while`, not `if`: after waking up the condition may be false again (another thread got there first)." |
| Producer-consumer coordination | `BackupProducer`, `BackupConsumer`, `BackupTask` | `BackupProducer.run`, `BackupConsumer.run`, `BackupTask.run` | producer `put()`s one `ExportTask` per note; consumer `take()`s and writes the `.txt` file | "Producer makes work, consumer does work, the queue is the safe meeting point." |
| Second monitor for progress | `BackupStatus` | `BackupStatus.awaitProgress`, `BackupStatus.recordSuccess`, `BackupStatus.markFinished` | menu thread waits until `processed > lastSeen` or finished; every update calls `notifyAll()` | "The progress bar is driven by wait/notifyAll, not by sleep()." |
| Poison pill alternative: `close()` | `NoteExportQueue` | `NoteExportQueue.close`, `NoteExportQueue.take` | `close()` sets `closed = true`; `take()` returns `null` when closed and empty | "How does the consumer know to stop? The producer closes the queue; after draining it, take() returns null." |
| Interruption handling | `BackupProducer`, `BackupConsumer`, `BackupTask` | `BackupProducer.run`, `BackupConsumer.run`, `BackupTask.run` | `catch (InterruptedException)` → `Thread.currentThread().interrupt()`; `BackupTask` interrupts both workers | "We never swallow an interrupt: we restore the flag and exit cleanly. Interrupt = cancel." |
| Safe termination | `BackupProducer`, `BackupTask` | `BackupProducer.run` (`finally { queue.close(); }`), `BackupTask.joinQuietly`, `BackupTask.run` (`finally { status.markFinished(); }`) | queue is always closed; coordinator always joins workers and marks the status finished | "Even on error or cancel no thread is left blocked forever." |
| `join()` / thread lifecycle | `BackupTask`, `MenuController` | `BackupTask.run`, `MenuController.backupAllNotes` | prints `NEW` before `start()` and `TERMINATED` after finish | "NEW → RUNNABLE → WAITING (inside wait) → TERMINATED." |
| No busy waiting | `NoteExportQueue`, `BackupStatus` | `NoteExportQueue.take`, `BackupStatus.awaitProgress` | threads block in `wait()`; the only `sleep()` is an optional demo delay in `BackupTask.SlowExport` | "sleep() just delays; it is not coordination. wait()/notifyAll() is." |
| No shared JDBC connection | `BackupProducer`, `MenuController` | `MenuController.backupAllNotes` | notes are loaded by the main thread (`NoteService.getAllNotes`); worker threads never open a connection | "A JDBC Connection is not thread-safe, so only the main thread talks to the database." |

### Lectures 17–20 – JDBC and database programming

| PE-2 concept | Java class / file | Method | Actual implementation | How to explain in viva |
|---|---|---|---|---|
| Relational schema, PK, FK | `schema.sql` | – | 5 InnoDB tables, `PRIMARY KEY`, `FOREIGN KEY … ON DELETE CASCADE / SET NULL`, `UNIQUE` | "notes→categories is one-to-many; notes↔tags is many-to-many through note_tags; note_versions is one-to-many." |
| JDBC architecture / driver | `pom.xml`, `DatabaseConnection` | `DatabaseConnection.getConnection` | dependency `com.mysql:mysql-connector-j:8.4.0` is on the classpath; `DriverManager` finds the driver automatically (JDBC 4) | "App → JDBC API → MySQL Connector/J driver → MySQL server." |
| Database URL | `DatabaseConnection` | `DatabaseConnection.loadConfig` | `jdbc:mysql://localhost:3306/notenest_db?…`; user/password from env vars or `db.properties` | "The URL says protocol, host, port and database. Credentials are never in source code." |
| `DriverManager` / `Connection` | `DatabaseConnection` | `DatabaseConnection.getConnection` | `DriverManager.getConnection(url, user, password)`; caller closes it with try-with-resources | "DriverManager is the factory; the Connection is one session with the database." |
| `Statement` | `DatabaseInitializer` | `DatabaseInitializer.runScript`, `DatabaseInitializer.isEmpty` | plain `Statement` only for fixed scripts that contain no user input | "Statement is fine for constant SQL; never for user input." |
| `PreparedStatement` + parameter binding | `NoteService` | `NoteService.insertDraft`, `NoteService.updateNote`, `NoteService.findNote` | `INSERT … VALUES (?, ?, ?)` and `ps.setString/setInt/setNull` | "The SQL text is fixed and the values are sent separately, so input can never change the SQL." |
| `executeQuery()` | `NoteService` | `NoteService.getAllNotes`, `HistoryService.getEditHistory` | returns a `ResultSet` for SELECT | "executeQuery is for SELECT and returns a ResultSet." |
| `executeUpdate()` | `NoteService` | `NoteService.deleteNote`, `NoteService.incrementViewCount` | returns the number of rows changed; `0` rows → `NoteNotFoundException` | "executeUpdate is for INSERT/UPDATE/DELETE and returns a row count." |
| Secure SQL / SQL injection | `NoteService`, `AnalyticsService` | `NoteService.insertDraft`, `AnalyticsService.countRows` | all values bound with `?`; the only concatenated table name is checked against a fixed whitelist `COUNTABLE_TABLES` | "Test `sqlInjectionTextIsStoredAsPlainText` stores `x'); DROP TABLE notes;--` as plain text." |
| `ResultSet` + typed getters | `NoteService` | `NoteService.mapRow` | `getInt`, `getString`, `getTimestamp(...).toLocalDateTime()`, `wasNull()` for the nullable category | "Typed getters convert SQL types to Java types; wasNull tells NULL from 0." |
| Java-object mapping | `NoteService`, `HistoryService`, `TagService` | `NoteService.mapRow`, `HistoryService.getEditHistory`, `TagService.getAllTags` | each row becomes a `Note`, `NoteVersion` or `Tag` | "ORM by hand: one row → one object." |
| CRUD | `NoteService` | `NoteService.createNote`, `NoteService.getNoteById`, `NoteService.updateNote`, `NoteService.deleteNote` | Create / Read / Update / Delete on `notes` | "Menu options 2, 3, 11, 12." |
| Generated keys | `NoteService` | `NoteService.insertDraft` | `Statement.RETURN_GENERATED_KEYS` + `getGeneratedKeys()` | "We need the new note_id to link the tags." |
| Batch update | `TagService` | `TagService.replaceNoteTags` | `addBatch()` / `executeBatch()` on note_tags | "Many inserts in one round trip." |
| Transaction + commit | `NoteService` | `NoteService.importNotes`, `NoteService.updateNote`, `NoteService.createNote` | `setAutoCommit(false)` … `commit()` | "Several SQL statements succeed together or not at all." |
| Rollback | `NoteService` | `NoteService.importNotes` | `catch (SQLException \| RuntimeException e) { con.rollback(); throw e; }` | "Test `failedImportRollsBackEverything`: a bad 2nd note undoes the 1st note and its new category." |
| Resource management | all services | e.g. `NoteService.getAllNotes` | `try (Connection …; PreparedStatement …; ResultSet …)` | "try-with-resources closes in reverse order, even on exceptions." |
| Find-or-create (shared transaction) | `CategoryService` | `CategoryService.findOrCreateCategoryId`, `TagService.findOrCreateTagId` | uses the caller's `Connection`, so it joins the caller's transaction | "Why pass the connection? So the rollback also undoes the created category." |
| Edit history in the same transaction | `NoteService`, `HistoryService` | `NoteService.updateNote`, `HistoryService.saveVersion` | old version saved, then note updated, one commit | "An update can never happen without its history row." |

### Lectures 21–23 – Lambdas and Stream API

| PE-2 concept | Java class / file | Method | Actual implementation | How to explain in viva |
|---|---|---|---|---|
| Lambda syntax | `SearchService` | `SearchService.filterByKeyword`, `SearchService.relevanceScore` | `n -> relevanceScore(n, kw) > 0`, `t -> t.toLowerCase().contains(...)` | "A lambda is an anonymous function: parameters → body." |
| Functional interface | `MenuController` | `MenuController.MenuAction` | own `@FunctionalInterface` with one method `run()` | "One abstract method = functional interface; a lambda or method reference can implement it." |
| Method references | `MenuController`, `AnalyticsService`, `NoteService` | `MenuController.MenuController` (`this::showDashboard` …), `AnalyticsService.titlesInCategory` (`Note::getTitle`), `NoteService.insertDraft` (`InputValidator::normalizeTag`) | menu table maps numbers to `this::method` | "A method reference is a short lambda: `Note::getTitle` = `n -> n.getTitle()`." |
| Stream source / pipeline | `AnalyticsService` | `AnalyticsService.getFrequentTopics` | `getAllNotes().stream().flatMap(...).collect(groupingBy(...))` | "Source → intermediate operations → one terminal operation." |
| `filter()` | `SearchService`, `AnalyticsService` | `SearchService.filterByKeyword`, `AnalyticsService.titlesInCategory` | keeps matching notes | "filter keeps elements for which the predicate is true." |
| `map()` | `AnalyticsService`, `SearchService` | `AnalyticsService.titlesInCategory`, `SearchService.rankRelated` | `Note → title`, `Note → RelatedNote` | "map transforms each element." |
| `sorted()` | `AnalyticsService` | `AnalyticsService.longestNotes`, `SearchService.filterByKeyword` | `Comparator.comparingInt(...).reversed().thenComparing(...)` | "sorted orders the stream; thenComparing breaks ties." |
| `distinct()` | `AnalyticsService` | `AnalyticsService.distinctSortedTags`, `AnalyticsService.countDistinctTagsInUse` | removes duplicate tag names | "distinct uses equals(); each tag is counted once." |
| `limit()` / `skip()` | `AnalyticsService` | `AnalyticsService.getRecentNotes` (both overloads), `AnalyticsService.longestNotes` | `skip(n).limit(m)` = pagination | "skip(10).limit(5) is page 3 of size 5." |
| Lazy evaluation | `AnalyticsService` | `AnalyticsService.getRecentNotes` | nothing runs until the terminal `collect`; `limit` can stop early | "Intermediate operations only describe the work; the terminal operation starts it." |
| Terminal operations | `AnalyticsService`, `SearchService` | `collect`, `count`, `sum`, `anyMatch` in `AnalyticsService.getDashboardStats`, `SearchService.relevanceScore` | `Collectors.toList()`, `joining`, `counting`, `averagingInt` | "A stream can be used once; the terminal operation consumes it." |
| Stream report | `AnalyticsService` | `AnalyticsService.averageContentLengthByCategory`, `AnalyticsService.longestNotes`, `AnalyticsService.distinctSortedTags` | shown by menu option 10 | "Pure functions on a list, so they can be unit tested without a database." |

### Lecture 24 – Generics

| PE-2 concept | Java class / file | Method | Actual implementation | How to explain in viva |
|---|---|---|---|---|
| Generic class | `Pair` | `Pair.getFirst`, `Pair.getSecond` | `class Pair<A, B>` – used for dashboard rows and rejected CSV rows | "One class for any two types, checked at compile time." |
| Diamond operator | `AnalyticsService`, `CsvImportResult` | `AnalyticsService.getDashboardStats`, `CsvImportResult.addRejected` | `new Pair<>("Total notes", n)` | "The compiler infers the type arguments." |
| Generic method | `GenericUtils` | `GenericUtils.sortByValueDesc`, `GenericUtils.maxOf` | `<K extends Comparable<K>, V extends Comparable<V>>` | "The method works for any key/value types that can be compared." |
| Bounded type | `GenericUtils` | `GenericUtils.maxOf` | `<T extends Comparable<? super T>>` | "The bound guarantees compareTo() exists." |
| Upper-bounded wildcard | `GenericUtils` | `GenericUtils.firstN`, `GenericUtils.sum`, `GenericUtils.printAll` | `List<? extends T>`, `Collection<? extends Number>`, `List<? extends Displayable>` | "extends = read from it (producer)." |
| Lower-bounded wildcard | `GenericUtils` | `GenericUtils.copyInto` | `List<? super T> destination` | "super = write into it (consumer): PECS." |
| Type safety | `NoteService`, `CsvImportResult` | `NoteService.importNotes`, `CsvImportResult.getRejected` | `List<Note>`, `List<Pair<Integer,String>>` – no casts | "Wrong types are compile errors, not runtime ClassCastExceptions." |

### Lecture 25 – File handling

| PE-2 concept | Java class / file | Method | Actual implementation | How to explain in viva |
|---|---|---|---|---|
| Character stream write | `ExportService`, `FileDemoService` | `ExportService.exportNoteToTextFile`, `FileDemoService.writeSampleFile` | `FileWriter(file, UTF_8)` inside `BufferedWriter` | "Character streams write text and handle the encoding." |
| Character stream read | `ExportService`, `FileDemoService` | `ExportService.readTextFile`, `FileDemoService.countCharacters` | `FileReader` + `BufferedReader.readLine()` | "One read() = one char." |
| Byte stream copy | `ExportService` | `ExportService.copyFile` | `FileInputStream` → `byte[4096]` → `FileOutputStream` | "Byte streams copy any file exactly as it is." |
| Byte vs character | `FileDemoService` | `FileDemoService.countBytes`, `FileDemoService.countCharacters`, `FileDemoService.runDemo` | the demo text has more bytes than characters (é = 2 bytes, ₹ = 3 bytes in UTF-8) | "Menu 9 → 3 prints both counts." |
| `StreamTokenizer` (feature) | `QuickNoteParser` | `QuickNoteParser.parseAll` | `resetSyntax`, `wordChars`, `quoteChar('"')`, loop on `nextToken()` checking `ttype` / `sval` | "Keywords come as TT_WORD, quoted text as a '\"' token." |
| `StreamTokenizer` (demo) | `FileDemoService` | `FileDemoService.countTokens` | counts `TT_WORD` and `TT_NUMBER` tokens | "Default syntax parses numbers, so it can count words and numbers." |
| Proper closure | all file code | `CsvService.exportToFile`, `ExportService.copyFile` | try-with-resources | "The file is closed even when an exception occurs." |
| Exception handling in I/O | `MenuController`, `BackupConsumer` | `MenuController.runSafely`, `BackupConsumer.run` | `IOException` → friendly message / failure counter | "A bad file never crashes the app." |

### Lectures 26–27 – File handling + collections integration (CSV)

| PE-2 concept | Java class / file | Method | Actual implementation | How to explain in viva |
|---|---|---|---|---|
| CSV export | `CsvService` | `CsvService.exportToFile`, `CsvService.write`, `CsvService.escape` | RFC-4180 quoting, `\r\n` rows, UTF-8, tags joined by `;` | "Fields with commas, quotes or line breaks are wrapped in quotes; quotes are doubled." |
| CSV parser | `CsvService` | `CsvService.readRows` | character-by-character state machine (`inQuotes`), BOM skipped, line numbers kept | "A comma inside quotes is data, not a separator." |
| Validation | `CsvService`, `InputValidator` | `CsvService.toNote`, `InputValidator.validateNote`, `InputValidator.normalizeTag` | same rules as the menu | "One set of rules for every input path." |
| Invalid-row reporting | `CsvImportResult` | `CsvImportResult.addRejected`, `CsvService.parse` | `try { toNote } catch (InvalidNoteException) { addRejected(line, msg) }` | "A bad row is reported, never fatal." |
| Collections | `CsvService` | `CsvService.parse` (`LinkedHashSet seen`), `CsvService.headerIndex` (`HashMap`), `CsvService.importFromFile` (`Set existing`, `ArrayList toInsert`) | duplicates in file, header lookup, database duplicates | "Set = no duplicates; Map = column name → index." |
| Database integration | `CsvService`, `NoteService` | `CsvService.importFromFile`, `NoteService.importNotes` | valid rows → one transaction | "File → validated objects → service layer → JDBC." |
| No overwrite of existing notes | `CsvService`, `Note` | `CsvService.importFromFile`, `Note.draft` | id column ignored; existing title+content skipped | "Import is add-only." |
| Quick-note parser → service | `QuickNoteParser`, `NoteService` | `QuickNoteParser.parseAll`, `NoteService.createNote` | `Note.draft(...)` then insert | "StreamTokenizer text → Note object → database." |

### Lectures 28–30 – Final project (details in `PE2_SYLLABUS_COMPLIANCE.md`)

| PE-2 concept | Java class / file | Method | Actual implementation | How to explain in viva |
|---|---|---|---|---|
| Input validation | `InputValidator` | `InputValidator.validateNote`, `InputValidator.normalizeTag`, `InputValidator.readInt` | length limits, tag pattern, re-prompt loops | "Validate at every entry point." |
| Exception handling | `MenuController`, `exception/*` | `MenuController.runSafely` | checked `NoteNestException` family + unchecked `InvalidNoteException` | "One place turns exceptions into friendly messages." |
| Duplication removal / refactoring | `NoteService`, `CategoryService` | `NoteService.insertDraft` (`createNote(Note)` and CSV import use the same code), `CategoryService.findOrCreateCategoryId` | one insert path for drafts | "Quick note and CSV import share `insertDraft`; menu option 2 keeps the original PE-1 `createNote`, which I did not touch." |
| Testing | `src/test/java` | 10 test classes, 81 tests | JUnit 5, `@TempDir`, `@Timeout`, `Assumptions` | "See TESTING_REPORT.md." |

## B. PE-1 concepts still used

| Concept | Java class / file | Method | Actual implementation | How to explain in viva |
|---|---|---|---|---|
| Classes, objects, constructors, `this` | `Note`, `BaseEntity` | `Note.Note` (two constructors), `Note.draft` | new-note constructor vs loaded-from-DB constructor; `BaseEntity()` uses `this(0)` | "Constructor overloading." |
| `static` | `ConsoleUI`, `InputValidator`, `DatabaseConnection` | `ConsoleUI.line`, `DatabaseConnection.configure` | utility methods and shared config | "No object needed." |
| Inheritance | `BaseEntity` → `Note`, `Category`, `Tag`, `NoteVersion` | `BaseEntity.getId` | common id and equality | "Reuse through extends." |
| Polymorphism | `BaseEntity`, `Displayable` | `BaseEntity.getDisplayName`, `Note.toDisplayString`, `GenericUtils.printAll` | same call, different output | "Overriding resolved at runtime." |
| Abstraction / interfaces | `BaseEntity`, `Displayable` | `Displayable.shortLabel` (default method) | abstract class + interface | "Contract without implementation." |
| Arrays | `MenuController` | `MenuController.MENU` (`String[][]`), `ExportService.copyFile` (`byte[]`) | 2-D menu table; I/O buffer | "Fixed-size menu data." |
| Strings | `SearchService`, `InputValidator`, `ExportService` | `SearchService.relevanceScore`, `InputValidator.normalizeTag`, `ExportService.slugify` | `toLowerCase`, `contains`, regex, `String.join` | "Strings are immutable." |
| `StringBuilder` | `Note`, `ExportService`, `CsvService` | `Note.toDisplayString`, `ExportService.buildText`, `CsvService.readRows` | efficient text building (single thread) | "Builder is not thread-safe, which is fine here." |
| Wrapper classes / autoboxing | `Note`, `NoteService` | `Note.getCategoryId`, `NoteService.mapRow` | `Integer categoryId` – `null` = no category | "int cannot be null, Integer can." |
| Checked vs unchecked exceptions | `exception/*` | `NoteNotFoundException`, `InvalidNoteException` | missing record vs bad user input | "Checked must be handled; unchecked need not." |
| try-catch-finally, multi-catch | `MenuController`, `NoteService` | `MenuController.runSafely`, `NoteService.importNotes` | `SQLException \| RuntimeException` | "Rollback then rethrow." |
| `List` – ArrayList / LinkedList | `NoteService`, `HistoryService` | `NoteService.getAllNotes`, `HistoryService.getEditHistory` | list of notes / versions | "ArrayList = fast access." |
| `Set` – HashSet / LinkedHashSet / TreeSet | `SearchService`, `InputValidator` | `SearchService.rankRelated`, `InputValidator.parseTags` | fast lookup / keep order, drop duplicates / sorted | "Pick the set by need." |
| `Map` – HashMap / LinkedHashMap / TreeMap | `NoteService`, `GenericUtils`, `AnalyticsService` | `NoteService.attachTags`, `GenericUtils.sortByValueDesc`, `AnalyticsService.getNoteCountsByCategory` | id→Note, ordered ranking, alphabetical | "TreeMap keeps keys sorted." |
| `Queue` / `Deque` / `PriorityQueue` | `MenuController`, `AnalyticsService` | `MenuController.rememberViewed`, `AnalyticsService.getMostViewedNotes` | last 5 opened notes; top-N by views | "ArrayDeque as a bounded recent list." |
| Iterator / ListIterator | `MenuController` | `MenuController.viewEditHistory` | `nextIndex()` numbers the versions | "ListIterator knows its position." |
| Comparable / Comparator | `Note`, `SearchService` | `Note.compareTo`, `SearchService.rankRelated` | natural order = newest first | "compareTo defines the default order." |
| Threads: Runnable, start, sleep | `BackupTask`, `MenuController` | `BackupTask.run`, `MenuController.backupAllNotes` | background thread (now with producer-consumer) | "Runnable is the task; Thread runs it." |
| Synchronization | `BackupStatus` | `BackupStatus.recordSuccess`, `BackupStatus.getProcessed` | synchronized counters | "Prevents lost updates." |
| Configuration outside source | `DatabaseConnection`, `.gitignore` | `DatabaseConnection.loadConfig` | env vars → `db.properties` → defaults | "Passwords never reach GitHub." |
