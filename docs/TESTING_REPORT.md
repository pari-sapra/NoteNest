# NoteNest – Testing Report (PE-2)

Team Code Titans · G13-PID-10

> **Honesty statement.** Everything marked *executed* below was actually run and its output is saved in
> `docs/evidence/`. Anything not run is listed under "Not executed". Nothing here is estimated or invented.

## 1. Summary
| Item | Result |
|---|---|
| Compilation (JDK 21 with `--release 17`, plain `javac`) | **Success** – 0 errors (main + test sources) |
| Total JUnit 5 tests | **81** (69 without a database + 12 MySQL integration) |
| Executed with local MySQL 8.0.46 (JUnit Platform Console 1.9.1) | **81 passed, 0 failed, 0 skipped, 0 aborted** |
| Executed with **no** database reachable | 69 passed, 12 integration tests **skipped** (aborted by `Assumptions`), 0 failed |
| Real application run (`Main` with scripted input, local MySQL) | Ran to the normal "Goodbye" exit – log in `docs/evidence/app_session_run1.txt` |
| `mvn test` / `mvn package` | **NOT executed** (see §3) |
| MySQL Connector/J 8.4.0 at runtime | **NOT executed** (see §3) |

## 2. Test environment (actual)
| Item | Value |
|---|---|
| OS / sandbox | Ubuntu 24.04 container (not macOS) |
| Java | OpenJDK 21 compiling with `--release 17` (Java 17 language level and API) |
| Database | MySQL Server 8.0.46 (Ubuntu package), test database `notenest_test`, app run database `notenest_app` |
| JDBC driver used in tests | **MariaDB Connector/J 2.7.6** (`libmariadb-java`), URL `jdbc:mariadb://127.0.0.1:3306/…` |
| Test launcher | `junit-platform-console-standalone` 1.9.1 (Ubuntu package) – **not** Maven Surefire |

## 3. Not executed / driver distinction (important)
* **Maven build:** `mvn -o test` was attempted and failed only because Maven Central is unreachable from the sandbox
  (`docs/evidence/maven_offline_attempt.txt`). `mvn -o validate` succeeds, so the POM itself is well-formed.
  **Please run `mvn clean test` on your Mac** – this is the one verification step still open.
* **Connector/J vs MariaDB driver:** `pom.xml` declares `com.mysql:mysql-connector-j:8.4.0`. It could not be downloaded here,
  so the database tests ran through the **MariaDB JDBC driver** against a real **MySQL** server. The SQL, schema, transactions
  and rollback were therefore genuinely tested on MySQL 8, but the Connector/J 8.4.0 driver and your `jdbc:mysql://` URL were **not** exercised.
* **Screenshots:** none were captured automatically (no graphical environment). See `DEMO_AND_SCREENSHOTS.md`.
* Tests were run from the project root (some read `samples/import_sample.csv`).

## 4. All test cases (expected vs actual)
Expected result = what the test asserts (named by the test method). Actual = result in `docs/evidence/junit_final_run_with_mysql.txt`.


### InputValidatorTest – PE-1 (kept) – Pure unit (4 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 1 | `parseTagsBlankGivesEmptyList` | Parse tags blank gives empty list. | PASS |
| 2 | `emptyTitleOrContentIsRejected` | Empty title or content is rejected. | PASS |
| 3 | `invalidTagIsRejected` | Invalid tag is rejected. | PASS |
| 4 | `parseTagsRemovesDuplicatesAndNormalises` | Parse tags removes duplicates and normalises. | PASS |

### SearchServiceTest – PE-1 (kept) – Pure unit (2 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 5 | `searchIsCaseInsensitiveAcrossTitleTagAndCategory` | Search is case insensitive across title tag and category. | PASS |
| 6 | `relatedNotesAreRankedAndExcludeCurrentNote` | Related notes are ranked and exclude current note. | PASS |

