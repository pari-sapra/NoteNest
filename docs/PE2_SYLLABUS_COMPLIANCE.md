# PE-2 Final Project – Lectures 28–30 Compliance

## Lecture 28 – Planning and working prototype
| Requirement | Where it is shown |
|---|---|
| Problem definition | README "Problem Statement"; slide 2 of the PE-2 deck |
| Use cases | Create / view / search / update / delete notes; organise with categories and tags; find related notes; view history; export (txt, CSV); import CSV; quick note; backup; dashboard and reports |
| Class structure | `docs/PROJECT_ARCHITECTURE.md` §3; slide 6 |
| Package structure | `ui`, `service`, `model`, `database`, `exception`, `util` (README) |
| Data model | 5 tables with PK/FK (`PROJECT_ARCHITECTURE.md` §4; `schema.sql`) |
| Collection / persistence choice | MySQL for durable data; `ArrayList`, `HashMap`, `Set`s, `Deque`, `PriorityQueue` for in-memory logic; files for export/backup |
| Initial working prototype | PE-1 application (13 options) – still fully working |

## Lecture 29 – Implementation and integration
| Requirement | Where |
|---|---|
| Core modules | notes, categories, tags, search, history, analytics, export |
| Collection-based logic | `SearchService.rankRelated`, `AnalyticsService.getMostViewedNotes`, `CsvService.importFromFile` |
| File + JDBC persistence | `ExportService`, `CsvService` + `NoteService` / `DatabaseConnection` |
| Stream-based reporting | `AnalyticsService.getFrequentTopics`, `averageContentLengthByCategory`, `longestNotes`, `distinctSortedTags` |
| Concurrency | `NoteExportQueue`, `BackupProducer`, `BackupConsumer`, `BackupTask`, `BackupStatus` |
| Integration | CSV and quick note reuse `NoteService.importNotes`; backup reuses `ExportService`; the menu connects every module |

## Lecture 30 – Testing and refinement
| Requirement | Where |
|---|---|
| Input validation | `InputValidator.*`; validated again in `CsvService.toNote` and `QuickNoteParser` |
| Exception handling | custom exception family; `MenuController.runSafely`; per-row CSV errors; thread interrupt handling |
| Debugging evidence | `TESTING_REPORT.md` §5 (issues found and fixed) |
| Code review / duplication removal / refactoring | one `insertDraft` for quick-note and CSV inserts; `CategoryService.findOrCreateCategoryId` shared; pure logic split from I/O |
| Documentation | README, concept map, architecture, testing report, viva, demo guide |
| Architecture / data-flow / database design | `PROJECT_ARCHITECTURE.md` |
| Test evidence | `TESTING_REPORT.md`, `docs/evidence/*` |
| Code walkthrough | `VIVA_PREPARATION.md` Part C |
