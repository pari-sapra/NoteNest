# NoteNest PE-2 – Deliverables (Team Code Titans · G13-PID-10)

| # | Deliverable | Location in the ZIP |
|---|---|---|
| 1 | Complete Maven project (Java 17, MySQL Connector/J 8.4.0, JUnit 5.10.2) | `pom.xml`, `src/main/java` (36 classes), `src/main/resources`, `src/test/java` (10 classes, 81 tests) |
| 2 | SQL scripts and configuration example | `sql/notenest_setup.sql`, `src/main/resources/schema.sql`, `sample_data.sql`, `db.properties.example`, `.gitignore` |
| 3 | Sample input files | `samples/import_sample.csv`, `samples/quick_note_sample.txt` |
| 4 | README with macOS instructions | `README.md` |
| 5 | Concept map (PE-1 + PE-2, every row → class → method) | `docs/JAVA_CONCEPTS_MAP.md` |
| 6 | Architecture, data flow, DB, JDBC, producer-consumer | `docs/PROJECT_ARCHITECTURE.md` |
| 7 | Lecture 28–30 compliance checklist | `docs/PE2_SYLLABUS_COMPLIANCE.md` |
| 8 | Testing report (all 81 tests, limitations) | `docs/TESTING_REPORT.md` |
| 9 | Viva preparation + full code walkthrough | `docs/VIVA_PREPARATION.md` (also supplied as .docx next to the ZIP) |
| 10 | Demo sequence + screenshot checklist | `docs/DEMO_AND_SCREENSHOTS.md`, `docs/screenshots/` (empty – yours to fill) |
| 11 | Editable PowerPoint (15 slides) | `presentation/NoteNest_PE2_Final_Presentation.pptx` |
| 12 | Evidence logs from real runs | `docs/evidence/` |

## Verification status (honest)
| Item | Status |
|---|---|
| `javac --release 17` compile of main + test code | **Executed – success** |
| 81 JUnit tests with MySQL 8.0.46 (MariaDB JDBC driver) | **Executed – 81 passed, 0 failed** |
| Real application run against MySQL | **Executed** (log in `docs/evidence/`) |
| `mvn clean test` / `mvn package` | **NOT executed** (Maven Central unreachable in the build sandbox) – run on your Mac |
| MySQL Connector/J 8.4.0 at runtime | **NOT executed** – declared in `pom.xml`; verify on your Mac |
| Screenshots | **None captured** – boxes S01–S13 in the deck and `DEMO_AND_SCREENSHOTS.md` explain how |
| No password in any file | Checked (`db.properties` is not included) |

## Your remaining steps on the Mac
1. `mvn clean test` (expect 81 tests; `Skipped: 12` means MySQL was not reachable).
2. `mvn clean package`, then run the jar and capture screenshots S01–S13.
3. Paste the screenshots into the marked boxes in the PPTX; fill the result table at the end of `docs/TESTING_REPORT.md`.