### NoteExportQueueTest – PE-2 Lect. 15–16 – Pure unit (threads) (9 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 7 | `closeWakesWaitingConsumerAndTakeReturnsNull` | Close wakes waiting consumer and take returns null. | PASS |
| 8 | `consumerWaitsOnEmptyQueueUntilProducerPuts` | Consumer waits on empty queue until producer puts. | PASS |
| 9 | `itemsComeOutInFifoOrder` | Items come out in fifo order. | PASS |
| 10 | `producerWaitsOnFullQueueUntilConsumerTakes` | Producer waits on full queue until consumer takes. | PASS |
| 11 | `interruptedWaitingConsumerStopsAndKeepsInterruptFlag` | Interrupted waiting consumer stops and keeps interrupt flag. | PASS |
| 12 | `invalidCapacityIsRejected` | Invalid capacity is rejected. | PASS |
| 13 | `putAfterCloseIsRejected` | Put after close is rejected. | PASS |
| 14 | `manyProducersAndConsumersLoseNothing` | Many producers and consumers lose nothing. | PASS |
| 15 | `closedQueueStillDeliversRemainingItemsBeforeNull` | Closed queue still delivers remaining items before null. | PASS |

### BackupPipelineTest – PE-2 Lect. 15–16, 25 – Unit (threads + temp files) (6 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 16 | `failureToCreateFolderDoesNotHang` | Failure to create folder does not hang. | PASS |
| 17 | `emptyListFinishesImmediately` | Empty list finishes immediately. | PASS |
| 18 | `allNotesAreExportedAndThreadsTerminate` | All notes are exported and threads terminate. | PASS |
| 19 | `mainThreadCanFollowProgressWithWaitNotify` | Main thread can follow progress with wait notify. | PASS |
| 20 | `cancelByInterruptStopsAllThreadsAndMarksFinished` | Cancel by interrupt stops all threads and marks finished. | PASS |
| 21 | `oneBadNoteIsCountedAsFailureAndOthersContinue` | One bad note is counted as failure and others continue. | PASS |

### CsvServiceTest – PE-2 Lect. 26–27 – Pure unit (17 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 22 | `windowsLineEndingsBomAndBlankLinesAreHandled` | Windows line endings BOM and blank lines are handled. | PASS |
| 23 | `missingRequiredHeaderThrowsInvalidNoteException` | Missing required header throws invalid note exception. | PASS |
| 24 | `lastRowWithoutTrailingNewlineIsRead` | Last row without trailing newline is read. | PASS |
| 25 | `boundaryTitleLength` | Boundary title length. | PASS |
| 26 | `exportQuotesCommasQuotesAndLineBreaks` | Export quotes commas quotes and line breaks. | PASS |
| 27 | `plainFieldsAreNotQuoted` | Plain fields are not quoted. | PASS |
| 28 | `roundTripKeepsEveryTrickyCharacter` | Round trip keeps every tricky character. | PASS |
| 29 | `sqlLookingTextIsJustTextAtParseLevel` | Sql looking text is just text at parse level. | PASS |
| 30 | `exportToFileWritesUtf8AndCreatesFolders` | Export to file writes UTF-8 and creates folders. | PASS |
| 31 | `columnOrderAndOptionalColumnsAreFlexible` | Column order and optional columns are flexible. | PASS |
| 32 | `strayQuoteInsideUnquotedFieldIsRejected` | Stray quote inside unquoted field is rejected. | PASS |
| 33 | `multilineQuotedFieldKeepsLineBreaksAndReportsCorrectLaterLineNumbers` | Multiline quoted field keeps line breaks and reports correct later line numbers. | PASS |
| 34 | `unterminatedQuoteRejectsThatRowOnly` | Unterminated quote rejects that row only. | PASS |
| 35 | `sampleFileFromProjectBehavesAsDocumented` | Sample file from project behaves as documented. | PASS |
| 36 | `importReadsCategoryAndTagsAndIgnoresIdColumn` | Import reads category and tags and ignores id column. | PASS |
| 37 | `invalidRowsAreReportedNotThrown` | Invalid rows are reported not thrown. | PASS |
| 38 | `headerOnlyFileGivesZeroRows` | Header only file gives zero rows. | PASS |

