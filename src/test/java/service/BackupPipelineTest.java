package service;

import model.Note;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** End-to-end tests of BackupTask = Producer + queue + Consumer (real files in a temp folder, no MySQL). */
@Timeout(20)
class BackupPipelineTest {

    @TempDir Path tmp;

    private static List<Note> notes(int count) {
        List<Note> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            list.add(new Note(i, "Note number " + i, "Body " + i, null, "General",
                    LocalDateTime.now(), LocalDateTime.now(), 0));
        }
        return list;
    }

    private long txtFiles(Path folder) throws IOException {
        try (Stream<Path> s = Files.list(folder)) {
            return s.filter(p -> p.getFileName().toString().startsWith("note_")).count();
        }
    }

    @Test
    void allNotesAreExportedAndThreadsTerminate() throws Exception {
        List<Note> list = notes(12);                         // more than the queue capacity (3)
        BackupStatus status = new BackupStatus(list.size());
        Path folder = tmp.resolve("backup");
        Thread worker = new Thread(new BackupTask(list, folder, new ExportService(), status), "BackupThread");
        worker.start();
        worker.join();
        assertEquals(Thread.State.TERMINATED, worker.getState());
        assertTrue(status.isFinished());
        assertEquals(12, status.getProduced());
        assertEquals(12, status.getExported());
        assertEquals(0, status.getFailed());
        assertEquals(12, txtFiles(folder));
        assertTrue(Files.exists(folder.resolve("backup_summary.txt")));
        assertTrue(Files.exists(tmp.resolve("latest_backup_summary.txt")), "byte-stream copy of summary");
    }

    @Test
    void emptyListFinishesImmediately() throws Exception {
        BackupStatus status = new BackupStatus(0);
        Thread worker = new Thread(new BackupTask(List.of(), tmp.resolve("empty"), new ExportService(), status));
        worker.start();
        worker.join();
        assertTrue(status.isFinished());
        assertEquals(0, status.getExported());
    }

    @Test
    void mainThreadCanFollowProgressWithWaitNotify() throws Exception {
        List<Note> list = notes(5);
        BackupStatus status = new BackupStatus(5);
        Thread worker = new Thread(new BackupTask(list, tmp.resolve("p"), new ExportService(), status, 20));
        worker.start();
        int seen = 0, updates = 0;
        while (true) {
            int p = status.awaitProgress(seen);
            if (p > seen) { updates++; seen = p; }
            if (status.isFinished()) break;
        }
        worker.join();
        assertEquals(5, seen);
        assertTrue(updates >= 1);
    }

    @Test
    void cancelByInterruptStopsAllThreadsAndMarksFinished() throws Exception {
        List<Note> list = notes(50);
        BackupStatus status = new BackupStatus(50);
        Thread worker = new Thread(new BackupTask(list, tmp.resolve("cancel"), new ExportService(), status, 200));
        worker.start();
        while (status.getProcessed() < 1) Thread.sleep(10);   // let some work happen first
        worker.interrupt();                                   // CANCEL
        worker.join(5000);
        assertFalse(worker.isAlive(), "coordinator must terminate after cancel");
        assertTrue(status.isFinished());
        assertTrue(status.getExported() < 50, "backup should have been stopped early");
        // No producer/consumer thread may survive
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            assertFalse(t.isAlive() && (t.getName().equals("BackupProducer") || t.getName().equals("BackupConsumer")),
                    "leftover thread: " + t.getName());
        }
    }

    @Test
    void failureToCreateFolderDoesNotHang() throws Exception {
        Path blocker = Files.writeString(tmp.resolve("iAmAFile"), "x");
        BackupStatus status = new BackupStatus(3);
        Thread worker = new Thread(new BackupTask(notes(3), blocker.resolve("sub"), new ExportService(), status));
        worker.start();
        worker.join(5000);
        assertFalse(worker.isAlive());
        assertTrue(status.isFinished());
        assertTrue(status.getLog().contains("Backup failed"));
    }

    @Test
    void oneBadNoteIsCountedAsFailureAndOthersContinue() throws Exception {
        List<Note> list = notes(4);
        list.set(1, new Note(2, null, "x", null, null, LocalDateTime.now(), LocalDateTime.now(), 0)); // null title
        BackupStatus status = new BackupStatus(4);
        Thread worker = new Thread(new BackupTask(list, tmp.resolve("mixed"), new ExportService(), status));
        worker.start();
        worker.join();
        assertEquals(3, status.getExported());
        assertEquals(1, status.getFailed());
        assertTrue(status.isFinished());
    }
}
