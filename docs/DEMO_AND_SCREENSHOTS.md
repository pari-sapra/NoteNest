# NoteNest – Demo Sequence and Screenshot Checklist (macOS)

> **Important:** no screenshots were taken by the assistant (no graphical terminal/Mac available). The PowerPoint therefore contains
> **real console output copied from the run log** (marked "Captured console output") and **clearly marked boxes "SCREENSHOT S0x – capture on your Mac"**.
> Capture the screenshots yourself with the steps below, save them in `docs/screenshots/` and drop them into the marked boxes
> (right-click the box → *Format Shape → Fill → Picture*, or delete the box and use *Insert → Picture*).

**Screenshot keys on Mac:** `⌘ + Shift + 4` then `Space` then click the Terminal window (saves a PNG on the Desktop). Use a window about 110 columns wide.
**Before you start:** `clear` the terminal, make sure no password is visible, and run from the project folder.

## 0. One-time preparation (before the evaluation)
```bash
cd NoteNest
brew services start mysql
export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"; export PATH="$JAVA_HOME/bin:$PATH"
export NOTENEST_DB_PASSWORD='your-password'        # only if you set a MySQL password; not needed when using db.properties
mvn clean package -DskipTests                       # builds the runnable jar (tests are shown separately in S13)
```
Start the app with: `java -jar target/notenest-1.0.0-jar-with-dependencies.jar`

## 1. Screenshot checklist (13)
| ID | Slide | What to show | Exact steps (type what is in the quotes, press Enter after each) | File name |
|---|---|---|---|---|
| S01 | 12 | Startup + database connection + menu | Start the app. Capture the green "Connected to MySQL. Tables are ready." line and the 16-option menu | `S01_startup.png` |
| S02 | 12 | Dashboard | `1` | `S02_dashboard.png` |
| S03 | 12 | Creating a note | `2` → Title: "Producer Consumer Demo" → Content: "A producer adds work, a consumer takes it." then `END` → Category: `0` → Tags: "java, threads" | `S03_create_note.png` |
| S04 | 12 | Searching notes | `4` → "java" (capture the ranked result list) | `S04_search.png` |
| S05 | 12 | Updating a note | `11` → the new note's ID → New title: "Producer Consumer Demo v2" → "n" for content, category, tags | `S05_update.png` |
| S06 | 12 | Edit history | `8` → the same ID (shows the previous title) | `S06_edit_history.png` |
| S07 | 11 | CSV export | `13` → press Enter for the default file name | `S07_csv_export.png` |
| S08 | 11 | CSV import (valid + rejected rows) | `14` → `samples/import_sample.csv` (capture the import report with line numbers). Then run `14` again with the same file to show "0 imported" | `S08_csv_import.png` |
| S09 | 8–9 | Producer-consumer processing | `9` → `2` – capture while the progress bar is running (the "produced so far" number runs ahead of the processed count) | `S09_backup_progress.png` |
| S10 | 9 | Thread coordination and completion | Same run: capture the end showing "Thread state before start : NEW" … "Thread state after finish : TERMINATED" and "Backup complete" | `S10_thread_complete.png` |
| S11 | 10 | Stream-based reports | `10` (capture the "Stream report" sections) | `S11_stream_reports.png` |
| S12 | 11 | File export, backup, byte vs char | `9` → `1` → note ID `1` → Enter → "n"; then `9` → `3` (file demo). In another Terminal tab run `ls exports` and capture the file list | `S12_file_export_backup.png` |
| S13 | 13 | Test execution | In the project folder run `mvn clean test` and capture the final lines "Tests run: 81, Failures: 0, Errors: 0, Skipped: 0" and "BUILD SUCCESS" (if you see `Skipped: 12`, MySQL was not reachable – fix and rerun) | `S13_mvn_test.png` |
Extra (optional): S14 quick note – `15` → `2` → `samples/quick_note_sample.txt` → `y`; S15 malformed quick note – `15` → `1` → type `NOTE "Broken` then `CONTENT "x"` then `END`.

## 2. Demonstration sequence for Rahul Sir (about 12 minutes)
| Min | Do | Say |
|---|---|---|
| 0–1 | Start the app (S01) | "Console app, 4 layers, MySQL through JDBC. Credentials are outside the code." |
| 1–2 | `1` dashboard, `3` view all, open note 1 | "These notes live in MySQL; here is the dashboard computed with streams." |
| 2–3 | `2` create a note, `4` search it | "Prepared statements and a transaction; search is a stream filter, sorted by relevance." |
| 3–4 | `11` update, `8` history | "Update and history are one transaction, so an edit cannot lose the old version." |
| 4–7 | `9` → `2` backup (S09/S10) | "Producer puts notes into a bounded queue of 3; the consumer takes them. When it is full the producer waits; when empty the consumer waits. `wait()` and `notifyAll()` coordinate them; the progress bar is also driven by `wait/notifyAll`." Show `NoteExportQueue.take` on screen. |
| 7–9 | `13` CSV export, open the CSV, then `14` import `samples/import_sample.csv` | "Commas, quotes and multi-line text are handled. Bad rows are rejected with line numbers. The import runs in one transaction; the second import adds nothing." |
| 9–10 | `15` → `2` → `samples/quick_note_sample.txt` | "StreamTokenizer reads keywords and quoted text; errors report the line." |
| 10–11 | `9` → `3` file demo; `10` reports | "Bytes vs characters; stream pipeline: filter, map, sorted, distinct, limit, skip." |
| 11–12 | Show `mvn clean test` result (S13) and `docs/JAVA_CONCEPTS_MAP.md` | "81 tests; the concept map links each topic to a class and method." |

**Reset between rehearsals (optional):** your notes are never deleted by import. To start from a clean demo database, use a *separate* database:
`export NOTENEST_DB_URL='jdbc:mysql://localhost:3306/notenest_demo?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'`
(then the app creates and fills `notenest_demo`; your real `notenest_db` stays untouched).

## 3. If something goes wrong
| Symptom | Fix |
|---|---|
| "Could not connect to the database" | `brew services list` (mysql must be *started*); check password in `db.properties` |
| `mvn test` shows `Skipped: 12` | MySQL not reachable or wrong password in `NOTENEST_DB_PASSWORD`; the 69 other tests still ran |
| "File not found: samples/…" | start the app from the project folder (where `samples/` is) |
| Garbled ₹ or é | Terminal → Settings → Profiles → Text encoding: UTF-8 |