### QuickNoteParserTest – PE-2 Lect. 25 – Pure unit (17 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 39 | `unknownKeywordAndStrayCharactersAreRejected` | Unknown keyword and stray characters are rejected. | PASS |
| 40 | `missingContentIsReportedWithLineNumber` | Missing content is reported with line number. | PASS |
| 41 | `missingTitleOrNoteKeywordIsReported` | Missing title or note keyword is reported. | PASS |
| 42 | `titleLengthBoundary` | Title length boundary. | PASS |
| 43 | `readerOverloadWorks` | Reader overload works. | PASS |
| 44 | `severalNotesInOneText` | Several notes in one text. | PASS |
| 45 | `escapeSequencesGiveMultilineContent` | Escape sequences give multiline content. | PASS |
| 46 | `emptyTagsAndDuplicateFieldsAreRejected` | Empty tags and duplicate fields are rejected. | PASS |
| 47 | `unquotedValueIsRejected` | Unquoted value is rejected. | PASS |
| 48 | `keywordsAreCaseInsensitiveAndFieldOrderIsFree` | Keywords are case insensitive and field order is free. | PASS |
| 49 | `emptyInputIsRejected` | Empty input is rejected. | PASS |
| 50 | `parsesTheDocumentedFormatIntoANoteObject` | Parses the documented format into anote object. | PASS |
| 51 | `tagsAreNormalisedAndDeduplicated` | Tags are normalised and deduplicated. | PASS |
| 52 | `validationRulesFromInputValidatorApply` | Validation rules from input validator apply. | PASS |
| 53 | `quotedStringsKeepSpacesCommasAndKeywordsInside` | Quoted strings keep spaces commas and keywords inside. | PASS |
| 54 | `missingClosingQuoteIsDetectedWithItsLine` | Missing closing quote is detected with its line. | PASS |
| 55 | `categoryAndTagsAreOptional` | Category and tags are optional. | PASS |

### FileDemoServiceTest – PE-2 Lect. 25 – Unit (temp files) (5 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 56 | `bytesAreMoreThanCharactersBecauseOfUtf8` | Bytes are more than characters because of UTF-8. | PASS |
| 57 | `streamTokenizerCountsWordsAndNumbers` | Stream tokenizer counts words and numbers. | PASS |
| 58 | `runDemoProducesIdenticalByteCopy` | Run demo produces identical byte copy. | PASS |
| 59 | `exportServiceCharacterAndByteStreamsRoundTrip` | Export service character and byte streams round trip. | PASS |
| 60 | `missingFileGivesIOException` | Missing file gives ioexception. | PASS |

### AnalyticsReportTest – PE-2 Lect. 21–23 – Pure unit (4 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 61 | `averageLengthPerCategoryIsGroupedAndSorted` | Average length per category is grouped and sorted. | PASS |
| 62 | `distinctSortedTagsIgnoreCase` | Distinct sorted tags ignore case. | PASS |
| 63 | `longestNotesAreSortedAndLimited` | Longest notes are sorted and limited. | PASS |
| 64 | `titlesInCategoryUsesFilterMapJoining` | Titles in category uses filter map joining. | PASS |

### GenericUtilsTest – PE-2 Lect. 24 – Pure unit (5 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 65 | `upperBoundedWildcardReadsSubtypes` | Upper bounded wildcard reads subtypes. | PASS |
| 66 | `pairHoldsTwoDifferentTypes` | Pair holds two different types. | PASS |
| 67 | `lowerBoundedWildcardWritesIntoSupertypeList` | Lower bounded wildcard writes into supertype list. | PASS |
| 68 | `maxOfUsesBoundedType` | Max of uses bounded type. | PASS |
| 69 | `sortByValueDescKeepsTopNWithTieBreakByKey` | Sort by value desc keeps top nwith tie break by key. | PASS |

### NoteServiceIntegrationTest – PE-2 Lect. 17–20, 26–27 – MySQL integration (12 tests)

| # | Test method | Expected behaviour | Actual |
|---|---|---|---|
| 70 | `exportThenImportRoundTripThroughDatabase` | Export then import round trip through database. | PASS |
| 71 | `quickNoteParserIntegratesWithNoteService` | Quick note parser integrates with note service. | PASS |
| 72 | `createNoteFromDraftReturnsId` | Create note from draft returns id. | PASS |
| 73 | `invalidNoteIsRejectedBeforeAnySql` | Invalid note is rejected before any SQL. | PASS |
| 74 | `sqlInjectionTextIsStoredAsPlainText` | Sql injection text is stored as plain text. | PASS |
| 75 | `failedImportRollsBackEverything` | Failed import rolls back everything. | PASS |
| 76 | `importingTheSameFileTwiceAddsNothingTheSecondTime` | Importing the same file twice adds nothing the second time. | PASS |
| 77 | `successfulImportCreatesCategoriesAndTagsOnceCaseInsensitively` | Successful import creates categories and tags once case insensitively. | PASS |
| 78 | `backupPipelineExportsNotesLoadedFromDatabase` | Backup pipeline exports notes loaded from database. | PASS |
| 79 | `csvImportAddsValidRowsReportsInvalidOnesAndNeverTouchesExistingNotes` | Csv import adds valid rows reports invalid ones and never touches existing notes. | PASS |
| 80 | `createReadUpdateDeleteWithHistory` | Create read update delete with history. | PASS |
| 81 | `deleteOrUpdateMissingNoteThrowsCheckedException` | Delete or update missing note throws checked exception. | PASS |

## 5. Bugs / problems found during development and what was done
| # | Finding | Type | Resolution |
|---|---|---|---|
| 1 | My first draft of `FileDemoServiceTest.streamTokenizerCountsWordsAndNumbers` expected 2 numbers; the demo text contains 250, 3 and 42 = 3 numbers | Mistake in the **test** | Test corrected to 3 (production code unchanged) |
| 2 | `QuickNoteParserTest.keywordsAreCaseInsensitiveAndFieldOrderIsFree` had a leftover line that parsed invalid input and would have thrown | Mistake in the **test** | Line removed |
| 3 | Integration test called `createNote(...)` with a category name where the old overload expects an `Integer` id (compile error) | Mistake in the **test** | Switched to `createNote(Note.draft(...))` |
| 4 | `StreamTokenizer` cannot tell a missing closing quote from a normal one, and a quoted string cannot span real line breaks | Limitation of the Java class | `QuickNoteParser.checkQuotesBalanced` checks every line first; multi-line text uses `\n` |
| 5 | Rows skipped because the note already exists in the database are reported without a line number | Small UX limitation | Documented (the row text is named in the message) |
| 6 | `pom.xml` contained `<n>NoteNest</n>` instead of `<name>`; Maven 3.8.7 accepted it (the tag is ignored) | Typo, **not** a build failure | Changed to `<name>` |
| 7 | The sandbox MySQL server stopped whenever a tool call ended | Environment | Server is started inside the same command that runs the tests |

No defect was found in the PE-1 behaviour (all 13 original options still work in the real run).

## 6. Real application run (options exercised)
Input script: `docs/evidence/app_session_run1_input.txt` · Output: `docs/evidence/app_session_run1.txt`.
| Menu option | What happened (from the log) |
|---|---|
| Startup | "Connected to MySQL. Tables are ready. Demo data was loaded." (empty `notenest_app` database) |
| 1 Dashboard | Counts and frequent topics printed |
| 3 View All Notes → open note 1 | Details shown |
| 4 Search "java" | Matching notes listed |
| 11 Update note 2 | Title changed; new version saved |
| 8 Edit history of note 2 | Previous version listed |
| 9→1 Export one note | `.txt` file written |
| 9→2 Backup all | Producer-consumer run with progress bar; thread state `NEW` before and `TERMINATED` after; all notes saved |
| 9→3 File demo | Character vs byte counts, byte-stream copy identical, StreamTokenizer counts |
| 13 CSV export | `.csv` written |
| 14 CSV import ×2 | 1st run: 5 notes imported, 4 rows rejected with line numbers; 2nd run: 0 imported (duplicates skipped) |
| 15 Quick note from file | 3 notes parsed and saved |
| 15 Quick note, malformed | Error message with line number; nothing saved |
| 10 Frequent topics + stream reports | Reports printed |
| 16 Exit | Clean exit |
Afterwards the database held 18 notes (10 demo + 5 CSV + 3 quick notes). **Not exercised in this scripted run:** options 2, 5, 6, 7 and 12 interactively
(option 2/12 paths are covered by `createReadUpdateDeleteWithHistory`; 5/6/7 use unchanged PE-1 services). Run them yourself with the demo guide.

## 7. Remaining limitations
* `mvn clean test` and Connector/J 8.4.0 still need to be verified on your Mac.
* The producer-consumer pipeline uses one producer and one consumer; the queue itself is tested with several of each.
* The CSV importer identifies duplicates by title + content only; it never updates existing notes.
* Quick-note text cannot contain raw line breaks inside quotes (use `\n`).
* Tests that need MySQL are skipped, not failed, when the database is unreachable – check the test summary for "skipped".
* Single-user console application; no authentication.

## 8. How to reproduce on macOS
```bash
export NOTENEST_DB_PASSWORD='your-mysql-password'   # integration tests use database notenest_test only
mvn clean test
```
Expected: `Tests run: 81, Failures: 0, Errors: 0, Skipped: 0`. If MySQL is down you will see `Skipped: 12`.
Please paste your own result into the table below after running it.

| Date | Machine | Command | Result (fill in) |
|---|---|---|---|
| | Mac | `mvn clean test` | |
